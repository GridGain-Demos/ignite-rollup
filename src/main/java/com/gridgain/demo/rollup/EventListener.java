package com.gridgain.demo.rollup;

import org.apache.ignite.Ignite;
import org.apache.ignite.table.RecordView;
import org.apache.ignite.table.TableRowEventBatch;

import java.util.concurrent.Flow;
import java.util.logging.Logger;

public class EventListener implements Flow.Subscriber<TableRowEventBatch<RollupTable>> {
    private Flow.Subscription subscription;
    private final Long rollupNumber;
    private final RecordView<RollupTable> targetTable;
    private final Ignite ignite;
    private static final Logger log =  Logger.getLogger(EventListener.class.getName());

    public EventListener(Ignite ignite, RecordView<RollupTable> targetTable, Long rollupNumber) {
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
            log.info("Processing " +  r);
            ignite.transactions().runInTransaction(tx -> {
                RollupTable currentRecord;
                Long fk;
                if (r.entry() != null) {
                    fk = r.entry().foreignKey();
                }
                else {
                    fk = r.oldEntry().foreignKey();
                }
                currentRecord = targetTable.get(tx, new RollupTable(fk, rollupNumber, 0L));

                var oldVal = 0L;
                if (currentRecord != null) {
                    oldVal = currentRecord.data();
                }
                var val = switch (r.type()) {
                    case CREATED -> r.entry().data();
                    case UPDATED -> r.entry().data() - r.oldEntry().data();
                    case REMOVED -> -r.oldEntry().data();
                    case ARCHIVED -> 0L;
                };

                var newVal = new RollupTable(fk, rollupNumber, oldVal + val);

                targetTable.upsert(tx, newVal);
            });
        }
    }

    @Override
    public void onError(Throwable throwable) {
        log.severe("Error" + throwable.getLocalizedMessage());
    }

    @Override
    public void onComplete() {
        log.info("Continuous query complete");
    }
}
