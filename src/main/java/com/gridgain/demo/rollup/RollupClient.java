package com.gridgain.demo.rollup;

import org.apache.ignite.catalog.definitions.TableDefinition;
import org.apache.ignite.client.IgniteClient;

public class RollupClient {
    public static void main(String[] args) {
        try (var ignite = IgniteClient.builder()
                .addresses("127.0.0.1:10800")
                .build()
        ) {
            if (ignite.tables().table("BASE") == null) {
                var baseTableConfiguration = TableDefinition.builder("BASE")
                        .record(RollupTable.class)
                        .build();
                var baseCache = ignite.catalog().createTable(baseTableConfiguration);
            }

            if (ignite.tables().table("ROLLUP_TABLE") == null) {
                var rollupTableConfiguration = TableDefinition.builder("ROLLUP_TABLE")
                        .record(RollupTable.class)
                        .build();
                var rollupCache = ignite.catalog().createTable(rollupTableConfiguration);
            }

            var eventService = new EventRollupServiceClient(1);
            var timedService = new TimedRollupServiceClient(2, 5000);
        }
    }
}
