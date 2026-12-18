package com.fintech.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "assistant.model.api-key=")
class DisabledAssistantTest extends AssistantIntegrationTest {

    @Test
    void worksWithoutAKey() {
        User alice = newUser();

        assertThat(getJson(null, "/actuator/health").status()).isEqualTo(200);
        assertThat(getJson(alice, "/v1/status").body().get("enabled").asBoolean()).isFalse();
        ApiResponse refused = ask(alice, "Вопрос");
        assertThat(refused.status()).isEqualTo(503);
        assertThat(refused.code()).isEqualTo("ASSISTANT_DISABLED");
        assertThat(questionsLeft(alice)).isEqualTo(4);
        assertThat(sentToGemini()).isEmpty();
    }
}
