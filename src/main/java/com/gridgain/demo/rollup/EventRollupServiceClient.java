package com.gridgain.demo.rollup;

import org.apache.ignite.client.IgniteClient;
import org.apache.ignite.table.ContinuousQueryOptions;
import org.apache.ignite.table.ContinuousQueryWatermark;
import org.apache.ignite.table.RecordView;
import org.apache.ignite.tx.TransactionOptions;

import java.util.logging.Logger;

public class EventRollupServiceClient {
    private IgniteClient ignite;
    private static Logger log =  Logger.getLogger(EventRollupServiceClient.class.getName());

    private RecordView<RollupTable> sourceCache;
    private RecordView<RollupTable> destCache;

    private EventListener listener;

    private final long rollupNumber;

    public static void main(String[] args) {
        var app = new EventRollupServiceClient(1);
        app.init();
        app.execute();
    }

    public EventRollupServiceClient(long rollupNumber) {
        this.rollupNumber = rollupNumber;
    }

    public void cancel() {
        log.info("Cancelling service " + this.getClass().getName());
        if (listener != null) {
            listener.cancel();
        }
    }

    public void init()  {
        log.info("Initialising service " + this.getClass().getName());
        ignite = IgniteClient.builder()
                .addresses("127.0.0.1:10800")
                .build();
        sourceCache = ignite.tables().table("BASE").recordView(RollupTable.class);
        destCache = ignite.tables().table("ROLLUP_TABLE").recordView(RollupTable.class);
        listener = new EventListener(ignite, destCache, rollupNumber);
    }

    public void execute()  {
        log.info("Executing service " + this.getClass().getName());
        var tx = ignite.transactions().begin(new TransactionOptions().readOnly(true));
        try {
            var query = "select b.foreignKey, sum(b.data) from base b group by b.foreignKey";
            try (var cursor = ignite.sql().execute(null, query)) {
                while (cursor.hasNext()) {
                    var r = cursor.next();
                    var id = r.longValue (0);
                    var value = r.decimalValue (1);
                    destCache.upsert(null, new RollupTable(id, rollupNumber, value.longValue()));
                }
            }
        }
        finally {
            tx.commit();
        }
        var wm = ContinuousQueryWatermark.afterTransaction(tx);
        sourceCache.queryContinuously(listener, ContinuousQueryOptions.builder()
                        .watermark(wm)
                        .build());
    }
}
