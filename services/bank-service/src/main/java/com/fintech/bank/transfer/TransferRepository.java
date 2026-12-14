package com.fintech.bank.transfer;

import com.fintech.bank.common.Audit;
import com.fintech.bank.common.Timestamps;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class TransferRepository {

    private static final RowMapper<Transfer> TRANSFER = (rs, rowNum) -> new Transfer(
            rs.getObject("id", UUID.class),
            rs.getObject("client_id", UUID.class),
            rs.getObject("from_account_id", UUID.class),
            rs.getObject("to_account_id", UUID.class),
            rs.getObject("recipient_client_id", UUID.class),
            rs.getLong("amount"),
            rs.getString("currency"),
            rs.getObject("payment_id", UUID.class),
            Timestamps.fromDatabase(rs, "created_at"));

    private final JdbcClient jdbc;

    TransferRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void insert(Transfer transfer, Audit audit) {
        jdbc.sql("""
                        INSERT INTO transfers (id, client_id, from_account_id, to_account_id, recipient_client_id,
                                               amount, currency, payment_id, created_at, request_id, actor_id)
                        VALUES (:id, :clientId, :fromAccountId, :toAccountId, :recipientClientId,
                                :amount, :currency, :paymentId, :createdAt, :requestId, :actorId)
                        """)
                .param("id", transfer.id())
                .param("clientId", transfer.clientId())
                .param("fromAccountId", transfer.fromAccountId())
                .param("toAccountId", transfer.toAccountId())
                .param("recipientClientId", transfer.recipientClientId())
                .param("amount", transfer.amount())
                .param("currency", transfer.currency())
                .param("paymentId", transfer.paymentId())
                .param("createdAt", Timestamps.toDatabase(transfer.createdAt()))
                .param("requestId", audit.requestId())
                .param("actorId", audit.actorId())
                .update();
    }

    Optional<Transfer> findByPaymentId(UUID paymentId) {
        return jdbc.sql("""
                        SELECT id, client_id, from_account_id, to_account_id, recipient_client_id, amount, currency,
                               payment_id, created_at
                        FROM transfers
                        WHERE payment_id = :paymentId
                        """)
                .param("paymentId", paymentId)
                .query(TRANSFER)
                .optional();
    }

    Optional<Transfer> findOwned(UUID clientId, UUID id) {
        return jdbc.sql("""
                        SELECT id, client_id, from_account_id, to_account_id, recipient_client_id, amount, currency,
                               payment_id, created_at
                        FROM transfers
                        WHERE id = :id AND client_id = :clientId
                        """)
                .param("id", id)
                .param("clientId", clientId)
                .query(TRANSFER)
                .optional();
    }
}
