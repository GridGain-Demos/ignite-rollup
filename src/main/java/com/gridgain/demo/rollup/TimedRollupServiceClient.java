package com.gridgain.demo.rollup;

import org.apache.ignite.client.IgniteClient;
import org.apache.ignite.table.RecordView;

import java.util.Timer;
import java.util.TimerTask;
import java.util.logging.Logger;

public class TimedRollupServiceClient {
    private static final Logger log = Logger.getLogger(TimedRollupServiceClient.class.getName());

    long rollupFrequency;

    private RecordView<RollupTable> destCache;

    private final long rollupNumber;

    public static void main(String[] args) {
        var app = new TimedRollupServiceClient(2, 5000);
        app.run();
    }

    public TimedRollupServiceClient(long rollupNumber, long rollupFrequency) {
        this.rollupNumber = rollupNumber;
        this.rollupFrequency = rollupFrequency;
    }

    public long getRollupFrequency() {
        return rollupFrequency;
    }

    public void run() {
        log.info("Initialising service " + this.getClass().getName());
        try (var ignite = IgniteClient.builder()
                .addresses("127.0.0.1:10800")
                .loggerFactory(System::getLogger)
                .build()) {
            destCache = ignite.tables().table("ROLLUP_TABLE").recordView(RollupTable.class);
            Timer job = new Timer();

            log.info("Executing service " + this.getClass().getName());
            job.schedule(new DoRollup("Rollup Service", ignite), 0, getRollupFrequency());

            Thread.currentThread().join();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    private class DoRollup extends TimerTask {
        private final String serviceName;
        private final IgniteClient ignite;

        public DoRollup(String serviceName, IgniteClient ignite) {
            this.serviceName = serviceName;
            this.ignite = ignite;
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
