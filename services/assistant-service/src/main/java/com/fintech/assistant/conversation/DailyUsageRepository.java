package com.fintech.assistant.conversation;

import java.time.LocalDate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class DailyUsageRepository {

    private final JdbcClient jdbc;

    DailyUsageRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    boolean take(String userId, LocalDate day, int limit) {
        return limit > 0 && jdbc.sql("""
                        INSERT INTO daily_usage AS u (user_id, day, questions)
                        VALUES (:userId, :day, 1)
                        ON CONFLICT (user_id, day) DO UPDATE SET questions = u.questions + 1
                        WHERE u.questions < :limit
                        """)
                .param("userId", userId)
                .param("day", day)
                .param("limit", limit)
                .update() == 1;
    }

    void giveBack(String userId, LocalDate day) {
        jdbc.sql("""
                        UPDATE daily_usage SET questions = questions - 1
                        WHERE user_id = :userId AND day = :day AND questions > 0
                        """)
                .param("userId", userId)
                .param("day", day)
                .update();
    }

    int used(String userId, LocalDate day) {
        return jdbc.sql("SELECT questions FROM daily_usage WHERE user_id = :userId AND day = :day")
                .param("userId", userId)
                .param("day", day)
                .query(Integer.class)
                .optional()
                .orElse(0);
    }

    void deleteBefore(LocalDate day) {
        jdbc.sql("DELETE FROM daily_usage WHERE day < :day").param("day", day).update();
    }
}
