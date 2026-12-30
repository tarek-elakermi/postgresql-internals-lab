package com.lab.postgres.architecture;

import com.lab.postgres.strategy.RunLabExperiment;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Qualifier("M1_Observe_PostgreSQL_java_buffer_pressure")
public class JavaBufferPressureExperiment implements RunLabExperiment {

    private final JdbcTemplate jdbcTemplate;

    public JavaBufferPressureExperiment(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }
    private static final int ROW_COUNT = 300_000;
    private static final String CREATE_TABLE_SQL = """
            CREATE TABLE IF NOT EXISTS java_buffer_pressure_test (
                id BIGSERIAL PRIMARY KEY,
                payload TEXT,
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            """;
    private static final String CLEAN_TABLE_SQL = """
            TRUNCATE TABLE java_buffer_pressure_test RESTART IDENTITY;
            """;
    private static final String INSERT_WORKLOAD_SQL = """
            INSERT INTO java_buffer_pressure_test (payload)
            SELECT repeat(md5(g::text), 32)
            FROM generate_series(1, ?) AS g;
            """;
    private static final String ROW_COUNT_SQL = """
            SELECT COUNT(*)
            FROM java_buffer_pressure_test;
            """;
    private static final String IO_STATISTICS_SQL = """
            SELECT
                backend_type,
                object,
                context,
                reads,
                writes,
                writebacks,
                extends,
                fsyncs
            FROM pg_stat_io
            WHERE backend_type IN (
                'client backend',
                'background writer',
                'checkpointer'
            )
            ORDER BY backend_type, object, context;
            """;
    private static final String BGWRITER_STATISTICS_SQL = """
            SELECT
                buffers_clean,
                maxwritten_clean,
                buffers_alloc
            FROM pg_stat_bgwriter;
            """;
    private static final String CHECKPOINTER_STATISTICS_SQL = """
            SELECT
                num_timed,
                num_requested,
                num_done,
                write_time,
                sync_time,
                buffers_written,
                slru_written
            FROM pg_stat_checkpointer;
            """;



    @Override
    public void run() throws Exception {
        System.out.println("\n======================================");
        System.out.println(" JAVA BUFFER PRESSURE EXPERIMENT");
        System.out.println("======================================");

        // STEP 1: Prepare the dedicated table.
        prepareTable();

        // STEP 2: Capture initial statistics.
        StatisticsSnapshot before = captureSnapshot();

        // STEP 3: Execute the workload.
        long startTime = System.currentTimeMillis();

        int insertedRows = jdbcTemplate.update(
                INSERT_WORKLOAD_SQL,
                ROW_COUNT
        );

        long executionTime =
                System.currentTimeMillis() - startTime;

        // STEP 4: Capture final statistics.
        StatisticsSnapshot after = captureSnapshot();

        // STEP 5: Display results.
        displayWorkloadResults(insertedRows, executionTime);

        displayIoDifferences(before.ioStatistics(),
                after.ioStatistics());

        displayBackgroundWriterDifferences(
                before.bgWriter(),
                after.bgWriter()
        );

        displayCheckpointerDifferences(
                before.checkpointer(),
                after.checkpointer()
        );

        // STEP 6: Verify the table.
        verifyWorkload();

        System.out.println("\nExperiment completed.");

    }

    private void prepareTable() {

        jdbcTemplate.execute(CREATE_TABLE_SQL);

        jdbcTemplate.execute(CLEAN_TABLE_SQL);

        System.out.println("\nTable prepared successfully.");
    }

    private StatisticsSnapshot captureSnapshot() {

        List<IOStatistics> ioStatistics =
                jdbcTemplate.query(
                        IO_STATISTICS_SQL,
                        (rs, rowNum) -> new IOStatistics(
                                rs.getString("backend_type"),
                                rs.getString("object"),
                                rs.getString("context"),
                                rs.getObject("reads", Long.class),
                                rs.getObject("writes", Long.class),
                                rs.getObject("writebacks", Long.class),
                                rs.getObject("extends", Long.class),
                                rs.getObject("fsyncs", Long.class)
                        )
                );

        BgWriterStatistics bgWriter =
                jdbcTemplate.queryForObject(
                        BGWRITER_STATISTICS_SQL,
                        (rs, rowNum) -> new BgWriterStatistics(
                                rs.getLong("buffers_clean"),
                                rs.getLong("maxwritten_clean"),
                                rs.getLong("buffers_alloc")
                        )
                );

        CheckpointerStatistics checkpointer =
                jdbcTemplate.queryForObject(
                        CHECKPOINTER_STATISTICS_SQL,
                        (rs, rowNum) -> new CheckpointerStatistics(
                                rs.getLong("num_timed"),
                                rs.getLong("num_requested"),
                                rs.getLong("num_done"),
                                rs.getDouble("write_time"),
                                rs.getDouble("sync_time"),
                                rs.getLong("buffers_written"),
                                rs.getLong("slru_written")
                        )
                );

        return new StatisticsSnapshot(
                ioStatistics,
                bgWriter,
                checkpointer
        );
    }

    private void displayWorkloadResults(
            int insertedRows,
            long executionTime
    ) {

        Long totalRows = jdbcTemplate.queryForObject(
                ROW_COUNT_SQL,
                Long.class
        );

        System.out.println("\n========== WORKLOAD RESULTS ==========");

        System.out.println("Rows inserted       : " + insertedRows);
        System.out.println("Rows in table       : " + totalRows);
        System.out.println("Execution time      : " + executionTime + " ms");
    }

    private void displayIoDifferences(
            List<IOStatistics> before,
            List<IOStatistics> after
    ) {

        System.out.println("\n========== PG_STAT_IO DIFFERENCES ==========");

        for (int i = 0; i < before.size(); i++) {

            IOStatistics initial = before.get(i);
            IOStatistics current = after.get(i);

            System.out.println("\n--------------------------------------");
            System.out.println("Backend : " + current.backendType());
            System.out.println("Object  : " + current.object());
            System.out.println("Context : " + current.context());

            System.out.println("Reads       : " +
                    difference(initial.reads(), current.reads()));

            System.out.println("Writes      : " +
                    difference(initial.writes(), current.writes()));

            System.out.println("Writebacks  : " +
                    difference(initial.writebacks(), current.writebacks()));

            System.out.println("Extensions  : " +
                    difference(initial.extendsCount(), current.extendsCount()));

            System.out.println("Fsyncs      : " +
                    difference(initial.fsyncs(), current.fsyncs()));
        }
    }

    private void displayBackgroundWriterDifferences(
            BgWriterStatistics before,
            BgWriterStatistics after
    ) {

        System.out.println("\n========== BACKGROUND WRITER DIFFERENCES ==========");

        System.out.println("Buffers cleaned : " +
                (after.buffersClean() - before.buffersClean()));

        System.out.println("Max limit events : " +
                (after.maxwrittenClean() - before.maxwrittenClean()));

        System.out.println("Buffers allocated : " +
                (after.buffersAlloc() - before.buffersAlloc()));
    }

    private void displayCheckpointerDifferences(
            CheckpointerStatistics before,
            CheckpointerStatistics after
    ) {

        System.out.println("\n========== CHECKPOINTER DIFFERENCES ==========");

        System.out.println("Timed checkpoints : " +
                (after.numTimed() - before.numTimed()));

        System.out.println("Requested checkpoints : " +
                (after.numRequested() - before.numRequested()));

        System.out.println("Completed checkpoints : " +
                (after.numDone() - before.numDone()));

        System.out.println("Buffers written : " +
                (after.buffersWritten() - before.buffersWritten()));

        System.out.println("Write time (ms) : " +
                (after.writeTime() - before.writeTime()));

        System.out.println("Sync time (ms) : " +
                (after.syncTime() - before.syncTime()));

        System.out.println("SLRU buffers written : " +
                (after.slruWritten() - before.slruWritten()));
    }

    private void verifyWorkload() {

        Long count = jdbcTemplate.queryForObject(
                ROW_COUNT_SQL,
                Long.class
        );

        System.out.println("\n========== VERIFICATION ==========");

        System.out.println("Expected rows : " + ROW_COUNT);
        System.out.println("Actual rows   : " + count);
        System.out.println("Successful    : " + (count == ROW_COUNT));
    }

    private Long difference(Long before, Long after) {

        if (before == null || after == null) {
            return null;
        }
        return after - before;
    }

    private record IOStatistics(
            String backendType,
            String object,
            String context,
            Long reads,
            Long writes,
            Long writebacks,
            Long extendsCount,
            Long fsyncs
    ) {
    }

    private record BgWriterStatistics(
            long buffersClean,
            long maxwrittenClean,
            long buffersAlloc
    ) {
    }

    private record CheckpointerStatistics(
            long numTimed,
            long numRequested,
            long numDone,
            double writeTime,
            double syncTime,
            long buffersWritten,
            long slruWritten
    ) {
    }

    private record StatisticsSnapshot(
            List<IOStatistics> ioStatistics,
            BgWriterStatistics bgWriter,
            CheckpointerStatistics checkpointer
    ) {
    }







}
