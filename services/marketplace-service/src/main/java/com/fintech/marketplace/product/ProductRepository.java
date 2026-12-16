package com.fintech.marketplace.product;

import com.fintech.marketplace.common.Audit;
import com.fintech.marketplace.common.Timestamps;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class ProductRepository {

    private static final String SELECT = """
            SELECT p.id, p.seller_id, s.shop_name, p.title, p.description, p.price, p.currency, p.stock, p.created_at
            FROM products p JOIN sellers s ON s.id = p.seller_id
            """;

    private static final RowMapper<Product> PRODUCT = (rs, rowNum) -> new Product(
            rs.getObject("id", UUID.class),
            rs.getObject("seller_id", UUID.class),
            rs.getString("shop_name"),
            rs.getString("title"),
            rs.getString("description"),
            rs.getLong("price"),
            rs.getString("currency"),
            rs.getInt("stock"),
            Timestamps.fromDatabase(rs, "created_at"));

    private final JdbcClient jdbc;

    ProductRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void insert(Product product, Audit audit) {
        jdbc.sql("""
                        INSERT INTO products (id, seller_id, title, description, price, currency, stock,
                                              created_at, request_id, actor_id)
                        VALUES (:id, :sellerId, :title, :description, :price, :currency, :stock,
                                :createdAt, :requestId, :actorId)
                        """)
                .param("id", product.id())
                .param("sellerId", product.sellerId())
                .param("title", product.title())
                .param("description", product.description())
                .param("price", product.price())
                .param("currency", product.currency())
                .param("stock", product.stock())
                .param("createdAt", Timestamps.toDatabase(product.createdAt()))
                .param("requestId", audit.requestId())
                .param("actorId", audit.actorId())
                .update();
    }

    Optional<Product> findById(UUID id) {
        return jdbc.sql(SELECT + "WHERE p.id = :id").param("id", id).query(PRODUCT).optional();
    }

    List<Product> findPage(UUID before, int limit) {
        return jdbc.sql(SELECT + """
                        WHERE CAST(:before AS uuid) IS NULL OR p.id < CAST(:before AS uuid)
                        ORDER BY p.id DESC
                        LIMIT :limit
                        """)
                .param("before", before)
                .param("limit", limit)
                .query(PRODUCT)
                .list();
    }

    List<Product> findPageOfSeller(UUID sellerId, UUID before, int limit) {
        return jdbc.sql(SELECT + """
                        WHERE p.seller_id = :sellerId
                          AND (CAST(:before AS uuid) IS NULL OR p.id < CAST(:before AS uuid))
                        ORDER BY p.id DESC
                        LIMIT :limit
                        """)
                .param("sellerId", sellerId)
                .param("before", before)
                .param("limit", limit)
                .query(PRODUCT)
                .list();
    }

    boolean reserve(UUID id, int quantity) {
        return jdbc.sql("UPDATE products SET stock = stock - :quantity WHERE id = :id AND stock >= :quantity")
                .param("id", id)
                .param("quantity", quantity)
                .update() == 1;
    }

    void release(UUID id, int quantity) {
        jdbc.sql("UPDATE products SET stock = stock + :quantity WHERE id = :id")
                .param("id", id)
                .param("quantity", quantity)
                .update();
    }
}
