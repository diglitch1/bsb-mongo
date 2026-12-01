# Local vs. cloud databases

The same 8 CRUD operations (`BenchmarkRunner`, unchanged) were run against local Docker databases
and against cloud databases, from the same PC within the same hour. Only the app runs locally;
nothing is hosted in the cloud except the two databases.

```
              this PC (Spring Boot benchmark)
              /                         \
   local Docker                          internet (TLS)
   postgres:18-alpine, mongo:8           Neon PostgreSQL 18.7  +  MongoDB Atlas M0 (8.0)
                                         both AWS eu-central-1 (Frankfurt)
```

## Setup

| | PostgreSQL | MongoDB |
|---|---|---|
| Provider | [Neon](https://neon.com/pricing), Free plan | [MongoDB Atlas](https://www.mongodb.com/docs/atlas/reference/free-shared-limitations/), M0 Free |
| Region | AWS eu-central-1 (Frankfurt) | AWS eu-central-1 (Frankfurt) |
| Version | 18.7 (local: 18) | 8.0.39 (local: 8) |
| Limits | 1 GB storage, compute scales to zero when idle | 512 MB storage, shared CPU/RAM, 500 connections |
| Access | `sslmode=require` (TLS), password | TLS (`mongodb+srv`), password, IP access list (only our IP) |
| Database | `neondb` (dedicated to the benchmark) | `bsb_cloud_benchmark` (dedicated to the benchmark) |

Why Neon and not Azure: Azure Database for PostgreSQL could not be created with our Azure for
Students account (exact error not recorded). Neon is free, needs no credit card and runs
PostgreSQL 18 like the local container, so it is a fair stand-in.

### Steps

1. Atlas: create an M0 cluster (AWS, Frankfurt, no sample data), a database user and add the own
   IP under Network Access. Connect -> Drivers -> Java gives the `mongodb+srv://...` string.
2. Neon: create a project (AWS Frankfurt), Connect with **connection pooling off** gives the
   `postgresql://...` string.
3. Put both into a file **outside the repo**, e.g. `~/.config/bsb-cloud.env` (`chmod 600`):

   ```sh
   MONGO_URI='mongodb+srv://USER:PASSWORD@CLUSTER.mongodb.net/'
   NEON_URL='postgresql://USER:PASSWORD@HOST.eu-central-1.aws.neon.tech/neondb?sslmode=require'
   ```

Nothing secret is in git: the tests read only these environment variables and never print them.

## Running it

```sh
set -a; . ~/.config/bsb-cloud.env; set +a
export CLOUD_BENCHMARK=true BENCHMARK_CLIENT=my-pc
./mvnw test -Dtest=CloudBenchmarkTest    # Neon + Atlas, 100 and 1,000 users, ~1 min
./mvnw test -Dtest=LocalBenchmarkTest    # same suite on local containers, ~30 s
```

Windows (PowerShell): `$env:NEON_URL='...'; $env:MONGO_URI='...'; $env:CLOUD_BENCHMARK='true'`,
then `.\mvnw.cmd test -Dtest=CloudBenchmarkTest`.

- Without `CLOUD_BENCHMARK=true` both tests are skipped, so `./mvnw test` stays as before.
- `CloudBenchmarkTest` uses no Testcontainers. Before measuring it checks that PostgreSQL really
  is a `*.neon.tech` host and MongoDB a `*.mongodb.net` host, otherwise it fails.
- The runner resets both databases (TRUNCATE / drop collection): only ever point it at the
  dedicated benchmark databases.
- Output: `target/benchmarks/cloud/crud-{local,cloud}-{100,1000}.csv`, one row per database,
  operation and run:
  `run_id,executed_at_utc,client,dbms,location,provider,region,users,iteration,operation,duration_ms,items,status,notes`.
  The results below are copied to `docs/benchmarks/cloud/`.

## Results

Measured 2026-12-01 on one PC: AMD Ryzen 7 PRO 5850U, 14 GB RAM, Arch Linux, Java 25, home
internet to Frankfurt. 3 runs per size, the table shows the median; every single run is
in the CSVs. Timing is the same as in the local CRUD benchmark: data generation, reset and result
checks are outside the stopwatch, `WRITE` is the full bulk insert of all users.

**100 users** (median, ms)

| Operation | SQL local | SQL cloud | Mongo local | Mongo cloud |
|---|---|---|---|---|
| WRITE | 155.4 | 434.5 | 91.5 | 1,148.4 |
| FIND_ALL | 15.2 | 47.6 | 18.8 | 87.7 |
| FIND_FILTER | 10.0 | 114.1 | 3.3 | 19.1 |
| FIND_FILTER_PROJECTION | 2.4 | 35.7 | 3.8 | 19.6 |
| FIND_FILTER_PROJECTION_SORT | 3.2 | 36.0 | 3.6 | 20.4 |
| UPDATE_FILTER | 3.4 | 37.8 | 7.1 | 33.2 |
| UPDATE_ALL | 3.2 | 38.4 | 13.3 | 40.7 |
| DELETE_FILTER | 3.9 | 37.2 | 6.7 | 32.4 |

**1,000 users** (median, ms)

| Operation | SQL local | SQL cloud | Mongo local | Mongo cloud |
|---|---|---|---|---|
| WRITE | 866.4 | 2,897.9 | 185.2 | 3,480.2 |
| FIND_ALL | 37.3 | 73.6 | 78.1 | 225.6 |
| FIND_FILTER | 10.3 | 110.8 | 3.2 | 19.6 |
| FIND_FILTER_PROJECTION | 2.4 | 35.9 | 5.3 | 37.7 |
| FIND_FILTER_PROJECTION_SORT | 2.4 | 35.1 | 5.7 | 38.1 |
| UPDATE_FILTER | 4.0 | 36.8 | 29.0 | 30.9 |
| UPDATE_ALL | 12.1 | 46.3 | 39.7 | 136.9 |
| DELETE_FILTER | 3.8 | 56.5 | 12.2 | 32.9 |

### What it shows

- **The network dominates small operations.** Locally most operations take 2-13 ms; in the
  cloud almost nothing goes below ~19 ms (Mongo) or ~35 ms (SQL). That floor is the round trips
  over the internet, not the database work. SQL pays more of them per operation (transaction
  begin, statement, commit; the SQL `FIND_FILTER` runs 2 queries plus lazy loading, hence ~110 ms).
- **Bulk writes suffer most in Atlas M0**: Mongo `WRITE` goes from 185 ms to 3.5 s for 1,000
  users. M0 runs on shared hardware with throughput limits, while locally Mongo was the fastest
  writer. Neon's SQL write gets about 3x slower.
- **The local ranking does not always survive the cloud.** Locally Mongo writes 4.7x faster than
  SQL (1,000 users); in the cloud SQL is faster. So "which database is faster" also depends on
  where and on which tier it runs.
- The first run of each size is slower in the cloud (Neon wakes up from scale-to-zero,
  connections are opened); that is why the median of 3 is used.

### Limits

- Free tiers on shared hardware: values can vary between runs and times of day.
- Local and cloud differ in network **and** hardware **and** tier, so the cloud numbers measure
  "our app against a free cloud database", not PostgreSQL vs. MongoDB alone.
- **100,000 users were not run in the cloud** (`not_run_reason=free_tier_limit`): the data set
  would come close to the 512 MB Atlas limit and M0 throttles throughput. The 100,000-user
  values exist locally (`docs/benchmarks/crud-100000.csv`).

## After the project

Delete or pause both cloud projects and remove the own IP from the Atlas access list.
