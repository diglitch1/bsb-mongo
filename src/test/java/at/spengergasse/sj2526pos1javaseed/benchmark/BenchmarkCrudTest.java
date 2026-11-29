package at.spengergasse.sj2526pos1javaseed.benchmark;

import at.spengergasse.sj2526pos1javaseed.TestContainersConfiguration;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Integration tests for BenchmarkRunner's eight CRUD measurements.
 * Uses temporary PostgreSQL and MongoDB containers supplied by the project's
 * TestContainersConfiguration, not the normal development databases.
 *
 * WARNING: runCrudSuite() calls seeder.reset(), so this class must continue
 * using the isolated Testcontainers configuration.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@Import(TestContainersConfiguration.class)
class BenchmarkCrudTest {

    private static final int REPETITIONS = 3;
    private static final List<String> OPERATIONS = List.of(
            "WRITE",
            "FIND_ALL",
            "FIND_FILTER",
            "FIND_FILTER_PROJECTION",
            "FIND_FILTER_PROJECTION_SORT",
            "UPDATE_FILTER",
            "UPDATE_ALL",
            "DELETE_FILTER");

    @Autowired
    private BenchmarkRunner benchmarkRunner;

    @ParameterizedTest(name = "CRUD benchmark with {0} users")
    @ValueSource(ints = {100, 1000})
    void benchmarkSmallAndMediumDatasets(int users) throws IOException {
        runBenchmarkAndSaveCsv(users, REPETITIONS);
    }

    @Disabled("100,000-user benchmark is run manually, not in CI")
    @Test
    void benchmark100000Users() throws IOException {
        runBenchmarkAndSaveCsv(100_000, 1);
    }

    private void runBenchmarkAndSaveCsv(int users, int repetitions) throws IOException {
        List<String> csv = new ArrayList<>();
        csv.add("users,iteration,operation,sql_ms,mongo_ms,sql_items,mongo_items");

        for (int iteration = 1; iteration <= repetitions; iteration++) {
            // Seeder reset and regeneration are handled by the runner itself.
            List<BenchmarkRunner.Metric> results = benchmarkRunner.runCrudSuite(users);

            Assertions.assertEquals(
                    OPERATIONS,
                    results.stream().map(BenchmarkRunner.Metric::operation).toList(),
                    "All eight required CRUD operations must be measured in order");

            System.out.printf(Locale.US, "%n=== BSB CRUD: %d users (run %d/%d) ===%n", users, iteration, repetitions);
            System.out.printf("%-30s %14s %14s %12s%n", "Operation", "SQL (ms)", "Mongo (ms)", "Items");

            for (BenchmarkRunner.Metric metric : results) {
                Assertions.assertEquals(
                        metric.sqlItems(),
                        metric.mongoItems(),
                        "Different SQL/Mongo result counts for " + metric.operation());
                Assertions.assertTrue(
                        Double.isFinite(metric.sqlMilliseconds()) && metric.sqlMilliseconds() >= 0,
                        "Invalid SQL timing for " + metric.operation());
                Assertions.assertTrue(
                        Double.isFinite(metric.mongoMilliseconds()) && metric.mongoMilliseconds() >= 0,
                        "Invalid MongoDB timing for " + metric.operation());

                if (metric.operation().equals("WRITE") || metric.operation().equals("FIND_ALL")) {
                    Assertions.assertEquals(users, metric.sqlItems(), "Wrong user count for " + metric.operation());
                }

                System.out.printf(
                        Locale.US,
                        "%-30s %14.2f %14.2f %12d%n",
                        metric.operation(),
                        metric.sqlMilliseconds(),
                        metric.mongoMilliseconds(),
                        metric.sqlItems());
                csv.add(metric.csv(users, iteration));
            }
        }

        Path output = Path.of("target", "benchmarks", "crud-" + users + ".csv");
        Files.createDirectories(output.getParent());
        Files.write(output, csv, StandardCharsets.UTF_8);
        System.out.println("CSV saved to: " + output.toAbsolutePath());
    }
}
