
package com.lab.postgres.startPoint;

import com.lab.postgres.architecture.BufferWriteInspectionExperiment;
import com.lab.postgres.architecture.CheckpointInspectionExperiment;
import com.lab.postgres.architecture.PostgreSQLProcessInspectionExperiment;
import com.lab.postgres.connectivity.ConnectionPoolContentionExperiment;
import com.lab.postgres.connectivity.ConnectionPoolTimeoutExperiment;
import com.lab.postgres.connectivity.ConnectionReuseExperiment;
import com.lab.postgres.strategy.RunLabExperiment;
import org.springframework.beans.factory.annotation.Qualifier;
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

    private final RunLabExperiment runLabExperiment;

    public DatabaseConnectivityRunner(
            //@Qualifier("M0_Observe_PostgreSQL_connection_reuse")
            //@Qualifier("M0_Observe_PostgreSQL_pool_contention")
            //@Qualifier("M0_Observe_PostgreSQL_pool_timeout")
            //@Qualifier("M1_Observe_PostgreSQL_process_inspection")
            //@Qualifier("M1_Observe_PostgreSQL_checkpoint_inspection")
            //@Qualifier("M1_Observe_PostgreSQL_buffer_write_inspection")
            //@Qualifier("M1_Observe_PostgreSQL_sql_io_inspection")
            @Qualifier("M1_Observe_PostgreSQL_java_buffer_pressure")
            RunLabExperiment runLabExperiment) {

        this.runLabExperiment = runLabExperiment;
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
        // checkpointInspectionExperiment.run();
        // M1.2 - Buffer writing inspection
        //bufferWriteInspectionExperiment.run();

        /** From now on, I am delegating the calls to a strategy pattern for more simplicity **/

        runLabExperiment.run();
    }
}
