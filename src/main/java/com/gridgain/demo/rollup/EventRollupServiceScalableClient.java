package com.gridgain.demo.rollup;

import org.apache.ignite.client.IgniteClient;
import org.apache.ignite.compute.BroadcastJobTarget;
import org.apache.ignite.compute.ComputeJob;
import org.apache.ignite.compute.JobDescriptor;
import org.apache.ignite.compute.JobExecutionContext;
import org.apache.ignite.deployment.DeploymentUnit;
import org.apache.ignite.lang.CancelHandle;
import org.apache.ignite.table.ContinuousQueryOptions;
import org.apache.ignite.table.ContinuousQueryWatermark;
import org.apache.ignite.tx.TransactionOptions;
import sun.misc.Signal;

import java.util.concurrent.*;
import java.util.logging.Logger;

public class EventRollupServiceScalableClient {
    private static final Logger log =  Logger.getLogger(EventRollupServiceScalableClient.class.getName());

    private final long rollupNumber;

    public static void main(String[] args) {
        var app = new EventRollupServiceScalableClient(1);
        app.run();
    }

    public EventRollupServiceScalableClient(long rollupNumber) {
        this.rollupNumber = rollupNumber;
    }

    public void run()  {
        log.info("Initialising service " + this.getClass().getName());
        var cancelHandle = CancelHandle.create();
        Signal.handle(new Signal("INT"), sig -> {
            log.info("Shutting down service " + this.getClass().getName());
            cancelHandle.cancel();
            System.exit(0);
        });
        try (var ignite = IgniteClient.builder()
                .addresses("127.0.0.1:10800")
                .build()){
            log.info("Executing service " + this.getClass().getName());

            CommonRollupService.getTable(ignite, CommonRollupService.SOURCE_TABLE_NAME);

            var job = JobDescriptor.builder(EventRollupJob.class)
                    .units(new DeploymentUnit("rollup", "1.0.0"))
                    .build();
            var target = BroadcastJobTarget.table("BASE");
            ignite.compute().execute(target, job, rollupNumber, cancelHandle.token());

            Thread.currentThread().join();
        } catch (InterruptedException e) {
            log.info("Shutting down service " + this.getClass().getName());
            cancelHandle.cancel();
            throw new RuntimeException(e);
        }
    }

    public static class EventRollupJob implements ComputeJob<Long, Void> {
        public EventRollupJob() {
        }

        private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        @Override
        public CompletableFuture<Void> executeAsync(JobExecutionContext jobExecutionContext, Long rollupNumber) {
            var sourceCache = CommonRollupService.getTable(jobExecutionContext.ignite(), CommonRollupService.SOURCE_TABLE_NAME);
            var destinationCache = CommonRollupService.getTable(jobExecutionContext.ignite(), CommonRollupService.DESTINATION_TABLE_NAME);
            var listener = new EventListener(jobExecutionContext.ignite(), destinationCache, rollupNumber);

            log.info("Executing service " + this.getClass().getName());
            var tx = jobExecutionContext.ignite().transactions().begin(new TransactionOptions().readOnly(true));
            try {
                CommonRollupService.bulkUpdate(jobExecutionContext.ignite(), rollupNumber, jobExecutionContext.partition(), tx);
            } finally {
                tx.commit();
            }
            var wm = ContinuousQueryWatermark.afterTransaction(tx);
            sourceCache.queryContinuously(listener, ContinuousQueryOptions.builder()
                    .watermark(wm)
                    .partitions(jobExecutionContext.partition())
                    .build());

            var fut = new CompletableFuture<Void>();

            executor.scheduleAtFixedRate(() -> {
                if (jobExecutionContext.isCancelled()) {
                    listener.cancel();
                    executor.shutdownNow();
                    fut.complete(null);
                }
            }, 100, 500, TimeUnit.MILLISECONDS);

            return fut;
        }
    }
}
