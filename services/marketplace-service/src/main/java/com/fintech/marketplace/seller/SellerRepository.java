package com.fintech.marketplace.seller;

import com.fintech.marketplace.common.Audit;
import com.fintech.marketplace.common.Timestamps;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class SellerRepository {

    private static final String SELECT = """
            SELECT id, user_id, shop_name, currency, escrow_account_id, payout_account_id, created_at
            FROM sellers
            """;

    private static final RowMapper<Seller> SELLER = (rs, rowNum) -> new Seller(
            rs.getObject("id", UUID.class),
            rs.getString("user_id"),
            rs.getString("shop_name"),
            rs.getString("currency"),
            rs.getObject("escrow_account_id", UUID.class),
            rs.getObject("payout_account_id", UUID.class),
            Timestamps.fromDatabase(rs, "created_at"));

    private final JdbcClient jdbc;

    SellerRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    boolean insert(Seller seller, Audit audit) {
        return jdbc.sql("""
                        INSERT INTO sellers (id, user_id, shop_name, currency, escrow_account_id, payout_account_id,
                                             created_at, request_id, actor_id)
                        VALUES (:id, :userId, :shopName, :currency, :escrowAccountId, :payoutAccountId,
                                :createdAt, :requestId, :actorId)
                        ON CONFLICT (user_id) DO NOTHING
                        """)
                .param("id", seller.id())
                .param("userId", seller.userId())
                .param("shopName", seller.shopName())
                .param("currency", seller.currency())
                .param("escrowAccountId", seller.escrowAccountId())
                .param("payoutAccountId", seller.payoutAccountId())
                .param("createdAt", Timestamps.toDatabase(seller.createdAt()))
                .param("requestId", audit.requestId())
                .param("actorId", audit.actorId())
                .update() == 1;
    }

    Optional<Seller> findByUser(String userId) {
        return jdbc.sql(SELECT + "WHERE user_id = :userId").param("userId", userId).query(SELLER).optional();
    }

    Optional<Seller> findById(UUID id) {
        return jdbc.sql(SELECT + "WHERE id = :id").param("id", id).query(SELLER).optional();
    }
}
