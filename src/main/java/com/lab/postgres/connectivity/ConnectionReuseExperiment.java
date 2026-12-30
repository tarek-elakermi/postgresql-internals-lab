
package com.lab.postgres.connectivity;

import com.lab.postgres.strategy.RunLabExperiment;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * M0 - Experiment 1: Connection Reuse
 *
 * OBJECTIVE:
 * Understand how a Java application communicates with PostgreSQL
 * through JDBC, Spring JdbcTemplate and HikariCP.
 *
 * WHAT WE TEST:
 *
 * 1. Verify that Java can connect to PostgreSQL.
 * 2. Retrieve the PostgreSQL database name.
 * 3. Retrieve the PostgreSQL server version.
 * 4. Execute pg_backend_pid() twice.
 *
 * IMPORTANT CONCEPT:
 *
 * pg_backend_pid() returns the process ID of the PostgreSQL backend
 * serving the current database session.
 *
 * If two successive requests return the same PID, this is evidence
 * that HikariCP reused the same physical database connection.
 *
 * The PID may differ if another connection is selected from the pool.
 */
@Component
@Qualifier("M0_Observe_PostgreSQL_connection_reuse")
public class ConnectionReuseExperiment implements RunLabExperiment {

    private final JdbcTemplate jdbcTemplate;

    public ConnectionReuseExperiment(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run() throws Exception {

        System.out.println("\n======================================");
        System.out.println("M0 - POSTGRESQL CONNECTIVITY LAB");
        System.out.println("======================================");


        System.out.println("\n--------------------------------------");
        System.out.println("EXPERIMENT 1: CONNECTION REUSE");
        System.out.println("--------------------------------------");

        // Step 1: Verify the current database.
        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        System.out.println("Connected database: " + database);

        // Step 2: Retrieve the PostgreSQL server version.
        String version = jdbcTemplate.queryForObject(
                "SELECT version()",
                String.class
        );

        System.out.println("PostgreSQL version: " + version);

        // Step 3: Retrieve the backend PID for the first request.
        Integer firstPid = jdbcTemplate.queryForObject(
                "SELECT pg_backend_pid()",
                Integer.class
        );

        System.out.println("First request backend PID: " + firstPid);

        // Step 4: Execute another request and retrieve its backend PID.
        Integer secondPid = jdbcTemplate.queryForObject(
                "SELECT pg_backend_pid()",
                Integer.class
        );

        System.out.println("Second request backend PID: " + secondPid);

        // Step 5: Compare the two backend process IDs.
        if (firstPid.equals(secondPid)) {
            System.out.println(
                    "RESULT: Both requests used the same PostgreSQL backend."
            );
        } else {
            System.out.println(
                    "RESULT: The requests used different PostgreSQL backends."
            );
        }

        System.out.println("--------------------------------------");
        System.out.println("EXPERIMENT 1 COMPLETED");
        System.out.println("--------------------------------------\n");
    }
}
