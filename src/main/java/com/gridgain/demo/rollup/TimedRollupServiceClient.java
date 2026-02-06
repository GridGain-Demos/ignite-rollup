package com.gridgain.demo.rollup;

import org.apache.ignite.client.IgniteClient;
import org.apache.ignite.table.RecordView;

import java.util.Timer;
import java.util.TimerTask;
import java.util.logging.Logger;

public class TimedRollupServiceClient {
    private IgniteClient ignite;
    Logger log;

    long rollupFrequency = 1000;
    private Timer job;

    private RecordView<RollupTable> sourceCache;
    private RecordView<RollupTable> destCache;

    private final long rollupNumber;

    public static void main(String[] args) {
        var app = new EventRollupServiceClient(1);
        app.init();
        app.execute();
    }

    public TimedRollupServiceClient(long rollupNumber, long rollupFrequency) {
        this.rollupNumber = rollupNumber;
        this.rollupFrequency = rollupFrequency;
    }

    public long getRollupFrequency() {
        return rollupFrequency;
    }

    public void cancel() {
        log.info("Cancelling service " + this.getClass().getName());
        job.cancel();
    }

    public void init() throws Exception {
        log.info("Initialising service " + this.getClass().getName());
        sourceCache = ignite.tables().table("BASE").recordView(RollupTable.class);
        destCache = ignite.tables().table("ROLLUP_TABLE").recordView(RollupTable.class);
        job = new Timer();
    }

    public void execute() throws Exception {
        log.info("Executing service " + this.getClass().getName());
        job.schedule(new DoRollup("Rollup Service"), 0, getRollupFrequency());
    }

    private class DoRollup extends TimerTask {
        private final String serviceName;

        public DoRollup(String serviceName) {
            this.serviceName = serviceName;
        }

        public String getServiceName() {
            return serviceName;
        }

        @Override
        public void run() {
            log.info("Run rollup service " + getServiceName());
            var query = "select b.foreignKey, sum(b.data) from base b group by b.foreignKey";
            try (var cursor = ignite.sql().execute(null, query)) {
                while (cursor.hasNext()) {
                    var r = cursor.next();
                    var id = r.longValue (0);
                    var value = r.decimalValue (1);
                    // TODO: check if value needs updating
                    destCache.upsert(null, new RollupTable(id, rollupNumber, value.longValue()));
                }
            }
        }
    }
}
