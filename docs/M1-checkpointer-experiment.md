
# M1.2 - PostgreSQL Checkpointer Experiment
## Objective

Understand PostgreSQL checkpoint behavior by inspecting
pg_stat_checkpointer before and after executing a manual
CHECKPOINT command.

## Environment

- PostgreSQL 18.1
- Java 21
- Spring Boot 4.2.1
- Spring JdbcTemplate
- Database: postgres_internals_lab

## Experiment

1. Read checkpoint statistics from pg_stat_checkpointer.
2. Execute CHECKPOINT through JdbcTemplate.
3. Read checkpoint statistics again.
4. Compare the cumulative counters.

## Results

Statistic | Before | After | Difference |
num_timed | 1021 | 1021 | 0 |
num_requested | 11 | 12 | +1 |
num_done | 24 | 25 | +1 |
write_time | 114176 | 114177 | +1 |
sync_time | 480 | 481 | +1 |
buffers_written | 1065 | 1065 | 0 |
slru_written | 39 | 39 | 0 |

## Observations

- One additional requested checkpoint was recorded.
- One additional checkpoint completed.
- No additional shared buffers were counted as written.
- Write and synchronization times increased slightly.
- No timed checkpoint was recorded during the experiment.

## Conclusion

The experiment demonstrated how PostgreSQL exposes checkpoint
activity through pg_stat_checkpointer.

A completed checkpoint does not necessarily increase the
buffers_written counter.

The Java application successfully requested a manual checkpoint
and observed the resulting statistics.

## Important concepts
- Checkpointer
- Dirty pages
- Shared buffers
- Write-Ahead Logging (WAL)
- Checkpoint statistics
- Cumulative statistics
