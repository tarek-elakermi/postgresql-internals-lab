package com.lab.postgres.architecture;

import com.lab.postgres.strategy.RunLabExperiment;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Qualifier("M1_Observe_PostgreSQL_sql_io_inspection")
public class PostgreSQLIOInspectionExperiment implements RunLabExperiment {

    private final JdbcTemplate jdbcTemplate;

    public PostgreSQLIOInspectionExperiment(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }
    private static final String IO_STATISTICS_QUERY = """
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


    @Override
    public void run() throws Exception {

        System.out.println("\n======================================");
        System.out.println(" POSTGRESQL I/O STATISTICS INSPECTION ");
        System.out.println("======================================");

        List<IOStatistics> statistics =
                jdbcTemplate.query(
                        IO_STATISTICS_QUERY,
                        (rs, rowNum) -> new IOStatistics(
                                rs.getString("backend_type"),
                                rs.getString("object"),
                                rs.getString("context"),
                                (Long) rs.getObject("reads"),
                                (Long) rs.getObject("writes"),
                                (Long) rs.getObject("writebacks"),
                                (Long) rs.getObject("extends"),
                                (Long) rs.getObject("fsyncs")
                        )
                );

        for (IOStatistics stat: statistics) {
            System.out.println("\n--------------------------------------");

            System.out.println("Backend type : " + stat.backendType());
            System.out.println("Object       : " + stat.object());
            System.out.println("Context      : " + stat.context());

            System.out.println("Reads        : " + stat.reads());
            System.out.println("Writes       : " + stat.writes());
            System.out.println("Writebacks   : " + stat.writebacks());
            System.out.println("Extensions   : " + stat.extendsCount());
            System.out.println("Fsyncs       : " + stat.fsyncs());
        }

        System.out.println("\nTotal combinations: " + statistics.size());

        System.out.println("\nI/O inspection completed.");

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
}
