package com.fintech.acquiring.cardpayment;

import com.fintech.acquiring.common.Audit;
import com.fintech.acquiring.common.Timestamps;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class CardPaymentRepository {

    private static final String COLUMNS = """
            id, merchant_id, merchant_reference, card_token, amount, currency, status, decline_reason, settles_at,
            refunded_amount, created_at
            """;

    private final JdbcClient jdbc;

    CardPaymentRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    boolean insert(CardPayment payment, Audit audit) {
        return jdbc.sql("""
                        INSERT INTO card_payments (id, merchant_id, merchant_reference, card_token, amount, currency,
                                                   status, decline_reason, settles_at, created_at, request_id, actor_id)
                        VALUES (:id, :merchantId, :merchantReference, :cardToken, :amount, :currency,
                                :status, :declineReason, :settlesAt, :createdAt, :requestId, :actorId)
                        ON CONFLICT (merchant_id, merchant_reference) DO NOTHING
                        """)
                .param("id", payment.id())
                .param("merchantId", payment.merchantId())
                .param("merchantReference", payment.merchantReference())
                .param("cardToken", payment.cardToken())
                .param("amount", payment.amount())
                .param("currency", payment.currency())
                .param("status", payment.status().name())
                .param("declineReason", payment.declineReason())
                .param("settlesAt", payment.settlesAt() == null ? null : Timestamps.toDatabase(payment.settlesAt()))
                .param("createdAt", Timestamps.toDatabase(payment.createdAt()))
                .param("requestId", audit.requestId())
                .param("actorId", audit.actorId())
                .update() == 1;
    }

    void settleDue(UUID id, Instant now) {
        jdbc.sql("""
                        UPDATE card_payments
                        SET status = 'CAPTURED', settles_at = NULL
                        WHERE id = :id AND status = 'PROCESSING' AND settles_at <= :now
                        """)
                .param("id", id)
                .param("now", Timestamps.toDatabase(now))
                .update();
    }

    Optional<CardPayment> find(String merchantId, UUID id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM card_payments WHERE id = :id AND merchant_id = :merchantId")
                .param("id", id)
                .param("merchantId", merchantId)
                .query(CardPaymentRepository::map)
                .optional();
    }

    Optional<CardPayment> findByReference(String merchantId, String merchantReference) {
        return jdbc.sql("SELECT " + COLUMNS + """
                         FROM card_payments
                        WHERE merchant_id = :merchantId AND merchant_reference = :merchantReference
                        """)
                .param("merchantId", merchantId)
                .param("merchantReference", merchantReference)
                .query(CardPaymentRepository::map)
                .optional();
    }

    public Optional<CardPayment> lock(String merchantId, UUID id) {
        return jdbc.sql("SELECT " + COLUMNS
                        + " FROM card_payments WHERE id = :id AND merchant_id = :merchantId FOR UPDATE")
                .param("id", id)
                .param("merchantId", merchantId)
                .query(CardPaymentRepository::map)
                .optional();
    }

    public void addRefund(UUID id, long amount) {
        jdbc.sql("UPDATE card_payments SET refunded_amount = refunded_amount + :amount WHERE id = :id")
                .param("id", id)
                .param("amount", amount)
                .update();
    }

    private static CardPayment map(ResultSet rs, int rowNum) throws SQLException {
        OffsetDateTime settlesAt = rs.getObject("settles_at", OffsetDateTime.class);
        return new CardPayment(
                rs.getObject("id", UUID.class),
                rs.getString("merchant_id"),
                rs.getString("merchant_reference"),
                rs.getString("card_token"),
                rs.getLong("amount"),
                rs.getString("currency"),
                CardPaymentStatus.valueOf(rs.getString("status")),
                rs.getString("decline_reason"),
                settlesAt == null ? null : settlesAt.toInstant(),
                rs.getLong("refunded_amount"),
                Timestamps.fromDatabase(rs, "created_at"));
    }
}
