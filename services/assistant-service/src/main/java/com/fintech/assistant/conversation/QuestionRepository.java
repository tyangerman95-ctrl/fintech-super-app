package com.fintech.assistant.conversation;

import com.fintech.assistant.common.Timestamps;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
class QuestionRepository {

    private static final TypeReference<Map<String, String>> ALIASES = new TypeReference<>() {
    };

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final RowMapper<Question> question;

    QuestionRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
        this.question = (rs, rowNum) -> new Question(
                rs.getObject("id", UUID.class),
                rs.getString("original_text"),
                rs.getString("text"),
                rs.getString("answer"),
                json.readValue(rs.getString("aliases"), ALIASES),
                Timestamps.fromDatabase(rs, "asked_at"));
    }

    Optional<Claim> claim(UUID newId, String userId, String idempotencyKey, String original, String text,
            Map<String, String> aliases, Instant now, Instant staleBefore) {
        return jdbc.sql("""
                        INSERT INTO questions AS q (id, user_id, idempotency_key, original_text, text, aliases, status,
                                                    attempt, asked_at, started_at)
                        VALUES (:id, :userId, :key, :original, :text, CAST(:aliases AS jsonb), 'ANSWERING', 1, :now, :now)
                        ON CONFLICT (user_id, idempotency_key) DO UPDATE
                        SET original_text = excluded.original_text, text = excluded.text, aliases = excluded.aliases,
                            status = 'ANSWERING',
                            attempt = q.attempt + 1, started_at = excluded.started_at
                        WHERE q.status = 'FAILED' OR (q.status = 'ANSWERING' AND q.started_at < :staleBefore)
                        RETURNING q.id, q.attempt, q.asked_at
                        """)
                .param("id", newId)
                .param("userId", userId)
                .param("key", idempotencyKey)
                .param("original", original)
                .param("text", text)
                .param("aliases", json.writeValueAsString(aliases))
                .param("now", Timestamps.toDatabase(now))
                .param("staleBefore", Timestamps.toDatabase(staleBefore))
                .query((rs, rowNum) -> new Claim(rs.getObject("id", UUID.class), rs.getInt("attempt"),
                        Timestamps.fromDatabase(rs, "asked_at")))
                .optional();
    }

    Optional<Question> findAnswered(String userId, String idempotencyKey) {
        return jdbc.sql("""
                        SELECT id, original_text, text, answer, aliases, asked_at
                        FROM questions
                        WHERE user_id = :userId AND idempotency_key = :key AND status = 'ANSWERED'
                        """)
                .param("userId", userId)
                .param("key", idempotencyKey)
                .query(question)
                .optional();
    }

    List<Question> findAnswered(String userId, UUID before, int limit) {
        return jdbc.sql("""
                        SELECT id, original_text, text, answer, aliases, asked_at
                        FROM questions
                        WHERE user_id = :userId AND status = 'ANSWERED'
                          AND (CAST(:before AS uuid) IS NULL OR id < CAST(:before AS uuid))
                        ORDER BY id DESC
                        LIMIT :limit
                        """)
                .param("userId", userId)
                .param("before", before)
                .param("limit", limit)
                .query(question)
                .list();
    }

    boolean saveAnswer(Claim claim, String text, String answer, Map<String, String> aliases, Instant now) {
        return jdbc.sql("""
                        UPDATE questions
                        SET status = 'ANSWERED', text = :text, answer = :answer, aliases = CAST(:aliases AS jsonb),
                            answered_at = :now
                        WHERE id = :id AND attempt = :attempt AND status = 'ANSWERING'
                        """)
                .param("text", text)
                .param("answer", answer)
                .param("aliases", json.writeValueAsString(aliases))
                .param("now", Timestamps.toDatabase(now))
                .param("id", claim.id())
                .param("attempt", claim.attempt())
                .update() == 1;
    }

    boolean markFailed(Claim claim) {
        return jdbc.sql("""
                        UPDATE questions SET status = 'FAILED'
                        WHERE id = :id AND attempt = :attempt AND status = 'ANSWERING'
                        """)
                .param("id", claim.id())
                .param("attempt", claim.attempt())
                .update() == 1;
    }

    void deleteAll(String userId) {
        jdbc.sql("DELETE FROM questions WHERE user_id = :userId").param("userId", userId).update();
    }

    int deleteAskedBefore(Instant time) {
        return jdbc.sql("DELETE FROM questions WHERE asked_at < :time")
                .param("time", Timestamps.toDatabase(time))
                .update();
    }

    record Claim(UUID id, int attempt, Instant askedAt) {
    }
}
