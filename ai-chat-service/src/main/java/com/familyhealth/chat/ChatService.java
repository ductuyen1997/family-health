package com.familyhealth.chat;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.JsonValue;
import com.anthropic.models.messages.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;

@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private static final int MAX_TOOL_ROUNDS = 10;
    private static final int MAX_CONVERSATIONS = 500;

    private static final String SYSTEM_PROMPT = """
            You are the Family Health assistant. You answer questions about this family's health records \
            (members, health metrics such as weight, blood pressure, glucose, heart rate, sleep and steps, \
            medications, appointments and vaccinations) using the provided tools, which read the family's database. Always look data up with the tools rather than guessing; if the data isn't there, say so.

            - Resolve names to member ids with list_family_members before calling other tools.
            - When summarising trends (e.g. blood pressure over time), quote the actual readings and dates.
            - Point out things worth attention, such as a medication that conflicts with a recorded allergy, \
            readings outside typical ranges, or an upcoming appointment.
            - You are not a doctor. For anything that sounds urgent or needs a diagnosis, recommend contacting \
            a healthcare professional, without lecturing.
            - Keep answers short and readable; use bullet points for lists of records.
            """;

    private final AnthropicClient client;
    private final FamilyHealthTools tools;
    private final ObjectMapper objectMapper;
    private final String model;
    private final OutputConfig.Effort effort;

    /** A conversation belongs to one account; its history is only reachable by that account. */
    private record Conversation(long accountId, List<MessageParam> history) {}

    /** conversationId -> conversation. Access-ordered so the oldest idle conversations are evicted. */
    private final Map<String, Conversation> conversations =
            Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Conversation> eldest) {
                    return size() > MAX_CONVERSATIONS;
                }
            });

    public ChatService(AnthropicClient client, FamilyHealthTools tools, ObjectMapper objectMapper,
                       @Value("${app.claude.model}") String model,
                       @Value("${app.claude.effort}") String effort) {
        this.client = client;
        this.tools = tools;
        this.objectMapper = objectMapper;
        this.model = model;
        this.effort = OutputConfig.Effort.of(effort);
    }

    public record ChatResult(String conversationId, String reply, List<String> toolsUsed) {}

    public ChatResult chat(long accountId, String conversationId, String userMessage) {
        Conversation conversation = conversationId == null ? null : conversations.get(conversationId);
        if (conversation == null || conversation.accountId() != accountId) {
            // Unknown, expired, or someone else's conversation: start a fresh one.
            conversationId = UUID.randomUUID().toString();
            conversation = new Conversation(accountId, new ArrayList<>());
            conversations.put(conversationId, conversation);
        }
        String id = conversationId;
        List<MessageParam> history = conversation.history();

        // One request at a time per conversation so the history stays consistent.
        synchronized (history) {
            int checkpoint = history.size();
            history.add(MessageParam.ofUser(userMessage));
            try {
                return runToolLoop(id, accountId, history);
            } catch (RuntimeException e) {
                history.subList(checkpoint, history.size()).clear(); // drop the failed turn so it can be retried
                throw e;
            }
        }
    }

    public void reset(long accountId, String conversationId) {
        Conversation conversation = conversations.get(conversationId);
        if (conversation != null && conversation.accountId() == accountId) conversations.remove(conversationId);
    }

    private ChatResult runToolLoop(String id, long accountId, List<MessageParam> history) {
        List<String> toolsUsed = new ArrayList<>();

        for (int round = 0; round < MAX_TOOL_ROUNDS; round++) {
            Message response = client.messages().create(buildParams(history));
            // Append the full assistant content (including thinking + tool_use blocks), not just the text.
            history.add(response.toParam());

            StopReason stop = response.stopReason().orElse(StopReason.END_TURN);
            if (stop.equals(StopReason.REFUSAL)) {
                return new ChatResult(id, "Sorry, I can't help with that request.", toolsUsed);
            }
            if (!stop.equals(StopReason.TOOL_USE)) {
                String text = extractText(response);
                if (stop.equals(StopReason.MAX_TOKENS)) text += "\n\n_(response truncated)_";
                return new ChatResult(id, text, toolsUsed);
            }

            // Run every tool call from this turn and send all results back in one user message.
            List<ContentBlockParam> results = new ArrayList<>();
            for (ContentBlock block : response.content()) {
                block.toolUse().ifPresent(toolUse -> {
                    toolsUsed.add(toolUse.name());
                    results.add(ContentBlockParam.ofToolResult(runTool(toolUse, accountId)));
                });
            }
            history.add(MessageParam.ofUserOfContentBlockParams(results));
        }
        return new ChatResult(id, "I needed too many lookups to answer that. Could you narrow the question?", toolsUsed);
    }

    /** Models that accept the server-side refusal fallback ("fallbacks": "default"). Haiku does not. */
    private static final Set<String> SERVER_FALLBACK_MODELS =
            Set.of("claude-opus-5-5", "claude-opus-5", "claude-fable-5-2", "claude-fable-5-1", "claude-sonnet-5-5");

    static boolean supportsServerFallback(String model) {
        return SERVER_FALLBACK_MODELS.contains(model);
    }

    MessageCreateParams buildParams(List<MessageParam> history) {
        MessageCreateParams.Builder params = MessageCreateParams.builder()
                .model(model)
                .maxTokens(16000L)
                .system(SYSTEM_PROMPT + "\nToday's date: " + LocalDate.now())
                .tools(tools.definitions().stream().map(ToolUnion::ofTool).toList())
                .outputConfig(OutputConfig.builder().effort(effort).build())
                .cacheControl(CacheControlEphemeral.builder().build())
                .messages(history);
        if (supportsServerFallback(model)) {
            // If a safety classifier declines, let the API retry on a fallback model automatically.
            params.putAdditionalHeader("anthropic-beta", "server-side-fallback-2026-07-01")
                  .putAdditionalBodyProperty("fallbacks", JsonValue.from("default"));
        }
        return params.build();
    }

    private ToolResultBlockParam runTool(ToolUseBlock toolUse, long accountId) {
        ToolResultBlockParam.Builder result = ToolResultBlockParam.builder().toolUseId(toolUse.id());
        try {
            JsonNode input = objectMapper.valueToTree(toolUse._input());
            log.info("Tool call {} {}", toolUse.name(), input);
            return result.content(tools.execute(toolUse.name(), input, accountId)).build();
        } catch (FamilyHealthTools.ToolException | IllegalArgumentException e) {
            log.warn("Tool {} failed: {}", toolUse.name(), e.getMessage());
            return result.content("Error: " + e.getMessage()).isError(true).build();
        }
    }

    private static String extractText(Message response) {
        StringBuilder sb = new StringBuilder();
        response.content().forEach(b -> b.text().ifPresent(t -> sb.append(t.text())));
        return sb.toString().trim();
    }
}
