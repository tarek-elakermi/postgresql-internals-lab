package com.lab.postgres.connectivity;


import com.lab.postgres.strategy.RunLabExperiment;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * M0 - Experiment 2: Connection Pool Contention
 *
 * OBJECTIVE:
 * Understand how HikariCP handles multiple Java threads
 * competing for a limited number of database connections.
 *
 * EXPERIMENT CONFIGURATION:
 *
 * Java worker threads:       3
 * HikariCP maximum pool size: 2
 * Connection holding time:   20 seconds
 *
 * EXPECTED BEHAVIOR:
 *
 * 1. Three Java threads request a database connection.
 * 2. Two threads acquire connections immediately.
 * 3. The third thread waits because both connections are occupied.
 * 4. After one thread releases its connection, the third can acquire it.
 *
 * IMPORTANT CONCEPT:
 *
 * A Java thread waiting for a HikariCP connection does not yet have
 * a PostgreSQL backend session.
 *
 * Therefore, PostgreSQL cannot see that waiting thread as a separate
 * database connection in pg_stat_activity.
 */
@Component
@Qualifier("M0_Observe_PostgreSQL_pool_contention")
public class ConnectionPoolContentionExperiment implements RunLabExperiment {


    private final DataSource dataSource;

    public ConnectionPoolContentionExperiment(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run() throws Exception {

        System.out.println("\n--------------------------------------");
        System.out.println("EXPERIMENT 2: CONNECTION POOL CONTENTION");
        System.out.println("--------------------------------------");

        // create three threads workers
        ExecutorService executor = Executors.newFixedThreadPool(3);

        CountDownLatch ready = new CountDownLatch(3);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<?>> tasks = new ArrayList<>();

        try {

            for (int i = 1; i <= 3; i++) {
                final int threadNumber = i;

                Future<?> task = executor.submit(() -> {

                    // signal that this worker is ready
                    ready.countDown();

                    // wait until all workers are ready
                    start.await();

                    long requestTime = System.currentTimeMillis();

                    System.out.println(
                            "Thread " + threadNumber
                                    + " is requesting a connection..."
                    );

                    /*
                     * Request a connection from HikariCP.
                     *
                     * If the pool has no available connection,
                     * this call waits until one becomes available
                     * or the connection timeout is reached.
                     */
                    try (Connection connection = dataSource.getConnection()) {

                        long acquiredTime = System.currentTimeMillis();

                        // retrieve the Postgres backend Pid
                        int backendPid = getBackendPid(connection);

                        System.out.println(
                                "Thread " + threadNumber
                                        + " acquired connection."
                                        + " PID: " + backendPid
                                        + " | Waited: "
                                        + (acquiredTime - requestTime)
                                        + " ms"
                        );

                        /*
                         * Hold the connection for 20 seconds.
                         *
                         * During this time, HikariCP cannot lend
                         * this connection to another thread.
                         */
                        Thread.sleep(20_000);

                        System.out.println(
                                "Thread " + threadNumber
                                        + " is releasing its connection."
                        );

                    } // Closing returns the connection to HikariCP.
                    return null;
                });

                tasks.add(task);
            }

            // wait until all three java threads are ready
            ready.await();

            // start all three workers together
            start.countDown();

            // wait until every worker has completed
            for (Future<?> task: tasks){
                task.get();
            }

        } finally {

            // Shut down the Java thread pool.
            executor.shutdown();
        }

        System.out.println("--------------------------------------");
        System.out.println("EXPERIMENT 2 COMPLETED");
        System.out.println("--------------------------------------\n");
    }

    private int getBackendPid (Connection connection) throws Exception {
        try (
                Statement statement = connection.createStatement();
                var result = statement.executeQuery("select pg_backend_pid()");
        ) {
            result.next();
            return result.getInt(1);
        }

    }



}
