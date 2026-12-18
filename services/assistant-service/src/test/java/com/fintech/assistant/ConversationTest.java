package com.fintech.assistant;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.JsonNode;

class ConversationTest extends AssistantIntegrationTest {

    private static final String STATEMENT = "/v1/accounts/" + ACCOUNT + "/statement";

    @Test
    void answersFromTheDataOfTheBank() {
        User alice = newUser();
        stubOneAccount(alice);
        geminiAnswers(functionCall("accounts", "{}"), text("На счёте account-1 доступно 12 000 ₸"));

        ApiResponse answered = ask(alice, "Сколько у меня денег?");

        assertThat(answered.status()).isEqualTo(201);
        assertThat(answered.body().get("text").asString()).isEqualTo("Сколько у меня денег?");
        assertThat(answered.answer()).isEqualTo("На счёте •• AB12 доступно 12 000 ₸");
        JsonNode account = functionResult(1).get("accounts").get(0);
        assertThat(account.get("account").asString()).isEqualTo("account-1");
        assertThat(account.get("balance").asString()).isEqualTo("12 500,50 ₸");
        assertThat(account.get("availableBalance").asString()).isEqualTo("12 000 ₸");
        assertThat(sentToGemini().get(1)).contains("\"thoughtSignature\":\"c2lnbmF0dXJl\"");
        assertThat(sentToGemini().getFirst()).contains("Answer in Russian", "Asia/Almaty");
    }

    @Test
    void writesMoneyInTheLanguageOfTheAnswer() {
        User alice = newUser();
        stubOneAccount(alice);
        geminiAnswers(functionCall("accounts", "{}"), text("You have ₸12,000"));

        exchange(HttpMethod.POST, alice, "/v1/questions", Map.of("text", "How much money?", "language", "en"),
                "Idempotency-Key", "english");

        assertThat(sentToGemini().getFirst()).contains("Answer in English");
        assertThat(functionResult(1).get("totalAvailable").toString()).isEqualTo("[\"₸12,000\"]");
    }

    @Test
    void sumsAPeriodInTheBankAndNotInTheModel() {
        User alice = newUser();
        stubOneAccount(alice);
        stubBank(alice, STATEMENT + "/summary", """
                {"accountId":"%s","from":"2026-11-30T19:00:00Z","to":"2026-12-31T19:00:00Z","currency":"KZT",
                 "totals":[{"type":"TRANSFER_OUT","direction":"DEBIT","amount":900000,"count":3}],
                 "topCounterparties":[
                    {"type":"TRANSFER_OUT","counterpartyName":"Bob B.","amount":500000,"count":2},
                    {"type":"TRANSFER_OUT","counterpartyName":"Carol C.","amount":400000,"count":1}]}
                """.formatted(ACCOUNT));
        geminiAnswers(functionCall("periodTotals", "{\"from\":\"2026-12-01\",\"to\":\"2026-12-31\"}"),
                text("Вы перевели 9 000 ₸, больше всего person-1"));

        ApiResponse answered = ask(alice, "Сколько я перевела в декабре?");

        assertThat(answered.answer()).isEqualTo("Вы перевели 9 000 ₸, больше всего Bob B.");
        BANK.verify(getRequestedFor(urlPathEqualTo(STATEMENT + "/summary"))
                .withQueryParam("from", equalTo("2026-11-30T19:00:00Z"))
                .withQueryParam("to", equalTo("2026-12-31T19:00:00Z"))
                .withQueryParam("counterparties", equalTo("5")));
        JsonNode account = functionResult(1).get("accounts").get(0);
        assertThat(account.get("byType").get(0).get("amount").asString()).isEqualTo("9 000 ₸");
        assertThat(account.get("byType").get(0).get("direction").asString()).isEqualTo("OUT");
        assertThat(account.get("topPeople")).extracting(person -> person.get("person").asString())
                .containsExactly("person-1", "person-2");
    }

    @Test
    void addsUpTheAccountsForTheModel() {
        User alice = newUser();
        UUID second = UUID.randomUUID();
        UUID dollars = UUID.randomUUID();
        stubBank(alice, "/v1/accounts", """
                [{"id":"%s","currency":"KZT","balance":150,"availableBalance":100},
                 {"id":"%s","currency":"KZT","balance":250,"availableBalance":250},
                 {"id":"%s","currency":"USD","balance":700,"availableBalance":700}]
                """.formatted(ACCOUNT, second, dollars));
        stubSummary(alice, ACCOUNT, "KZT", total("TOP_UP", "CREDIT", 1000), total("TRANSFER_OUT", "DEBIT", 300));
        stubSummary(alice, second, "KZT", total("TRANSFER_IN", "CREDIT", 50), total("PAYMENT", "DEBIT", 25));
        stubSummary(alice, dollars, "USD", total("TOP_UP", "CREDIT", 700));
        geminiAnswers(functionCall("accounts", "{}"),
                functionCall("periodTotals", "{\"from\":\"2026-12-01\",\"to\":\"2026-12-31\"}"), text("Готово"));

        ask(alice, "Сколько всего?");

        assertThat(functionResult(1).get("totalAvailable")).extracting(JsonNode::asString)
                .containsExactly("3,50 ₸", "7 $");
        JsonNode allAccounts = functionResult(2).get("allAccounts");
        assertThat(allAccounts.get("moneyIn")).extracting(JsonNode::asString)
                .containsExactly("10,50 ₸", "7 $");
        assertThat(allAccounts.get("moneyOut")).extracting(JsonNode::asString).containsExactly("3,25 ₸");
    }

    @Test
    void mergesTheLatestOperationsOfAllAccounts() {
        User alice = newUser();
        UUID second = UUID.randomUUID();
        stubBank(alice, "/v1/accounts", """
                [{"id":"%s","currency":"KZT","balance":1,"availableBalance":1},
                 {"id":"%s","currency":"KZT","balance":1,"availableBalance":1}]""".formatted(ACCOUNT, second));
        stubBank(alice, STATEMENT, operations(line("TRANSFER_OUT", "DEBIT", 100, "Bob B.", "2026-12-01T20:30:00Z"),
                line("TOP_UP", "CREDIT", 200, null, "2026-11-01T10:00:00Z")));
        stubBank(alice, "/v1/accounts/" + second + "/statement",
                operations(line("PAYMENT", "DEBIT", 300, null, "2026-11-15T10:00:00Z")));
        geminiAnswers(functionCall("recentOperations", "{\"count\":2}"), text("Готово"));

        ask(alice, "Последние операции");

        JsonNode operations = functionResult(1).get("operations");
        assertThat(operations).extracting(operation -> operation.get("amount").asString())
                .containsExactly("1 ₸", "3 ₸");
        assertThat(operations.get(0).get("time").asString()).isEqualTo("2026-12-02 01:30");
        assertThat(operations.get(0).get("person").asString()).isEqualTo("person-1");
    }

    @Test
    void tellsAboutOrders() {
        User alice = newUser();
        stubOrders(alice, """
                {"orders":[{"id":"%s","productId":"%s","productTitle":"Чайник, звоните 87771234567","quantity":2,
                  "amount":2400000,"currency":"KZT","status":"PAID","failureReason":null,
                  "createdAt":"2026-12-05T10:00:00Z"}],"nextBefore":null}
                """.formatted(UUID.randomUUID(), UUID.randomUUID()));
        geminiAnswers(functionCall("orders", "{}"), text("Чайник оплачен"));

        assertThat(ask(alice, "Что с заказом?").answer()).isEqualTo("Чайник оплачен");
        JsonNode order = functionResult(1).get("orders").get(0);
        assertThat(order.get("product").asString()).isEqualTo("Чайник, звоните phone-1");
        assertThat(order.get("quantity").asInt()).isEqualTo(2);
        assertThat(order.get("amount").asString()).isEqualTo("24 000 ₸");
        assertThat(order.get("status").asString()).isEqualTo("PAID");
        assertThat(order.get("orderedAt").asString()).isEqualTo("2026-12-05 15:00");
    }

    @Test
    void sendsNoPersonalDataToTheModel() {
        User alice = newUser();
        stubOneAccount(alice);
        stubBank(alice, STATEMENT, operations(
                line("TRANSFER_OUT", "DEBIT", 100, "Bob B.", "2026-12-01T10:00:00Z")));
        geminiAnswers(functionCall("recentOperations", "{}"), text("person-1 получил 1 ₸, phone-1 не найден"),
                text("Это был PERSON-1"));

        ApiResponse first = ask(alice,
                "Я переводила на +7 777 123-45-67, карта 4400 1234 5678 9012, ИИН 900101300123, почта a.b@mail.kz?");
        ApiResponse second = ask(alice, "А Bob B. это кто?");

        assertThat(first.answer()).isEqualTo("Bob B. получил 1 ₸, +7 777 123-45-67 не найден");
        assertThat(first.body().get("text").asString()).contains("+7 777 123-45-67", "4400 1234 5678 9012");
        assertThat(second.answer()).isEqualTo("Это был Bob B.");
        assertThat(sentToGemini()).hasSize(3).allSatisfy(request -> assertThat(request)
                .doesNotContain("Bob", "777 123", "4400", "900101300123", "mail.kz", "AB12", ACCOUNT.toString(),
                        alice.id(), alice.token(), "bank-service-token"));
        assertThat(sentToGemini().getLast()).contains("А person-1 это кто?", "person-1 получил 1 ₸");
    }

    @Test
    void recognisesAPersonTheClientAlreadyDealtWith() {
        User alice = newUser();
        UUID second = UUID.randomUUID();
        stubBank(alice, "/v1/accounts", """
                [{"id":"%s","currency":"KZT","balance":1,"availableBalance":1},
                 {"id":"%s","currency":"KZT","balance":1,"availableBalance":1}]""".formatted(ACCOUNT, second));
        stubPeople(alice, ACCOUNT, person("TRANSFER_OUT", "Carol C.", 900, 1), person("TRANSFER_OUT", "Bob B.", 500, 2),
                person("TRANSFER_OUT", "Bob B.", 100, 1), person("TRANSFER_IN", "Bob B.", 70, 1));
        stubPeople(alice, second, person("TRANSFER_OUT", "Bob B.", 50, 4));
        geminiAnswers(functionCall("personTotals", "{\"person\":\"person-1\"}"),
                functionCall("personTotals",
                        "{\"person\":\"person-1\",\"from\":\"2026-12-01\",\"to\":\"2026-12-31\"}"),
                text("Вы перевели person-1 6,50 ₸"));

        ApiResponse answered = ask(alice, "сколько я перевел бобу");

        assertThat(answered.body().get("text").asString()).isEqualTo("сколько я перевел бобу");
        assertThat(answered.answer()).isEqualTo("Вы перевели Bob B. 6,50 ₸");
        assertThat(getJson(alice, "/v1/questions").body().get("questions").get(0).get("text").asString())
                .isEqualTo("сколько я перевел бобу");
        assertThat(sentToGemini().getFirst()).contains("сколько я перевел person-1");
        assertThat(sentToGemini()).allSatisfy(request -> assertThat(request).doesNotContain("бобу", "Bob", "Carol"));
        JsonNode totals = functionResult(1);
        assertThat(totals.get("period").asString()).isEqualTo("whole time");
        assertThat(totals.get("moneyOut").toString()).isEqualTo("{\"amounts\":[\"6,50 ₸\"],\"count\":7}");
        assertThat(totals.get("moneyIn").toString()).isEqualTo("{\"amounts\":[\"0,70 ₸\"],\"count\":1}");
        assertThat(totals.get("peopleWithThisName").asInt()).isEqualTo(2);
        BANK.verify(2, getRequestedFor(urlPathMatching("/v1/accounts/.+/statement/summary"))
                .withQueryParam("from", equalTo("2026-11-30T19:00:00Z"))
                .withQueryParam("to", equalTo("2026-12-31T19:00:00Z"))
                .withQueryParam("counterparties", equalTo("1000")));
    }

    @Test
    void refusesToCountAnUnknownPerson() {
        User alice = newUser();
        stubOneAccount(alice);
        stubPeople(alice, ACCOUNT, person("TRANSFER_OUT", "Carol C.", 900, 1));
        geminiAnswers(functionCall("personTotals", "{\"person\":\"Боб\"}"), text("Не нашёл такого имени"));

        assertThat(ask(alice, "сколько я перевел бобу").answer()).isEqualTo("Не нашёл такого имени");
        assertThat(functionResult(1).get("error").asString()).contains("person-1");
    }

    @Test
    void remembersTheLastQuestionsOnly() {
        User alice = newUser();
        jdbc.sql("""
                        INSERT INTO questions (id, user_id, idempotency_key, text, answer, aliases, status, attempt,
                                               asked_at, started_at)
                        SELECT ('01a00000-0000-7000-8000-00000000000' || n)::uuid, :user, 'key-' || n, 'вопрос ' || n,
                               'ответ ' || n, '{}', 'ANSWERED', 1, now(), now()
                        FROM generate_series(1, 7) n
                        """).param("user", alice.id()).update();
        geminiAnswers(text("Да"));

        ask(alice, "Новый вопрос");

        JsonNode contents = json.readTree(sentToGemini().getFirst()).get("contents");
        assertThat(contents).hasSize(11);
        assertThat(contents.get(0).get("parts").get(0).get("text").asString()).isEqualTo("вопрос 3");
        assertThat(contents.get(0).get("role").asString()).isEqualTo("user");
        assertThat(contents.get(1).get("role").asString()).isEqualTo("model");
        assertThat(contents.get(10).get("parts").get(0).get("text").asString()).isEqualTo("Новый вопрос");
    }

    @Test
    void keepsAndForgetsTheConversation() {
        User alice = newUser();
        User bob = newUser();
        geminiAnswers(text("Ответ"));
        for (String question : List.of("один", "два", "три")) {
            ask(alice, question);
        }

        JsonNode first = getJson(alice, "/v1/questions?limit=2").body();
        JsonNode second = getJson(alice, "/v1/questions?limit=2&before=" + first.get("nextBefore").asString()).body();

        assertThat(first.get("questions")).extracting(question -> question.get("text").asString())
                .containsExactly("три", "два");
        assertThat(second.get("questions")).extracting(question -> question.get("text").asString())
                .containsExactly("один");
        assertThat(second.get("nextBefore").isNull()).isTrue();
        assertThat(getJson(bob, "/v1/questions").body().get("questions")).isEmpty();

        assertThat(exchange(HttpMethod.DELETE, bob, "/v1/questions", null).status()).isEqualTo(204);
        assertThat(getJson(alice, "/v1/questions").body().get("questions")).hasSize(3);
        assertThat(exchange(HttpMethod.DELETE, alice, "/v1/questions", null).status()).isEqualTo(204);
        assertThat(getJson(alice, "/v1/questions").body().get("questions")).isEmpty();
        assertThat(questionsLeft(alice)).isEqualTo(1);
    }

    @Test
    void asksTheModelOnceForARepeatedRequest() {
        User alice = newUser();
        geminiAnswers(text("Первый ответ"), text("Второй ответ"));
        String key = UUID.randomUUID().toString();

        ApiResponse first = ask(alice, "Вопрос", key);
        ApiResponse repeated = ask(alice, "Вопрос", key);

        assertThat(repeated.status()).isEqualTo(201);
        assertThat(repeated.body()).isEqualTo(first.body());
        assertThat(sentToGemini()).hasSize(1);
        assertThat(questionsLeft(alice)).isEqualTo(3);
        assertThat(ask(newUser(), "Вопрос", key).answer()).isEqualTo("Второй ответ");
    }

    @Test
    void refusesAnotherQuestionWithAUsedKey() {
        User alice = newUser();
        geminiAnswers(text("Ответ"));
        String key = UUID.randomUUID().toString();
        ask(alice, "Чей это телефон 87771234567?", key);

        assertThat(ask(alice, " Чей это телефон 87771234567? ", key).answer()).isEqualTo("Ответ");
        ApiResponse refused = ask(alice, "Чей это телефон 87770000000?", key);

        assertThat(refused.status()).isEqualTo(422);
        assertThat(refused.code()).isEqualTo("IDEMPOTENCY_KEY_REUSED");
        assertThat(sentToGemini()).hasSize(1);
    }

    @Test
    void refusesInvalidQuestions() {
        User alice = newUser();

        assertThat(ask(alice, " ").status()).isEqualTo(400);
        assertThat(ask(alice, "а".repeat(501)).status()).isEqualTo(400);
        assertThat(exchange(HttpMethod.POST, alice, "/v1/questions", Map.of("text", "Да", "language", "de"),
                "Idempotency-Key", "key").status()).isEqualTo(400);
        assertThat(exchange(HttpMethod.POST, alice, "/v1/questions", Map.of("text", "Да", "language", "ru"))
                .status()).isEqualTo(400);
        assertThat(sentToGemini()).isEmpty();
    }

    private static void stubSummary(User user, UUID account, String currency, String... totals) {
        stubBank(user, "/v1/accounts/" + account + "/statement/summary", """
                {"accountId":"%s","from":"2026-11-30T19:00:00Z","to":"2026-12-31T19:00:00Z","currency":"%s",
                 "totals":[%s],"topCounterparties":[]}
                """.formatted(account, currency, String.join(",", totals)));
    }

    private static void stubPeople(User user, UUID account, String... people) {
        stubBank(user, "/v1/accounts/" + account + "/statement/summary", """
                {"accountId":"%s","from":"2025-12-31T19:00:00Z","to":"2026-12-31T19:00:00Z","currency":"KZT",
                 "totals":[],"topCounterparties":[%s]}
                """.formatted(account, String.join(",", people)));
    }

    private static String person(String type, String name, long amount, long count) {
        return "{\"type\":\"%s\",\"counterpartyName\":\"%s\",\"amount\":%d,\"count\":%d}"
                .formatted(type, name, amount, count);
    }

    private static String total(String type, String direction, long amount) {
        return "{\"type\":\"%s\",\"direction\":\"%s\",\"amount\":%d,\"count\":1}".formatted(type, direction, amount);
    }

    private static String operations(String... lines) {
        return "{\"accountId\":\"" + ACCOUNT + "\",\"lines\":[" + String.join(",", lines) + "],\"nextBefore\":null}";
    }

    private static String line(String type, String direction, long amount, String person, String postedAt) {
        return """
                {"entryId":"%s","type":"%s","direction":"%s","amount":%d,"currency":"KZT","counterpartyName":%s,
                 "description":"Transfer to Bob B.","postedAt":"%s"}
                """.formatted(UUID.randomUUID(), type, direction, amount,
                person == null ? "null" : "\"" + person + "\"", postedAt);
    }
}
