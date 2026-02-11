package com.gridgain.demo.rollup;

import org.apache.ignite.client.IgniteClient;
import org.apache.ignite.table.ContinuousQueryOptions;
import org.apache.ignite.table.ContinuousQueryWatermark;
import org.apache.ignite.tx.TransactionOptions;

import java.util.logging.Logger;

public class EventRollupServiceClient {
    private static final Logger log =  Logger.getLogger(EventRollupServiceClient.class.getName());

    private EventListener listener;

    private final long rollupNumber;

    public static void main(String[] args) {
        var app = new EventRollupServiceClient(1);
        app.run();
    }

    public EventRollupServiceClient(long rollupNumber) {
        this.rollupNumber = rollupNumber;
    }

    public void run()  {
        log.info("Initialising service " + this.getClass().getName());
        try (var ignite = IgniteClient.builder()
                .addresses("127.0.0.1:10800")
                .build()){
            var sourceCache = CommonRollupService.getTable(ignite, CommonRollupService.SOURCE_TABLE_NAME);
            var destinationCache = CommonRollupService.getTable(ignite, CommonRollupService.DESTINATION_TABLE_NAME);
            listener = new EventListener(ignite, destinationCache, rollupNumber);

            log.info("Executing service " + this.getClass().getName());
            var tx = ignite.transactions().begin(new TransactionOptions().readOnly(true));
            try {
                CommonRollupService.bulkUpdate(ignite, rollupNumber, null, tx);
            } finally {
                tx.commit();
            }
            var wm = ContinuousQueryWatermark.afterTransaction(tx);
            sourceCache.queryContinuously(listener, ContinuousQueryOptions.builder()
                    .watermark(wm)
                    .build());

            Thread.currentThread().join();
        } catch (InterruptedException e) {
            log.info("Shutting down service " + this.getClass().getName());
            listener.cancel();
            throw new RuntimeException(e);
        }
    }
}
