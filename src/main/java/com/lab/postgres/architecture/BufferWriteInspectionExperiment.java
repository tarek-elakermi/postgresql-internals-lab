package com.lab.postgres.architecture;


import com.lab.postgres.strategy.RunLabExperiment;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Qualifier("M1_Observe_PostgreSQL_buffer_write_inspection")
public class BufferWriteInspectionExperiment implements RunLabExperiment {


    private final JdbcTemplate jdbcTemplate;

    public BufferWriteInspectionExperiment(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final String BACKGROUND_WRITER_SQL =
            """
            SELECT
                buffers_clean,
                maxwritten_clean,
                buffers_alloc
            FROM pg_stat_bgwriter
            """;
    private static final String CHECKPOINTER_SQL =
            """
            SELECT 
                num_timed,
                num_requested,
                num_done,
                write_time,
                sync_time,
                buffers_written,
                slru_written
            FROM pg_stat_checkpointer
            """;

    private static final String BUFFER_SIZE =
            """
            SHOW shared_buffers;
            """;
    private static final String MAX_BUFFER_PER_BACKGROUND_W_ROUND =
            """
            SHOW bgwriter_lru_maxpages;
            """;
    private static final String BACKGOURND_W_FUTURE_DEMAND_MULTIPLIER =
            """
            SHOW bgwriter_lru_multiplier;
            """;



    private BackgroundWriterStats getBackgroundWriterStats() {
        return jdbcTemplate.queryForObject(
                BACKGROUND_WRITER_SQL,
                (rs, rowNum) -> new BackgroundWriterStats(
                        rs.getLong("buffers_clean"),
                        rs.getLong("maxwritten_clean"),
                        rs.getLong("buffers_alloc")
                )
        );
    }

    private CheckpointerStats getCheckpointerStats() {
        return jdbcTemplate.queryForObject(
                CHECKPOINTER_SQL,
                (rs, rowNum) -> new CheckpointerStats(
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

    private void printBackgroundWriterStats(
            BackgroundWriterStats stats) {

        System.out.println(
                "Buffers cleaned: " + stats.buffersClean());

        System.out.println(
                "Maximum write limit reached: "
                        + stats.maxwrittenClean());

        System.out.println(
                "Buffers allocated: " + stats.buffersAlloc());
    }

    @Override
    public void run() throws Exception {
        System.out.println("\n==========================================");
        System.out.println("POSTGRESQL BUFFER WRITING INSPECTION");
        System.out.println("==========================================");

        System.out.println("\n========INITIATE INTERNAL CONFIG============");
        printBGW_BufferConfig();
        System.out.println("\n--- DONE ---");

        // Step 1: Inspect background writer statistics.
        BackgroundWriterStats backgroundWriterStats =
                getBackgroundWriterStats();
        System.out.println("\n--- BACKGROUND WRITER ---");
        printBackgroundWriterStats(backgroundWriterStats);

        // Step 2: Inspect checkpointer statistics.
        CheckpointerStats checkpointerStats =
                getCheckpointerStats();
        System.out.println("\n--- CHECKPOINTER ---");
        printCheckpointerStats(checkpointerStats);

        System.out.println("\n==========================================");
        System.out.println("INSPECTION FINISHED");
        System.out.println("==========================================");
    }

    private record BackgroundWriterStats(
            long buffersClean,
            long maxwrittenClean,
            long buffersAlloc
    ) {}

    private void printCheckpointerStats(CheckpointerStats stats) {

        System.out.println(
                "Timed checkpoints: " + stats.numTimed());

        System.out.println(
                "Requested checkpoints: " + stats.numRequested());

        System.out.println(
                "Completed checkpoints: " + stats.numDone());

        System.out.println(
                "Write time (ms): " + stats.writeTime());

        System.out.println(
                "Sync time (ms): " + stats.syncTime());

        System.out.println(
                "Buffers written: " + stats.buffersWritten());

        System.out.println(
                "SLRU buffers written: " + stats.slruWritten());
    }


    private void printBGW_BufferConfig() {

        System.out.println(
                "Shared buffer cache size: "
                        + jdbcTemplate.queryForObject(BUFFER_SIZE, String.class));

        System.out.println(
                "Maximum buffers the background writer can write per round: "
                        + jdbcTemplate.queryForObject(MAX_BUFFER_PER_BACKGROUND_W_ROUND, Integer.class));

        System.out.println(
                "Multiplier used to estimate future buffer demand: "
                        + jdbcTemplate.queryForObject(BACKGOURND_W_FUTURE_DEMAND_MULTIPLIER, Integer.class));

    }

    private record CheckpointerStats(
            long numTimed,
            long numRequested,
            long numDone,
            double writeTime,
            double syncTime,
            long buffersWritten,
            long slruWritten
    ) {}

    private record Buffer_bgw_Config(
            String shared_buffer_size,
            long max_bgw_buffer_write_per_round,
            long multiplier
    ){}




}
