package com.gridgain.demo.rollup;

import org.apache.ignite.Ignite;
import org.apache.ignite.catalog.definitions.TableDefinition;
import org.apache.ignite.table.RecordView;
import org.apache.ignite.table.partition.Partition;
import org.apache.ignite.tx.Transaction;

public class CommonRollupService {
    public final static String SOURCE_TABLE_NAME = "BASE";
    public final static String DESTINATION_TABLE_NAME = "ROLLUP_TABLE";

    public static RecordView<RollupTable> getTable(Ignite ignite, String name) {
        var table = ignite.tables().table(name);
        if (table == null) {
            var baseTableConfiguration = TableDefinition.builder(name)
                    .record(RollupTable.class)
                    .ifNotExists()
                    .colocateBy("foreignKey")
                    .build();
            table = ignite.catalog().createTable(baseTableConfiguration);
        }
        return table.recordView(RollupTable.class);
    }

    public static void bulkUpdate(Ignite ignite, Long rollupNumber, Partition partition, Transaction tx) {
        var destinationCache = getTable(ignite, DESTINATION_TABLE_NAME);
        var query = "select b.foreignKey, sum(b.data) from base b";
        if (partition != null) {
            query += " where __partition_id = " + partition.id();
        }
        query += " group by b.foreignKey";
        try (var cursor = ignite.sql().execute(tx, query)) {
            ignite.transactions().runInTransaction(txrw -> {
                while (cursor.hasNext()) {
                    var r = cursor.next();
                    var id = r.longValue(0);
                    var value = r.decimalValue(1);
                    // TODO: check if value needs updating
                    destinationCache.upsert(txrw, new RollupTable(id, rollupNumber, value.longValue()));
                }
            });
        }

    }
}
