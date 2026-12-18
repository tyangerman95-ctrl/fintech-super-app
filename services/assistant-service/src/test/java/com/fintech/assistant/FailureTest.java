package com.fintech.assistant;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.fintech.assistant.conversation.ConversationCleanup;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;

class FailureTest extends AssistantIntegrationTest {

    @Autowired
    ConversationCleanup cleanup;

    @Test
    void stopsAtTheDailyLimitOfTheUser() {
        User alice = newUser();
        geminiAnswers(text("Ответ"));
        for (int i = 0; i < 4; i++) {
            assertThat(ask(alice, "Вопрос").status()).isEqualTo(201);
        }

        ApiResponse refused = ask(alice, "Ещё вопрос");

        assertThat(refused.status()).isEqualTo(429);
        assertThat(refused.code()).isEqualTo("DAILY_LIMIT_REACHED");
        assertThat(sentToGemini()).hasSize(4);
        assertThat(ask(newUser(), "Вопрос").status()).isEqualTo(201);
    }

    @Test
    void doesNotRepeatWhenTheQuotaOfTheModelIsUsedUp() {
        User alice = newUser();
        geminiAnswers(error(429, "RESOURCE_EXHAUSTED"), text("Ответ"));
        String key = UUID.randomUUID().toString();

        ApiResponse busy = ask(alice, "Вопрос", key);

        assertThat(busy.status()).isEqualTo(503);
        assertThat(busy.code()).isEqualTo("ASSISTANT_BUSY");
        assertThat(sentToGemini()).hasSize(1);
        assertThat(questionsLeft(alice)).isEqualTo(4);
        assertThat(getJson(alice, "/v1/questions").body().get("questions")).isEmpty();
        assertThat(ask(alice, "Вопрос", key).answer()).isEqualTo("Ответ");
        assertThat(questionsLeft(alice)).isEqualTo(3);
    }

    @Test
    void keepsSayingThatTheAssistantIsBusyWhileTheQuotaIsUsedUp() {
        User alice = newUser();
        geminiAnswers(error(429, "RESOURCE_EXHAUSTED"));

        for (int i = 0; i < 12; i++) {
            assertThat(ask(alice, "Вопрос").code()).isEqualTo("ASSISTANT_BUSY");
        }
    }

    @Test
    void repeatsOnceWhenTheModelIsOverloaded() {
        geminiAnswers(error(503, "UNAVAILABLE"), text("Ответ"));

        assertThat(ask(newUser(), "Вопрос").answer()).isEqualTo("Ответ");
        assertThat(sentToGemini()).hasSize(2);
    }

    @Test
    void givesUpWhenTheModelStaysOverloaded() {
        User alice = newUser();
        geminiAnswers(error(503, "UNAVAILABLE"));

        assertThat(ask(alice, "Вопрос").code()).isEqualTo("ASSISTANT_UNAVAILABLE");
        assertThat(sentToGemini()).hasSize(2);
        assertThat(questionsLeft(alice)).isEqualTo(4);
    }

    @Test
    void givesUpOnASlowModel() {
        geminiAnswers(text("Поздно").withFixedDelay(2_000));

        assertThat(ask(newUser(), "Вопрос").code()).isEqualTo("ASSISTANT_UNAVAILABLE");
        assertThat(sentToGemini()).hasSize(1);
    }

    @Test
    void doesNotRepeatARefusedRequest() {
        geminiAnswers(error(400, "INVALID_ARGUMENT"));

        assertThat(ask(newUser(), "Вопрос").code()).isEqualTo("ASSISTANT_UNAVAILABLE");
        assertThat(sentToGemini()).hasSize(1);
    }

    @Test
    void saysWhenTheAnswerWasBlocked() {
        User alice = newUser();
        geminiAnswers(json(200, "{\"candidates\":[{\"finishReason\":\"SAFETY\"}]}"),
                json(200, "{\"promptFeedback\":{\"blockReason\":\"PROHIBITED_CONTENT\"}}"));

        ApiResponse blockedAnswer = ask(alice, "Вопрос");
        ApiResponse blockedQuestion = ask(alice, "Вопрос");

        assertThat(blockedAnswer.status()).isEqualTo(422);
        assertThat(blockedAnswer.code()).isEqualTo("ANSWER_BLOCKED");
        assertThat(blockedQuestion.code()).isEqualTo("ANSWER_BLOCKED");
    }

    @Test
    void doesNotAnswerWithoutTheDataOfTheBank() {
        User alice = newUser();
        BANK.stubFor(get(urlPathEqualTo("/v1/accounts")).willReturn(json(503, "{}")));
        geminiAnswers(functionCall("accounts", "{}"), text("У вас миллион"));

        ApiResponse failed = ask(alice, "Сколько у меня денег?");

        assertThat(failed.status()).isEqualTo(503);
        assertThat(failed.code()).isEqualTo("SERVICE_UNAVAILABLE");
        assertThat(sentToGemini()).hasSize(1);
        assertThat(questionsLeft(alice)).isEqualTo(4);
    }

    @Test
    void answersAUserWhoIsNotABankClientYet() {
        User alice = newUser();
        BANK.stubFor(get(urlPathEqualTo("/v1/accounts"))
                .willReturn(json(403, "{\"status\":403,\"code\":\"ONBOARDING_REQUIRED\"}")));
        geminiAnswers(functionCall("accounts", "{}"), text("У вас пока нет счетов"));

        assertThat(ask(alice, "Сколько у меня денег?").answer()).isEqualTo("У вас пока нет счетов");
        assertThat(functionResult(1).toString()).isEqualTo("{\"totalAvailable\":[],\"accounts\":[]}");
    }

    @Test
    void explainsAWrongPeriodToTheModel() {
        User alice = newUser();
        geminiAnswers(functionCall("periodTotals", "{\"from\":\"2026-12-31\",\"to\":\"2026-12-01\"}"),
                functionCall("periodTotals", "{\"from\":\"в декабре\",\"to\":\"2026-12-01\"}"),
                text("Уточните период"));

        assertThat(ask(alice, "Сколько?").answer()).isEqualTo("Уточните период");
        assertThat(functionResult(1).get("error").asString()).contains("from must not be after to");
        assertThat(functionResult(2).has("error")).isTrue();
    }

    @Test
    void stopsAModelThatKeepsCallingFunctions() {
        User alice = newUser();
        stubOneAccount(alice);
        geminiAnswers(functionCall("accounts", "{}"));

        assertThat(ask(alice, "Сколько?").code()).isEqualTo("ASSISTANT_UNAVAILABLE");
        assertThat(sentToGemini()).hasSizeLessThanOrEqualTo(6);
        assertThat(questionsLeft(alice)).isEqualTo(4);
    }

    @Test
    @Timeout(20)
    void refusesAQuestionThatIsBeingAnswered() throws InterruptedException {
        User alice = newUser();
        geminiAnswers(text("Ответ").withFixedDelay(700));
        String key = UUID.randomUUID().toString();

        CompletableFuture<ApiResponse> first = CompletableFuture.supplyAsync(() -> ask(alice, "Вопрос", key));
        while (questionsLeft(alice) == 4) {
            Thread.sleep(20);
        }
        ApiResponse second = ask(alice, "Вопрос", key);

        assertThat(second.status()).isEqualTo(409);
        assertThat(second.code()).isEqualTo("REQUEST_IN_PROGRESS");
        assertThat(first.join().answer()).isEqualTo("Ответ");
        assertThat(sentToGemini()).hasSize(1);
    }

    @Test
    void takesOverAQuestionOfAStoppedInstance() {
        User alice = newUser();
        jdbc.sql("""
                        INSERT INTO questions (id, user_id, idempotency_key, text, aliases, status, attempt,
                                               asked_at, started_at)
                        VALUES (:id, :user, 'lost', 'Вопрос', '{}', 'ANSWERING', 1,
                                now() - interval '2 minutes', now() - interval '2 minutes')
                        """).param("id", UUID.randomUUID()).param("user", alice.id()).update();
        geminiAnswers(text("Ответ"));

        assertThat(ask(alice, "Вопрос", "lost").answer()).isEqualTo("Ответ");
    }

    @Test
    void deletesOldQuestions() {
        User alice = newUser();
        geminiAnswers(text("Ответ"));
        ask(alice, "Старый");
        ask(alice, "Новый");
        jdbc.sql("""
                        UPDATE questions SET asked_at = now() - interval '31 days'
                        WHERE user_id = :user AND text = 'Старый'
                        """).param("user", alice.id()).update();

        cleanup.deleteOldQuestions();

        assertThat(getJson(alice, "/v1/questions").body().get("questions"))
                .extracting(question -> question.get("text").asString()).containsExactly("Новый");
        assertThat(questionsLeft(alice)).isEqualTo(2);
    }

    private static ResponseDefinitionBuilder error(int code, String status) {
        return json(code, "{\"error\":{\"code\":%d,\"message\":\"m\",\"status\":\"%s\"}}".formatted(code, status));
    }
}
