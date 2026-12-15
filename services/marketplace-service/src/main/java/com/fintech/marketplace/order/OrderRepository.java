package com.fintech.marketplace.order;

import com.fintech.marketplace.common.Audit;
import com.fintech.marketplace.common.Timestamps;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class OrderRepository {

    private static final int MAX_TEXT_LENGTH = 500;

    private static final String SELECT = """
            SELECT id, buyer_id, seller_id, product_id, product_title, quantity, amount, currency, card_token, status,
                   card_payment_id, payment_id, refund_id, payout_id, failure_reason, key_revision, attempts, created_at
            FROM orders
            """;

    private static final String PAGE = """
             AND (CAST(:before AS uuid) IS NULL OR id < CAST(:before AS uuid))
            ORDER BY id DESC
            LIMIT :limit
            """;

    private static final RowMapper<Order> ORDER = (rs, rowNum) -> new Order(
            rs.getObject("id", UUID.class),
            rs.getString("buyer_id"),
            rs.getObject("seller_id", UUID.class),
            rs.getObject("product_id", UUID.class),
            rs.getString("product_title"),
            rs.getInt("quantity"),
            rs.getLong("amount"),
            rs.getString("currency"),
            rs.getString("card_token"),
            OrderStatus.valueOf(rs.getString("status")),
            rs.getObject("card_payment_id", UUID.class),
            rs.getObject("payment_id", UUID.class),
            rs.getObject("refund_id", UUID.class),
            rs.getObject("payout_id", UUID.class),
            rs.getString("failure_reason"),
            rs.getInt("key_revision"),
            rs.getInt("attempts"),
            Timestamps.fromDatabase(rs, "created_at"));

    private final JdbcClient jdbc;

    OrderRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void insert(Order order, Instant nextAttemptAt, Audit audit) {
        jdbc.sql("""
                        INSERT INTO orders (id, buyer_id, seller_id, product_id, product_title, quantity, amount,
                                            currency, card_token, status, next_attempt_at, created_at, updated_at,
                                            request_id, actor_id)
                        VALUES (:id, :buyerId, :sellerId, :productId, :productTitle, :quantity, :amount,
                                :currency, :cardToken, :status, :nextAttemptAt, :createdAt, :createdAt,
                                :requestId, :actorId)
                        """)
                .param("id", order.id())
                .param("buyerId", order.buyerId())
                .param("sellerId", order.sellerId())
                .param("productId", order.productId())
                .param("productTitle", order.productTitle())
                .param("quantity", order.quantity())
                .param("amount", order.amount())
                .param("currency", order.currency())
                .param("cardToken", order.cardToken())
                .param("status", order.status().name())
                .param("nextAttemptAt", Timestamps.toDatabase(nextAttemptAt))
                .param("createdAt", Timestamps.toDatabase(order.createdAt()))
                .param("requestId", audit.requestId())
                .param("actorId", audit.actorId())
                .update();
    }

    Optional<Order> findById(UUID id) {
        return jdbc.sql(SELECT + "WHERE id = :id").param("id", id).query(ORDER).optional();
    }

    Optional<Order> findOfBuyer(String buyerId, UUID id) {
        return jdbc.sql(SELECT + "WHERE id = :id AND buyer_id = :buyerId")
                .param("id", id)
                .param("buyerId", buyerId)
                .query(ORDER)
                .optional();
    }

    List<Order> pageOfBuyer(String buyerId, UUID before, int limit) {
        return jdbc.sql(SELECT + "WHERE buyer_id = :buyerId" + PAGE)
                .param("buyerId", buyerId)
                .param("before", before)
                .param("limit", limit)
                .query(ORDER)
                .list();
    }

    List<Order> pageOfSeller(UUID sellerId, UUID before, int limit) {
        return jdbc.sql(SELECT + "WHERE seller_id = :sellerId" + PAGE)
                .param("sellerId", sellerId)
                .param("before", before)
                .param("limit", limit)
                .query(ORDER)
                .list();
    }

    boolean move(UUID id, OrderStatus from, OrderStatus to, Instant nextAttemptAt) {
        return jdbc.sql("""
                        UPDATE orders
                        SET status = :to, attempts = 0, last_error = NULL, updated_at = now(),
                            next_attempt_at = :nextAttemptAt
                        WHERE id = :id AND status = :from
                        """)
                .param("id", id)
                .param("from", from.name())
                .param("to", to.name())
                .param("nextAttemptAt", nextAttemptAt == null ? null : Timestamps.toDatabase(nextAttemptAt))
                .update() == 1;
    }

    void saveCardPayment(UUID id, UUID cardPaymentId) {
        saveReference("UPDATE orders SET card_payment_id = :reference WHERE id = :id", id, cardPaymentId);
    }

    void savePayment(UUID id, UUID paymentId) {
        saveReference("UPDATE orders SET payment_id = :reference WHERE id = :id", id, paymentId);
    }

    void saveRefund(UUID id, UUID refundId) {
        saveReference("UPDATE orders SET refund_id = :reference WHERE id = :id", id, refundId);
    }

    void saveCardRefund(UUID id, UUID cardRefundId) {
        saveReference("UPDATE orders SET card_refund_id = :reference WHERE id = :id", id, cardRefundId);
    }

    void savePayout(UUID id, UUID payoutId) {
        saveReference("UPDATE orders SET payout_id = :reference WHERE id = :id", id, payoutId);
    }

    void saveFailureReason(UUID id, String reason) {
        jdbc.sql("UPDATE orders SET failure_reason = :reason WHERE id = :id")
                .param("id", id)
                .param("reason", truncate(reason))
                .update();
    }

    void scheduleRetry(Order order, Instant nextAttemptAt, String error) {
        recordAttempt(order, nextAttemptAt, error);
    }

    void parkForAttention(Order order, String error) {
        recordAttempt(order, null, error);
    }

    Optional<UUID> claimNextDue(Instant now, Duration lease) {
        return jdbc.sql("""
                        UPDATE orders
                        SET next_attempt_at = :leaseUntil
                        WHERE id = (
                            SELECT id
                            FROM orders
                            WHERE next_attempt_at <= :now
                            ORDER BY next_attempt_at
                            LIMIT 1
                            FOR UPDATE SKIP LOCKED
                        )
                        RETURNING id
                        """)
                .param("now", Timestamps.toDatabase(now))
                .param("leaseUntil", Timestamps.toDatabase(now.plus(lease)))
                .query(UUID.class)
                .optional();
    }

    long countInProgress(boolean parked) {
        return jdbc.sql("""
                        SELECT count(*)
                        FROM orders
                        WHERE status IN (:statuses) AND (next_attempt_at IS NULL) = :parked
                        """)
                .param("statuses", OrderStatus.namesInProgress())
                .param("parked", parked)
                .query(Long.class)
                .single();
    }

    private void recordAttempt(Order order, Instant nextAttemptAt, String error) {
        jdbc.sql("""
                        UPDATE orders
                        SET attempts = attempts + 1, next_attempt_at = :nextAttemptAt, last_error = :error,
                            updated_at = now()
                        WHERE id = :id AND status = :status
                        """)
                .param("id", order.id())
                .param("status", order.status().name())
                .param("nextAttemptAt", nextAttemptAt == null ? null : Timestamps.toDatabase(nextAttemptAt))
                .param("error", truncate(error))
                .update();
    }

    private void saveReference(String sql, UUID id, UUID reference) {
        jdbc.sql(sql).param("id", id).param("reference", reference).update();
    }

    private static String truncate(String text) {
        return text == null || text.length() <= MAX_TEXT_LENGTH ? text : text.substring(0, MAX_TEXT_LENGTH);
    }
}
