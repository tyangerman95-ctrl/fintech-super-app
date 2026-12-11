package com.fintech.accounts.ledger;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class EntryPartitionMaintenance {

    private final JdbcClient jdbc;
    private final int monthsAhead;

    public EntryPartitionMaintenance(JdbcClient jdbc, @Value("${ledger.partition-months-ahead}") int monthsAhead) {
        this.jdbc = jdbc;
        this.monthsAhead = monthsAhead;
    }

    @Scheduled(fixedDelayString = "${ledger.partition-maintenance-interval}")
    @SchedulerLock(name = "entry-partition-maintenance", lockAtMostFor = "PT5M")
    public void createUpcomingPartitions() {
        jdbc.sql("SELECT create_entry_partitions(:monthsAhead)")
                .param("monthsAhead", monthsAhead)
                .query()
                .listOfRows();
    }
}
