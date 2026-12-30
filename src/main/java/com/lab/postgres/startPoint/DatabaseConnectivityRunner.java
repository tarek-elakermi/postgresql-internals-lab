
package com.lab.postgres.startPoint;

import com.lab.postgres.architecture.CheckpointInspectionExperiment;
import com.lab.postgres.architecture.PostgreSQLProcessInspectionExperiment;
import com.lab.postgres.connectivity.ConnectionPoolContentionExperiment;
import com.lab.postgres.connectivity.ConnectionPoolTimeoutExperiment;
import com.lab.postgres.connectivity.ConnectionReuseExperiment;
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
    private final CheckpointInspectionExperiment checkpointInspectionExperiment;

    private final PostgreSQLProcessInspectionExperiment
            postgreSQLProcessInspectionExperiment;

    public DatabaseConnectivityRunner(
            ConnectionReuseExperiment connectionReuseExperiment, ConnectionPoolContentionExperiment connectionPoolContentionExperiment, ConnectionPoolTimeoutExperiment connectionPoolTimeoutExperiment, CheckpointInspectionExperiment checkpointInspectionExperiment, PostgreSQLProcessInspectionExperiment postgreSQLProcessInspectionExperiment) {
        this.connectionReuseExperiment = connectionReuseExperiment;
        this.connectionPoolContentionExperiment = connectionPoolContentionExperiment;
        this.connectionPoolTimeoutExperiment = connectionPoolTimeoutExperiment;
        this.checkpointInspectionExperiment = checkpointInspectionExperiment;
        this.postgreSQLProcessInspectionExperiment = postgreSQLProcessInspectionExperiment;
    }

    @Override
    public void run(String... args) throws Exception {


        // Experiment 1: Observe PostgreSQL connection reuse.
        // connectionReuseExperiment.run();

        // Experiment 2 will be activated later.
        // connectionPoolContentionExperiment.run();

        // Experiment 3: Observe connection acquisition timeout. (enable time-out )
        // connectionPoolTimeoutExperiment.run();

        // Architecture Experiment

        // m1.0
        // postgreSQLProcessInspectionExperiment.run();
        // m1.1
        checkpointInspectionExperiment.run();
    }
}
