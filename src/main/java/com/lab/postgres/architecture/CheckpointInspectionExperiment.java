package com.lab.postgres.architecture;


import com.lab.postgres.strategy.RunLabExperiment;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Qualifier("M1_Observe_PostgreSQL_checkpoint_inspection")
public class CheckpointInspectionExperiment implements RunLabExperiment {

    private final JdbcTemplate jdbcTemplate;

    public CheckpointInspectionExperiment(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final String CHECKPOINT_STAT_SQL = """
            Select 
                num_timed,
                num_requested,
                num_done,
                write_time,
                sync_time,
                buffers_written,
                slru_written
            from pg_stat_checkpointer
            """;



    private CheckpointStats getCheckpointStats() {
        return jdbcTemplate.queryForObject(
                CHECKPOINT_STAT_SQL,
                (rs,rowNum) -> new CheckpointStats(
                        rs.getLong("num_timed"),
                        rs.getLong("num_requested"),
                        rs.getLong("num_done"),
                        rs.getDouble("write_time"),
                        rs.getDouble("sync_time"),
                        rs.getLong("buffers_written"),
                        rs.getLong("slru_written")
                )
        );
    }

    private void printStats(CheckpointStats stats) {

        System.out.println("Timed checkpoints: " + stats.numTimed());
        System.out.println("Requested checkpoints: " + stats.numRequested());
        System.out.println("Completed checkpoints: " + stats.numDone());
        System.out.println("Write time (ms): " + stats.writeTime());
        System.out.println("Sync time (ms): " + stats.syncTime());
        System.out.println("Buffers written: " + stats.buffersWritten());
        System.out.println("SLRU buffers written: " + stats.slruWritten());
    }

    @Override
    public void run() throws Exception {
        System.out.println("\n==========================================");
        System.out.println("POSTGRESQL CHECKPOINT EXPERIMENT");
        System.out.println("==========================================");

        // Step1: Capture statistics before checkpoint
        CheckpointStats before = getCheckpointStats();
        System.out.println("\n--- BEFORE CHECKPOINT ---");
        printStats(before);

        // Step 2: Execute a manual checkpoint
        System.out.println("\nExecuting CHECKPOINT...");
        jdbcTemplate.execute("CHECKPOINT");
        System.out.println("Checkpoint completed.");

        // Step 3: Capture statistics after checkpoint
        CheckpointStats after = getCheckpointStats();
        System.out.println("\n--- AFTER CHECKPOINT ---");
        printStats(after);

        // Step 4: Calculate differences
        System.out.println("\n--- STATISTICS DIFFERENCE ---");

        System.out.println("Timed checkpoints: "
                + (after.numTimed() - before.numTimed()));

        System.out.println("Requested checkpoints: "
                + (after.numRequested() - before.numRequested()));

        System.out.println("Completed checkpoints: "
                + (after.numDone() - before.numDone()));

        System.out.println("Write time (ms): "
                + (after.writeTime() - before.writeTime()));

        System.out.println("Sync time (ms): "
                + (after.syncTime() - before.syncTime()));

        System.out.println("Buffers written: "
                + (after.buffersWritten() - before.buffersWritten()));

        System.out.println("SLRU buffers written: "
                + (after.slruWritten() - before.slruWritten()));

        System.out.println("\n==========================================");
        System.out.println("EXPERIMENT FINISHED");
        System.out.println("==========================================");
    }


    private record CheckpointStats(
            long numTimed,
            long numRequested,
            long numDone,
            double writeTime,
            double syncTime,
            long buffersWritten,
            long slruWritten
    ) {}















}
