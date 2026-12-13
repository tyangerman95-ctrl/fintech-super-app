package com.fintech.accounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class AccountEventsTest extends AccountsIntegrationTest {

    private static final String TOPIC = "accounts.v1";

    @Test
    void ledgerTransactionPublishesOneEntryPostedEventPerAccount() {
        UUID system = openAccount("SYSTEM");
        UUID customer = openAccount("CUSTOMER");
        ApiResponse response = transfer(system, customer, 30_000);
        UUID transactionId = UUID.fromString(response.body().get("id").asString());

        List<Event> events = awaitEntryEvents(transactionId);

        Event debit = only(events, "DEBIT");
        assertThat(debit.key()).isEqualTo(system.toString());
        assertThat(debit.payload().get("accountId").asString()).isEqualTo(system.toString());
        assertThat(debit.payload().get("counterpartyAccountId").asString()).isEqualTo(customer.toString());
        assertThat(debit.payload().get("amount").asLong()).isEqualTo(30_000);

        Event credit = only(events, "CREDIT");
        assertThat(credit.key()).isEqualTo(customer.toString());
        assertThat(credit.payload().get("counterpartyAccountId").asString()).isEqualTo(system.toString());
        assertThat(credit.payload().get("currency").asString()).isEqualTo(CURRENCY);
        assertThat(credit.envelope().get("type").asString()).isEqualTo("EntryPosted");
        assertThat(credit.envelope().get("version").asInt()).isEqualTo(1);
    }

    @Test
    void capturedHoldPublishesEntryPostedEvents() {
        UUID payer = openFundedAccount(10_000);
        UUID payee = openAccount("CUSTOMER");
        UUID holdId = UUID.fromString(createHold(payer, 4_000).body().get("id").asString());

        ApiResponse captured = post("/v1/holds/" + holdId + "/capture", Map.of("creditAccountId", payee));
        UUID transactionId = UUID.fromString(captured.body().get("ledgerTransactionId").asString());

        List<Event> events = awaitEntryEvents(transactionId);
        assertThat(only(events, "DEBIT").payload().get("accountId").asString()).isEqualTo(payer.toString());
        assertThat(only(events, "CREDIT").payload().get("accountId").asString()).isEqualTo(payee.toString());
    }

    private List<Event> awaitEntryEvents(UUID transactionId) {
        List<Event> found = new ArrayList<>();
        await().atMost(Duration.ofSeconds(15)).until(() -> {
            found.clear();
            found.addAll(readEvents(transactionId));
            return found.size() >= 2;
        });
        assertThat(found).hasSize(2);
        return found;
    }

    private List<Event> readEvents(UUID transactionId) {
        Properties properties = new Properties();
        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, UUID.randomUUID().toString());
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (KafkaConsumer<String, String> consumer =
                     new KafkaConsumer<>(properties, new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(TOPIC));
            List<Event> events = new ArrayList<>();
            for (int poll = 0; poll < 5; poll++) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    JsonNode envelope = json.readTree(record.value());
                    JsonNode payload = envelope.get("payload");
                    if (payload.get("ledgerTransactionId").asString().equals(transactionId.toString())) {
                        events.add(new Event(record.key(), envelope, payload));
                    }
                }
            }
            return events;
        }
    }

    private static Event only(List<Event> events, String direction) {
        List<Event> matching = events.stream()
                .filter(event -> event.payload().get("direction").asString().equals(direction))
                .toList();
        assertThat(matching).hasSize(1);
        return matching.getFirst();
    }

    private record Event(String key, JsonNode envelope, JsonNode payload) {
    }
}
