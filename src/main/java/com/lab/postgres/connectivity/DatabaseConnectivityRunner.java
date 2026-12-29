
package com.lab.postgres.connectivity;

import com.lab.postgres.architecture.PostgreSQLProcessInspectionExperiment;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * M0 - PostgreSQL Connectivity Lab
 *
 * Responsible for launching the experiments.
 *
 * IMPORTANT:
 * Only this class implements CommandLineRunner.
 * Individual experiments do not start automatically.
 */
@Component
public class DatabaseConnectivityRunner implements CommandLineRunner {

    private final ConnectionReuseExperiment connectionReuseExperiment;
    private final ConnectionPoolContentionExperiment connectionPoolContentionExperiment;
    private final ConnectionPoolTimeoutExperiment connectionPoolTimeoutExperiment;

    private final PostgreSQLProcessInspectionExperiment
            postgreSQLProcessInspectionExperiment;

    public DatabaseConnectivityRunner(
            ConnectionReuseExperiment connectionReuseExperiment, ConnectionPoolContentionExperiment connectionPoolContentionExperiment, ConnectionPoolTimeoutExperiment connectionPoolTimeoutExperiment, PostgreSQLProcessInspectionExperiment postgreSQLProcessInspectionExperiment) {
        this.connectionReuseExperiment = connectionReuseExperiment;
        this.connectionPoolContentionExperiment = connectionPoolContentionExperiment;
        this.connectionPoolTimeoutExperiment = connectionPoolTimeoutExperiment;
        this.postgreSQLProcessInspectionExperiment = postgreSQLProcessInspectionExperiment;
    }

    @Override
    public void run(String... args) throws Exception {

        System.out.println("\n======================================");
        System.out.println("M0 - POSTGRESQL CONNECTIVITY LAB");
        System.out.println("======================================");

        // Experiment 1: Observe PostgreSQL connection reuse.
        // connectionReuseExperiment.run();

        // Experiment 2 will be activated later.
        // connectionPoolContentionExperiment.run();

        // Experiment 3: Observe connection acquisition timeout. (enable time-out )
        // connectionPoolTimeoutExperiment.run();

        // Architecture Experiment
        postgreSQLProcessInspectionExperiment.run();
    }
}
