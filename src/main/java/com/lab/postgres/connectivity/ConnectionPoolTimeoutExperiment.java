
package com.lab.postgres.connectivity;

import com.lab.postgres.strategy.RunLabExperiment;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * M0 - Experiment 3: HikariCP Connection Timeout
 *
 * OBJECTIVE:
 * Observe what happens when a Java thread requests a connection
 * but all connections in the HikariCP pool are occupied.
 *
 * CONFIGURATION:
 * Java threads:                3
 * Maximum database connections: 2
 * Connection holding time:     10 seconds
 * HikariCP connection timeout: 5 seconds
 *
 * EXPECTED BEHAVIOR:
 * 1. Two threads acquire the two available connections.
 * 2. Both threads hold their connections for 10 seconds.
 * 3. The third thread waits for a connection.
 * 4. After 5 seconds, HikariCP gives up waiting.
 * 5. The third thread receives SQLTransientConnectionException.
 *
 * IMPORTANT:
 * This is a HikariCP connection acquisition timeout.
 * It is NOT a PostgreSQL SQL query timeout.
 *
 * The third thread has not acquired a connection,
 * so PostgreSQL has not received a query from it.
 */
@Component
@Qualifier("M0_Observe_PostgreSQL_pool_timeout")
public class ConnectionPoolTimeoutExperiment implements RunLabExperiment {

    private final DataSource dataSource;

    public ConnectionPoolTimeoutExperiment(DataSource dataSource) {
        this.dataSource = dataSource;
    }


    @Override
    public void run() throws Exception {

        System.out.println("\n--------------------------------------");
        System.out.println("EXPERIMENT 3: CONNECTION POOL TIMEOUT");
        System.out.println("--------------------------------------");

        // Create three Java worker threads.
        ExecutorService executor = Executors.newFixedThreadPool(3);

        // Make all workers ready before they request connections.
        CountDownLatch ready = new CountDownLatch(3);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<?>> tasks = new ArrayList<>();

        try {

            for (int i = 1; i <= 3; i++) {

                final int threadNumber = i;

                Future<?> task = executor.submit(() -> {

                    ready.countDown();

                    // Wait until the main thread releases all workers.
                    start.await();

                    System.out.println(
                            "Thread " + threadNumber
                                    + " is requesting a connection..."
                    );

                    try (Connection connection = dataSource.getConnection()) {

                        // This line is reached only after acquiring a connection.
                        System.out.println(
                                "Thread " + threadNumber
                                        + " acquired a connection."
                        );

                        // Keep the connection occupied for 10 seconds.
                        Thread.sleep(10_000);

                        System.out.println(
                                "Thread " + threadNumber
                                        + " is releasing its connection."
                        );

                    } catch (SQLTransientConnectionException e) {

                        // HikariCP could not provide a connection in time.
                        System.out.println(
                                "Thread " + threadNumber
                                        + " FAILED to acquire a connection."
                        );

                        System.out.println(
                                "Reason: " + e.getMessage()
                        );
                    }

                    return null;
                });

                tasks.add(task);
            }

            // Wait until all three workers are ready.
            ready.await();

            // Release all three workers together.
            start.countDown();

            // Wait for all tasks, including the timed-out task, to finish.
            for (Future<?> task : tasks) {
                task.get();
            }

        } finally {

            // Shut down the executor after the tasks finish.
            executor.shutdown();
        }

        System.out.println("--------------------------------------");
        System.out.println("EXPERIMENT 3 COMPLETED");
        System.out.println("--------------------------------------\n");
    }
}
