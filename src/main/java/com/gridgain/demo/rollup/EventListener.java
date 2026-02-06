package com.gridgain.demo.rollup;

import org.apache.ignite.client.IgniteClient;
import org.apache.ignite.table.RecordView;
import org.apache.ignite.table.TableRowEventBatch;

import java.util.concurrent.Flow;

public class EventListener implements Flow.Subscriber<TableRowEventBatch<RollupTable>> {
    private Flow.Subscription subscription;
    private final Long rollupNumber;
    private final RecordView<RollupTable> targetTable;
    private final IgniteClient ignite;

    public EventListener(IgniteClient ignite, RecordView<RollupTable> targetTable, Long rollupNumber) {
        this.ignite = ignite;
        this.rollupNumber = rollupNumber;
        this.targetTable = targetTable;
    }

    public void cancel() {
        subscription.cancel();
    }

    @Override
    public void onSubscribe(Flow.Subscription subscription) {
        this.subscription = subscription;
        subscription.request(10);
    }

    @Override
    public void onNext(TableRowEventBatch<RollupTable> item) {

        for (var r : item.rows()) {
            ignite.transactions().runInTransaction(tx -> {
                var currentRecord = targetTable.get(tx, new RollupTable(r.entry().id(), rollupNumber, 0L));

                var oldVal = 0L;
                if (currentRecord != null) {
                    oldVal = currentRecord.value();
                }
                var val = switch (r.type()) {
                    case CREATED -> r.entry().value();
                    case UPDATED -> r.entry().value() - r.oldEntry().value();
                    case REMOVED -> -r.oldEntry().value();
                    case ARCHIVED -> 0L;
                };

                var newVal = new RollupTable(r.entry().id(), rollupNumber, oldVal + val);

                targetTable.upsert(tx, newVal);
            });
        }
    }

    @Override
    public void onError(Throwable throwable) {

    }

    @Override
    public void onComplete() {

    }
}
