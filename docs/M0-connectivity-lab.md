# M0 — Java and PostgreSQL Connectivity Lab

## 1. Milestone objective

The objective of M0 is to understand how a Java application communicates with PostgreSQL and how database connections are managed.

This milestone explores:

- JDBC and Spring's `JdbcTemplate`.
- HikariCP connection pooling.
- PostgreSQL backend processes and session IDs.
- Connection reuse.
- Connection pool contention.
- Connection acquisition timeouts.
- The relationship between Java threads, HikariCP connections, and PostgreSQL sessions.

The goal is not simply to establish a database connection. It is to understand what happens behind the scenes.

---

## 2. Environment
 Java | 21.0.7 
 Spring Boot | 4.2.1 
 PostgreSQL | 18.1 
 PostgreSQL JDBC Driver | 42.7.15 
 HikariCP | 7.1.0 
 Maven Wrapper | 3.10.2 
 Database | `postgres_internals_lab` |
 Maximum pool size | 2 
 Minimum idle connections | 2 
 Connection timeout | 5000 ms 

### Database configuration

The application connects to PostgreSQL using:
---
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/postgres_internals_lab
    username: postgres
    password: ${DB_PASSWORD}
    hikari:
      maximum-pool-size: 2
      minimum-idle: 2
      connection-timeout: 5000
```
---
## 3. Architecture

The application uses the following connection path:

```text
Java Application --> Spring JdbcTemplate --> JDBC Driver --> HikariCP Connection Pool --> PostgreSQL Backend Process --> PostgreSQL Database
```

### Important concepts

**JDBC**

JDBC is the standard Java API for communicating with relational databases.

**PostgreSQL JDBC Driver**

The driver implements JDBC communication with PostgreSQL.

**HikariCP**

HikariCP manages a pool of reusable database connections.

Instead of creating a new physical database connection for every SQL query, 
the application borrows an existing connection from the pool and returns it when finished.

**PostgreSQL backend process**

PostgreSQL creates a backend process to handle a client connection.

The function:

```sql
SELECT pg_backend_pid();
```
returns the process ID of the backend serving the current session.
This PID is useful for identifying and observing database sessions.
---

## 4. Experiment 1 — Connection Reuse

### Objective
Verify that the Java application can connect to PostgreSQL and observe whether successive SQL requests use 
the same PostgreSQL backend.
### Implementation
Class:
`ConnectionReuseExperiment.java`
The experiment executes:

```sql
SELECT current_database();
SELECT version();
SELECT pg_backend_pid();
SELECT pg_backend_pid();
```
The last two queries are executed separately through `JdbcTemplate`.
### What i am testing

If both calls to `pg_backend_pid()` return the same PID, this is evidence that HikariCP reused the same 
physical PostgreSQL connection.
The PID may differ if another connection is selected from the pool.

### Key observation
The important distinction is:

- A Java SQL request is not necessarily a new physical database connection.
- HikariCP can reuse an existing connection.
- Multiple SQL requests can therefore be handled by the same PostgreSQL backend.

### Conclusion
A database connection is a reusable resource.
Connection pooling avoids repeatedly creating and destroying physical database connections.
---
## 5. Experiment 2 — Connection Pool Contention
### Objective
Understand what happens when more Java threads request database connections than the pool can provide.
### Configuration
```yaml
maximum-pool-size: 2
```
The experiment creates three Java worker threads.
Each worker:
1. Requests a database connection.
2. Retrieves its PostgreSQL backend PID.
3. Holds the connection for 20 seconds.
4. Releases the connection.
The experiment uses:
- `ExecutorService` to manage worker threads.
- `CountDownLatch` to coordinate their start.
- `Future` to wait for task completion.
- `DataSource` to obtain connections.
### Actual execution output
```text
Thread 1 is requesting a connection...
Thread 3 is requesting a connection...
Thread 2 is requesting a connection...

Thread 1 acquired connection. PID: 11580 | Waited: 411 ms
Thread 3 acquired connection. PID: 7720 | Waited: 569 ms

Thread 1 is releasing its connection.

Thread 2 acquired connection. PID: 11580 | Waited: 20419 ms

Thread 3 is releasing its connection.
Thread 2 is releasing its connection.

EXPERIMENT 2 COMPLETED
```
### Analysis
The pool has a maximum of two physical connections.
Initially:
Java thread | Result 
Thread 1 | Acquired connection, PID 11580 
Thread 3 | Acquired connection, PID 7720 
Thread 2 | Had to wait 

Thread 2 waited approximately 20.4 seconds.

Why?
Because both available connections were already borrowed by other threads.
When Thread 1 released its connection, HikariCP made it available again.
Thread 2 then acquired that connection and received PID `11580`.
This demonstrates that the same physical PostgreSQL connection can be reused by different Java threads at different times.

### Conclusion
Three Java threads do not necessarily mean three PostgreSQL sessions.
With a pool size of two, the application can have three threads competing for only two physical connections.
A thread that cannot immediately obtain a connection must wait until one becomes available, 
or until its acquisition timeout expires.
---
## 6. Experiment 3 — Connection Pool Timeout
### Objective
Understand what happens when a Java thread requests a connection but all pool connections 
remain occupied longer than the configured acquisition timeout.
### Configuration
```yaml
maximum-pool-size: 2
minimum-idle: 2
connection-timeout: 5000
```
The experiment creates three worker threads.
Each successful worker:
1. Requests a connection.
2. Holds it for 10 seconds.
3. Releases it.
The third worker must wait because the pool has only two connections.
The acquisition timeout is five seconds.
### Actual execution output

```text
Thread 2 is requesting a connection...
Thread 1 is requesting a connection...
Thread 3 is requesting a connection...

Thread 2 acquired a connection.
Thread 1 acquired a connection.

Thread 3 FAILED to acquire a connection.

Reason: HikariPool-1 - Connection is not available,
request timed out after 5001ms
(total=2, active=2, idle=0, waiting=0)

Thread 2 is releasing its connection.
Thread 1 is releasing its connection.

EXPERIMENT 3 COMPLETED
```
### Analysis
The most important information is:
```text
total=2, active=2, idle=0
```

HikariCP property | Meaning | Observed value
total | Total physical connections in the pool | 2
active | Connections currently borrowed by the application | 2
idle | Connections available for borrowing | 0
waiting | Threads waiting at the instant reported | 0

Both connections were occupied.

Thread 3 waited approximately five seconds and then failed.
### Important distinction

HikariCP's `connection-timeout` is not a SQL query timeout.
It controls how long a Java thread waits to obtain a connection from the pool.
The SQL query itself has a separate execution lifecycle and timeout configuration.
### Conclusion
A connection pool has a finite capacity.
When every connection is occupied, additional requests must wait.
If a connection is not returned before the acquisition timeout, HikariCP throws a connection acquisition exception.
---
## 7. Observing PostgreSQL with pg_stat_activity
During Experiment 3, I also queried PostgreSQL directly.
### SQL query
```sql
SELECT
    pid,
    application_name,
    state,
    wait_event_type,
    wait_event
FROM pg_stat_activity
WHERE datname = 'postgres_internals_lab'
  AND application_name = 'PostgreSQL JDBC Driver';
```
### Actual result

```text
 pid   | application_name       | state | wait_event_type | wait_event
-------+------------------------+-------+-----------------+------------
 23856 | PostgreSQL JDBC Driver | idle  | Client          | ClientRead
 24488 | PostgreSQL JDBC Driver | idle  | Client          | ClientRead
(2 rows)
```
### Analysis
PostgreSQL reported two JDBC sessions.
Their states were:
```text
idle
```
Their wait events were:
```text
ClientRead
```
This means PostgreSQL had finished processing the previous SQL command and was waiting for the client to send another command.
**Important:** `idle` does not mean disconnected.
The PostgreSQL sessions still existed.
### HikariCP active versus PostgreSQL idle
This is one of the most important observations in M0.
HikariCP can report a connection as `active` while PostgreSQL reports its backend session as `idle`.

Why?
Because these two systems measure different things.
- HikariCP's `active` means the Java application has borrowed the connection.
- PostgreSQL's `idle` means the backend is not currently executing a SQL command.
A Java worker can borrow a connection and then spend 10 seconds sleeping.
During that sleep:
- HikariCP considers the connection borrowed.
- PostgreSQL considers the session idle.
### What happened to Thread 3?
Thread 3 never acquired a connection.
Therefore, PostgreSQL never created a new session for that worker.
This explains why PostgreSQL showed only two JDBC sessions.
---
## 8. Overall findings

Concept | What we demonstrated |
JDBC connectivity | Java can execute SQL against PostgreSQL. 
Backend PID | `pg_backend_pid()` identifies the PostgreSQL backend serving a session. 
Connection pooling | HikariCP reuses physical database connections. 
Pool capacity | A pool configured with size 2 provides at most two physical connections. 
Thread contention | Multiple Java threads can compete for the same pool. 
Connection reuse | Different Java threads can use the same physical connection at different times. 
Acquisition timeout | A thread can fail if it cannot obtain a connection before the timeout. 
PostgreSQL sessions | `pg_stat_activity` exposes information about database sessions. 
Session state | PostgreSQL `idle` does not necessarily mean HikariCP considers the connection available.
---
## 9. Important lessons
The most important lesson from M0 is that these are three different things:

1. **Java threads** — application workers executing Java code.
2. **HikariCP connections** — reusable database connections borrowed by those workers.
3. **PostgreSQL backend processes** — server-side processes handling database sessions.
They are related, but they are not interchangeable.
For example, our second experiment had:
- Three Java threads.
- Two physical database connections.
- Two PostgreSQL backend processes.
This is the foundation for understanding PostgreSQL connection management and server architecture.
---

## 10. M0 completion checklist
- [x] Configure Java 21 and Maven.
- [x] Install and configure PostgreSQL.
- [x] Create `postgres_internals_lab`.
- [x] Configure Spring Boot datasource.
- [x] Connect Java to PostgreSQL.
- [x] Observe PostgreSQL backend PIDs.
- [x] Demonstrate HikariCP connection reuse.
- [x] Demonstrate connection pool contention.
- [x] Demonstrate connection acquisition timeout.
- [x] Inspect PostgreSQL sessions through `pg_stat_activity`.

## 11. Next milestone — M1: PostgreSQL Architecture and Backend Processes
The next milestone will focus on understanding what happens inside the PostgreSQL server.
Topics to investigate:
- PostgreSQL process architecture.
- Postmaster process.
- Backend processes.
- Shared memory.
- Shared buffers.
- Background workers.
- WAL writer and checkpointer.
- How a client connection maps to a backend process.
- 
**M0 conclusion:** Demonstrated how Java obtains, uses, shares, 
and releases PostgreSQL connections. We are now ready to investigate what happens inside PostgreSQL after a 
connection reaches the server.