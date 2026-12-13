package com.fintech.bank.client;

import com.fintech.bank.common.Audit;
import com.fintech.bank.common.Timestamps;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ClientRepository {

    private static final String COLUMNS = "id, user_id, phone, first_name, last_name, created_at";

    private static final RowMapper<Client> CLIENT = (rs, rowNum) -> new Client(
            rs.getObject("id", UUID.class),
            rs.getString("user_id"),
            rs.getString("phone"),
            rs.getString("first_name"),
            rs.getString("last_name"),
            Timestamps.fromDatabase(rs, "created_at"));

    private final JdbcClient jdbc;

    ClientRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Client> findByUserId(String userId) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM clients WHERE user_id = :userId")
                .param("userId", userId)
                .query(CLIENT)
                .optional();
    }

    public Optional<Client> findByPhone(String phone) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM clients WHERE phone = :phone")
                .param("phone", phone)
                .query(CLIENT)
                .optional();
    }

    public Optional<Client> findById(UUID id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM clients WHERE id = :id")
                .param("id", id)
                .query(CLIENT)
                .optional();
    }

    boolean insert(Client client, Audit audit) {
        return jdbc.sql("""
                        INSERT INTO clients (id, user_id, phone, first_name, last_name, created_at, request_id, actor_id)
                        VALUES (:id, :userId, :phone, :firstName, :lastName, :createdAt, :requestId, :actorId)
                        ON CONFLICT DO NOTHING
                        """)
                .param("id", client.id())
                .param("userId", client.userId())
                .param("phone", client.phone())
                .param("firstName", client.firstName())
                .param("lastName", client.lastName())
                .param("createdAt", Timestamps.toDatabase(client.createdAt()))
                .param("requestId", audit.requestId())
                .param("actorId", audit.actorId())
                .update() == 1;
    }
}
