package com.familyhealth.chat;

import com.anthropic.core.JsonValue;
import com.anthropic.models.messages.Tool;
import com.anthropic.models.messages.ToolUseBlock;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class FamilyHealthToolsTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private MockRestServiceServer server;
    private FamilyHealthTools tools;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        tools = new FamilyHealthTools(builder, mapper);
    }

    @Test
    void toolDefinitionsAreStrictAndRequireEveryProperty() {
        assertThat(tools.definitions()).extracting(Tool::name).containsExactly(
                "list_family_members", "get_latest_metrics", "list_metric_history",
                "list_medications", "list_appointments", "list_vaccinations");
        Tool meds = tools.definitions().get(3);
        assertThat(meds.strict()).contains(true);
        assertThat(meds.inputSchema().required().orElseThrow()).containsExactlyInAnyOrder("member_id", "active_only");
    }

    @Test
    void toolUseInputConvertsToJsonNode() {
        ToolUseBlock block = ToolUseBlock.builder()
                .id("toolu_1").name("list_medications").caller(JsonValue.from(Map.of("type", "direct")))
                .input(JsonValue.from(Map.of("member_id", 2, "active_only", true)))
                .build();
        JsonNode node = mapper.valueToTree(block._input());
        assertThat(node.get("member_id").asLong()).isEqualTo(2L);
        assertThat(node.get("active_only").asBoolean()).isTrue();
    }

    @Test
    void missingMemberIdIsReportedAsToolError() {
        assertThatThrownBy(() -> tools.execute("list_medications", mapper.createObjectNode(), 1L))
                .isInstanceOf(FamilyHealthTools.ToolException.class)
                .hasMessageContaining("member_id");
    }

    @Test
    void memberFromAnotherAccountIsRejected() throws Exception {
        server.expect(requestTo("http://member-service/api/members?accountId=1"))
                .andRespond(withSuccess("[{\"id\":1},{\"id\":2}]", MediaType.APPLICATION_JSON));
        JsonNode input = mapper.readTree("{\"member_id\":99,\"active_only\":false}");
        assertThatThrownBy(() -> tools.execute("list_medications", input, 1L))
                .isInstanceOf(FamilyHealthTools.ToolException.class)
                .hasMessageContaining("No family member with id 99");
        server.verify();
    }

    @Test
    void ownMemberIsAllowed() throws Exception {
        server.expect(requestTo("http://member-service/api/members?accountId=1"))
                .andRespond(withSuccess("[{\"id\":2}]", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://health-record-service/api/medications?memberId=2&activeOnly=true"))
                .andRespond(withSuccess("[{\"name\":\"Vitamin D3\"}]", MediaType.APPLICATION_JSON));
        JsonNode input = mapper.readTree("{\"member_id\":2,\"active_only\":true}");
        assertThat(tools.execute("list_medications", input, 1L)).contains("Vitamin D3");
        server.verify();
    }
}
