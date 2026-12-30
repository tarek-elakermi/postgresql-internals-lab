package com.lab.postgres.architecture;


import com.lab.postgres.strategy.RunLabExperiment;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.info.ProcessInfo;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * M1 - Experiment 1: PostgreSQL Process Inspection
 *
 * OBJECTIVE:
 * Inspect PostgreSQL server processes from a Java application.
 *
 * WHAT WE INVESTIGATE:
 * 1. PostgreSQL backend processes.
 * 2. Background processes.
 * 3. Backend process IDs (PIDs).
 * 4. Database sessions and their states.
 * 5. Current wait events.
 *
 * IMPORTANT CONCEPT:
 * pg_stat_activity is a PostgreSQL system view that exposes
 * information about server processes and database sessions.
 */
@Component
@Qualifier("M1_Observe_PostgreSQL_process_inspection")
public class PostgreSQLProcessInspectionExperiment implements RunLabExperiment {

    private final JdbcTemplate jdbcTemplate;


    public PostgreSQLProcessInspectionExperiment(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run() throws Exception {
        System.out.println("\n======================================");
        System.out.println("M1 - EXPERIMENT 1: PROCESS INSPECTION");
        System.out.println("======================================");

        String sql = """
        SELECT
            pid,
            pid = pg_backend_pid() AS is_current_java_connection,
            backend_type,
            datname,
            usename,
            application_name,
            state,
            wait_event_type,
            wait_event
        FROM pg_stat_activity
        ORDER BY backend_type, pid
        """;

        List<ProcessInfo> processes = jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new ProcessInfo(
                        rs.getInt("pid"),
                        rs.getBoolean("is_current_java_connection"),
                        rs.getString("backend_type"),
                        rs.getString("datname"),
                        rs.getString("usename"),
                        rs.getString("application_name"),
                        rs.getString("state"),
                        rs.getString("wait_event_type"),
                        rs.getString("wait_event")
                )
        );

        System.out.println("\nTOTAL PROCESSES: " + processes.size());

        System.out.println("\nPROCESS DETAILS:");

        for (ProcessInfo process: processes) {
            System.out.println("--------------------------------------");
            System.out.println(
                    "PID:              " + process.pid()
                            + (process.currentJavaConnection()
                            ? "  <--- JAVA APPLICATION CONNECTION"
                            : "")
            );
            System.out.println("Backend type:     " + process.backendType());
            System.out.println("Database:         " + process.database());
            System.out.println("User:             " + process.username());
            System.out.println("Application:      " + process.applicationName());
            System.out.println("State:            " + process.state());
            System.out.println("Wait event type:  " + process.waitEventType());
            System.out.println("Wait event:       " + process.waitEvent());
        }

        System.out.println("\nPROCESS TYPE SUMMARY:");

        processes.stream()
                .collect(
                        Collectors.groupingBy(
                                ProcessInfo::backendType,
                                Collectors.counting()
                        ))
                .forEach((type, count) ->
                        System.out.println(type + ":" + count)
                );

        Integer currentBackendPid = jdbcTemplate.queryForObject(
                "SELECT pg_backend_pid()",
                Integer.class
        );

        System.out.println("\nJAVA APPLICATION BACKEND PID: "
                + currentBackendPid);

//        System.out.println("\nJAVA BACKEND WILL NOW SLEEP FOR 30 SECONDS...");
//
//        jdbcTemplate.execute("SELECT pg_sleep(30)");
//
//        System.out.println("JAVA BACKEND SLEEP COMPLETED.");
//
//        System.out.println("Keeping application alive for 30 seconds...");
//        Thread.sleep(30_000);
//
//        System.out.println("Observation period completed.");

        System.out.println("\n======================================");
        System.out.println("M1 EXPERIMENT 1 COMPLETED");
        System.out.println("======================================\n");

    }


    /**
     * Represents one PostgreSQL process/session observation.
     */
    private record ProcessInfo(
            int pid,
            boolean currentJavaConnection,
            String backendType,
            String database,
            String username,
            String applicationName,
            String state,
            String waitEventType,
            String waitEvent
    ) {
    }





}
