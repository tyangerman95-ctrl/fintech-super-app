package com.fintech.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AccountsServiceApplicationTests extends AccountsIntegrationTest {

    @Test
    void healthIsUp() {
        assertThat(get("/actuator/health").body().get("status").asString()).isEqualTo("UP");
    }

    @Test
    void entriesTableHasMonthlyPartitionsAhead() {
        Integer partitions = jdbc.sql("""
                        SELECT count(*)
                        FROM pg_inherits i
                        JOIN pg_class parent ON parent.oid = i.inhparent
                        WHERE parent.relname = 'entries'
                        """)
                .query(Integer.class)
                .single();
        assertThat(partitions).isGreaterThanOrEqualTo(5);
    }

    @Test
    void newEntriesLandInMonthlyPartitionNotDefault() {
        openFundedAccount(100);

        Integer inDefault = jdbc.sql("SELECT count(*) FROM entries_default").query(Integer.class).single();
        assertThat(inDefault).isZero();
    }
}
