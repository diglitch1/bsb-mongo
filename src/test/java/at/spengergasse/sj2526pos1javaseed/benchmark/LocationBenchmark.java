package at.spengergasse.sj2526pos1javaseed.benchmark;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Shared part of the local-vs-cloud comparison: runs the existing 8-operation CRUD suite
 * (BenchmarkRunner, unchanged) and writes one CSV row per database, operation and iteration.
 * Only WHERE the databases run differs between LocalBenchmarkTest and CloudBenchmarkTest.
 */
abstract class LocationBenchmark {
    static final int REPETITIONS = 3;
    static final String HEADER =
            "run_id,executed_at_utc,client,dbms,location,provider,region,users,iteration,operation,duration_ms,items,status,notes";

    /** Where the two databases run, written into every row. */
    record Location(String location, String sqlProvider, String mongoProvider, String region) {}

    static void runAndSave(BenchmarkRunner runner, Location where, int users) throws IOException {
        String executedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
        String runId = where.location() + "-" + executedAt.substring(0, 10);
        String client = System.getenv().getOrDefault("BENCHMARK_CLIENT", "unknown");
        List<String> csv = new ArrayList<>(List.of(HEADER));

        for (int iteration = 1; iteration <= REPETITIONS; iteration++) {
            System.out.printf(
                    Locale.US, "%n=== %s, %d users, run %d/%d ===%n", where.location(), users, iteration, REPETITIONS);
            for (BenchmarkRunner.Metric m : runner.runCrudSuite(users)) {
                System.out.printf(
                        Locale.US,
                        "%-30s SQL %10.2f ms   Mongo %10.2f ms%n",
                        m.operation(),
                        m.sqlMilliseconds(),
                        m.mongoMilliseconds());
                csv.add(row(
                        runId,
                        executedAt,
                        client,
                        "postgresql",
                        where.location(),
                        where.sqlProvider(),
                        where.region(),
                        users,
                        iteration,
                        m.operation(),
                        m.sqlMilliseconds(),
                        m.sqlItems()));
                csv.add(row(
                        runId,
                        executedAt,
                        client,
                        "mongodb",
                        where.location(),
                        where.mongoProvider(),
                        where.region(),
                        users,
                        iteration,
                        m.operation(),
                        m.mongoMilliseconds(),
                        m.mongoItems()));
            }
        }

        Path output = Path.of("target", "benchmarks", "cloud", "crud-" + where.location() + "-" + users + ".csv");
        Files.createDirectories(output.getParent());
        Files.write(output, csv);
        System.out.println("CSV saved to: " + output.toAbsolutePath());
    }

    private static String row(
            String runId,
            String executedAt,
            String client,
            String dbms,
            String location,
            String provider,
            String region,
            int users,
            int iteration,
            String operation,
            double ms,
            long items) {
        return String.format(
                Locale.ROOT,
                "%s,%s,%s,%s,%s,%s,%s,%d,%d,%s,%.3f,%d,ok,",
                runId,
                executedAt,
                client,
                dbms,
                location,
                provider,
                region,
                users,
                iteration,
                operation,
                ms,
                items);
    }
}
