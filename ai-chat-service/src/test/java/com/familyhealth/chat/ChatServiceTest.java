package com.familyhealth.chat;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ChatServiceTest {

    @Test
    void serverFallbackOnlyForModelsThatSupportIt() {
        assertThat(ChatService.supportsServerFallback("claude-opus-5-5")).isTrue();
        assertThat(ChatService.supportsServerFallback("claude-sonnet-5-5")).isTrue();
        assertThat(ChatService.supportsServerFallback("claude-haiku-5-5")).isFalse();
    }
}
