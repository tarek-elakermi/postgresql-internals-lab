# M1 --- PostgreSQL Architecture and Backend Processes

## Objective

Understand what happens inside the PostgreSQL server after a Java
application sends SQL.

This milestone explores PostgreSQL server processes, dirty buffers, the
background writer, the checkpointer, and PostgreSQL I/O statistics.

**Environment** - PostgreSQL 18.1 - Java 21 - Spring Boot 4.2.1 - Spring
JDBC / `JdbcTemplate` - PostgreSQL JDBC driver 42.7.15

All Java experiments use the project's `RunLabExperiment` strategy and
are activated through the experiment runner using a qualifier. No JPA,
Hibernate, or Spring Data is used.

------------------------------------------------------------------------

## M1.0 --- Inspect PostgreSQL server processes

### Goal

Identify the processes running inside the PostgreSQL server and
understand their broad responsibilities.

### Investigation

Queried `pg_stat_activity` to inspect PostgreSQL activity and server
processes. The investigation showed that PostgreSQL uses different
processes for client connections and internal maintenance tasks.

Examples observed included: - Client backend processes: serve client
connections and execute their SQL. - Background writer: writes dirty
shared buffers gradually. - Checkpointer: performs checkpoint work. -
WAL writer: writes WAL buffers. - Autovacuum launcher: coordinates
automatic vacuum workers. - Logical replication launcher: coordinates
logical replication workers. - I/O workers: support PostgreSQL I/O
operations.

A Java application's database connection is served by a PostgreSQL
client backend. Separate client connections are served by separate
backend processes.

### Key learning

A PostgreSQL backend is not the whole database server. It is the server
process serving a particular client connection. PostgreSQL also runs
background processes that perform shared maintenance and storage tasks.

------------------------------------------------------------------------

## M1.1 --- Inspect checkpoints

### Goal

Observe checkpoint statistics and understand what a checkpoint does.

### Investigation

Used `pg_stat_checkpointer` to inspect checkpoint counters and timing
information. A manual `CHECKPOINT` was executed between measurements to
observe the changes.

Important statistics include: - `num_timed`: checkpoints initiated by
the configured checkpoint schedule. - `num_requested`: checkpoints
requested before the scheduled time. - `num_done`: completed
checkpoints. - `write_time`: time spent writing checkpoint buffers, in
milliseconds. - `sync_time`: time spent synchronizing files, in
milliseconds. - `buffers_written`: buffers written by checkpointer
activity.

### Key learning

A checkpoint makes sure the WAL needed to recover database changes is
safely stored before the corresponding dirty data pages are written and
synchronized to durable storage.

A transaction commit does not normally require every modified data page
to be written immediately. WAL provides the recovery mechanism;
checkpoints help limit how far PostgreSQL must replay WAL during crash
recovery.

The counters are cumulative statistics. Compare snapshots before and
after an operation rather than interpreting a counter as belonging to
one specific SQL statement.

------------------------------------------------------------------------

## M1.2 --- Dirty buffers, background writer, and checkpointer

### Goal

Understand how modified pages in shared buffers are eventually written
to storage, and distinguish the responsibilities of the backend,
background writer, and checkpointer.

### Investigation

Created test tables and inserted workloads of different sizes, then
inspected PostgreSQL statistics including: - `pg_stat_bgwriter` -
`pg_stat_checkpointer` - `pg_stat_io` - Relevant PostgreSQL
configuration settings

A smaller workload used a table named `buffer_write_test`. A larger
workload used `buffer_pressure_test` with 300,000 rows and a larger text
payload.

### Responsibilities

  -----------------------------------------------------------------------
Process                             Main responsibility
  ----------------------------------- -----------------------------------
Client backend                      Executes SQL for its client; it can
also write dirty pages when needed.

Background writer                   Writes dirty buffers gradually in
the background to make clean
buffers available.

Checkpointer                        Writes and synchronizes dirty pages
as part of checkpoint processing.
  -----------------------------------------------------------------------

The backend can write dirty buffers itself. The background writer does
not own all page writes, and the checkpointer is not the only process
that can write data pages.

### Important observations

Earlier measurements showed activity from all three types of processes.
For example, one set of cumulative statistics showed relation writes
attributed to: - Background writer: 8,766 - Checkpointer: 2,620 - Client
backends: 21,410

Other snapshots produced different values because PostgreSQL statistics
are cumulative and activity continues between measurements.

The background writer's `maxwritten_clean` counter records occasions
when it stopped its cleaning scan after reaching its configured write
limit.

### Key learning

Dirty buffers can be written by client backends, the background writer,
or the checkpointer. Which process writes a page depends on the
circumstances and PostgreSQL's internal scheduling and buffer-management
behaviour.

------------------------------------------------------------------------

## M1.3 --- Inspect I/O using `pg_stat_io`

### Goal

Explore PostgreSQL I/O statistics by process type, object type, and I/O
context.

### Java experiment

Implemented `PostgreSQLIOInspectionExperiment`, which queries
`pg_stat_io` for: - `client backend` - `background writer` -
`checkpointer`

The experiment displays these fields: - `backend_type` - `object` -
`context` - `reads` - `writes` - `writebacks` - `extends` - `fsyncs`

### Meaning of the dimensions

**Object** - `relation`: database relations, such as tables and
indexes. - `wal`: write-ahead log. - `temp relation`: temporary
relations used for temporary data.

**Context** - `normal`: regular I/O activity. - `init`: initialization
of newly created relations. - `bulkread`: I/O associated with
bulk-reading operations. - `bulkwrite`: I/O associated with bulk-writing
operations. - `vacuum`: I/O associated with vacuum operations.

### Observed example

One successful run returned 16 combinations. Among its cumulative
values: - Client backend relation writes: 21,410. - Background writer
relation writes: 10,144. - Checkpointer relation writes: 17,099. -
Client backend WAL writes: 12,334 across the displayed `init` and
`normal` contexts. - Checkpointer WAL writes: 41.

These values came from that particular snapshot and are not permanent
expected values.

### Key learning

`pg_stat_io` separates I/O by process, object, and context. A relation
write is not the same thing as a WAL write.

A `NULL` value means that a statistic is not applicable or not collected
for that combination. It must not automatically be interpreted as zero.

The counters are cumulative and aggregated. They do not identify the
exact SQL statement responsible for every I/O operation. Also, a
PostgreSQL read does not necessarily mean a physical disk read; the
operating system cache may satisfy it.

------------------------------------------------------------------------

## M1.4 --- Java-controlled buffer-pressure workload

### Goal

Run a controlled workload entirely from Java and compare PostgreSQL I/O
statistics before and after it.

### Implementation

Created `JavaBufferPressureExperiment`, implementing `RunLabExperiment`.

The experiment performs the following steps through `JdbcTemplate`:

1.  Creates the dedicated table `java_buffer_pressure_test` if it does
    not exist.
2.  Truncates that table and restarts its identity sequence, making
    repeat runs predictable.
3.  Captures initial snapshots from `pg_stat_io`, `pg_stat_bgwriter`,
    and `pg_stat_checkpointer`.
4.  Inserts 300,000 rows using one SQL statement and PostgreSQL's
    `generate_series`.
5.  Captures the statistics again.
6.  Displays the differences between the two snapshots.
7.  Verifies the number of inserted rows.

The payload expression is:

``` sql
repeat(md5(g::text), 32)
```

This produces a 1,024-character text value for each generated row.

### Actual result

The experiment completed successfully on 30 December 2026.

Measurement                 Result
  --------------------- ------------
Rows inserted              300,000
Rows found in table        300,000
Execution time           14,708 ms
Verification            Successful

### `pg_stat_io` differences

Backend             Object     Context     Writes   Reads
  ------------------- ---------- --------- -------- -------
Background writer   relation   normal       4,596    NULL
Checkpointer        relation   normal           0    NULL
Checkpointer        wal        normal           0       0
Client backend      relation   normal      22,724       6
Client backend      wal        normal      24,990       0

Other displayed contexts had zero differences for the reported counters.

`NULL` means the statistic is not applicable or not collected for that
combination, rather than a measured zero.

### Background writer differences

Counter                Difference
  -------------------- ------------
`buffers_clean`             4,596
`maxwritten_clean`             45
`buffers_alloc`            43,441

The background writer cleaned 4,596 buffers during the measurement
interval. It reached its configured cleaning limit 45 times.

### Checkpointer differences

Counter                   Difference
  ----------------------- ------------
Timed checkpoints                  0
Requested checkpoints              0
Completed checkpoints              0
Buffers written                    0
Write time                      0 ms
Sync time                       0 ms
SLRU buffers written               0

No checkpoint occurred during the measurement interval. This is normal:
the workload did not necessarily require a checkpoint during those
approximately 15 seconds.

### Interpretation

The client backend performed the INSERT and was responsible for
substantial relation and WAL I/O. The background writer also cleaned
dirty buffers during the workload. The checkpointer recorded no activity
because no checkpoint occurred during the measurement window.

This demonstrates that: - Client backends can write dirty relation pages
themselves. - The background writer can write dirty buffers gradually
while client work is running. - Checkpointer activity is tied to
checkpoints, so it need not occur during every workload.

The statistics are global PostgreSQL counters grouped by backend type,
object, and context. Other database activity can contribute to the
measured differences, so the values should not be treated as an exact
per-statement I/O trace.

------------------------------------------------------------------------

## Overall M1 conclusions

1.  PostgreSQL uses client backends and multiple internal background
    processes.
2.  A client backend executes SQL for its connection and can write dirty
    data pages.
3.  The background writer gradually cleans dirty buffers.
4.  The checkpointer writes and synchronizes dirty pages as part of
    checkpoint processing.
5.  WAL and relation data are different I/O objects and serve different
    purposes.
6.  `pg_stat_io` helps inspect I/O by backend type, object, and context.
7.  PostgreSQL statistics are cumulative; before/after snapshots are
    useful for observing changes, but they do not provide exact
    statement-level attribution.

**M1 completed.**
