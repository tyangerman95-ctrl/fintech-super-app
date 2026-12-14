package com.fintech.notification.preference;

import com.fintech.notification.common.Timestamps;
import com.fintech.notification.delivery.Channel;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class PreferenceRepository {

    private final JdbcClient jdbc;

    PreferenceRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<Preferences> find(String userId) {
        return jdbc.sql("""
                        SELECT locale, push_enabled, sms_enabled, email_enabled
                        FROM preferences
                        WHERE user_id = :userId
                        """)
                .param("userId", userId)
                .query((rs, rowNum) -> {
                    Set<Channel> channels = EnumSet.noneOf(Channel.class);
                    if (rs.getBoolean("push_enabled")) {
                        channels.add(Channel.PUSH);
                    }
                    if (rs.getBoolean("sms_enabled")) {
                        channels.add(Channel.SMS);
                    }
                    if (rs.getBoolean("email_enabled")) {
                        channels.add(Channel.EMAIL);
                    }
                    return new Preferences(rs.getString("locale"), channels);
                })
                .optional();
    }

    void save(String userId, Preferences preferences, Instant now) {
        jdbc.sql("""
                        INSERT INTO preferences (user_id, locale, push_enabled, sms_enabled, email_enabled, updated_at)
                        VALUES (:userId, :locale, :push, :sms, :email, :now)
                        ON CONFLICT (user_id) DO UPDATE
                        SET locale = EXCLUDED.locale, push_enabled = EXCLUDED.push_enabled,
                            sms_enabled = EXCLUDED.sms_enabled, email_enabled = EXCLUDED.email_enabled,
                            updated_at = EXCLUDED.updated_at
                        """)
                .param("userId", userId)
                .param("locale", preferences.locale())
                .param("push", preferences.channels().contains(Channel.PUSH))
                .param("sms", preferences.channels().contains(Channel.SMS))
                .param("email", preferences.channels().contains(Channel.EMAIL))
                .param("now", Timestamps.toDatabase(now))
                .update();
    }
}
