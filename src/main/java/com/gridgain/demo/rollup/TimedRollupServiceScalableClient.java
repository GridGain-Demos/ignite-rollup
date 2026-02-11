package com.gridgain.demo.rollup;

import org.apache.ignite.client.IgniteClient;
import org.apache.ignite.compute.BroadcastJobTarget;
import org.apache.ignite.compute.ComputeJob;
import org.apache.ignite.compute.JobDescriptor;
import org.apache.ignite.compute.JobExecutionContext;
import org.apache.ignite.deployment.DeploymentUnit;

import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

public class TimedRollupServiceScalableClient {
    private static final Logger log = Logger.getLogger(TimedRollupServiceScalableClient.class.getName());

    long rollupFrequency;

    private final long rollupNumber;

    public static void main(String[] args) {
        var app = new TimedRollupServiceScalableClient(2, 5000);
        app.run();
    }

    public TimedRollupServiceScalableClient(long rollupNumber, long rollupFrequency) {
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
            CommonRollupService.getTable(ignite, CommonRollupService.SOURCE_TABLE_NAME);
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

            var job = JobDescriptor.builder(RollupJob.class)
                    .units(new DeploymentUnit("rollup", "1.0.0"))
                    .build();
            var target = BroadcastJobTarget.table("BASE");
            ignite.compute().execute(target, job, rollupNumber);
        }
    }

    public static class RollupJob implements ComputeJob<Long,Void> {
        public RollupJob() {}

        @Override
        public CompletableFuture<Void> executeAsync(JobExecutionContext jobExecutionContext, Long rollupNumber) {
            CommonRollupService.bulkUpdate(jobExecutionContext.ignite(), rollupNumber, jobExecutionContext.partition(), null);
            return null;
        }
    }
}
