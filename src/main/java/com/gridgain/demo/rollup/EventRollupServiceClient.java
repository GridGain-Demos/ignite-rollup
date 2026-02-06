package com.gridgain.demo.rollup;

import org.apache.ignite.client.IgniteClient;
import org.apache.ignite.table.RecordView;

import java.util.logging.Logger;

public class EventRollupServiceClient {
    IgniteClient ignite;
    Logger log;

    private RecordView<RollupTable> sourceCache;
    private RecordView<RollupTable> destCache;

    private EventListener listener;
//    private QueryCursor<Cache.Entry<RollupTable,RollupValue>> cursor;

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
        sourceCache = ignite.tables().table("BASE").recordView(RollupTable.class);
        destCache = ignite.tables().table("ROLLUP_TABLE").recordView(RollupTable.class);
        listener = new EventListener(ignite, destCache, rollupNumber);
    }

    public void execute()  {
        log.info("Executing service " + this.getClass().getName());
        sourceCache.queryContinuously(listener, null);
    }
}
