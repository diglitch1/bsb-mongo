package at.spengergasse.sj2526pos1javaseed.benchmark;

import at.spengergasse.sj2526pos1javaseed.TestContainersConfiguration;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Tests MongoDB embedding against referencing.
 * Uses temporary Testcontainers databases.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@Import(TestContainersConfiguration.class)
class ReferencingBenchmarkTest {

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
    private ReferencingBenchmarkRunner runner;

    @ParameterizedTest(name = "Referencing vs Embedding: {0} users")
    @ValueSource(ints = {100, 1_000})
    void benchmarkSmallDatasets(int users) throws IOException {
        runBenchmarkAndSaveCsv(users, REPETITIONS);
    }

    @Test
    @Disabled("Manual stress test - enable after optimization")
    void benchmark100000Users() throws IOException {
        runBenchmarkAndSaveCsv(100_000, 1);
    }

    private void runBenchmarkAndSaveCsv(int users, int repetitions) throws IOException {

        List<String> csv = new ArrayList<>();

        csv.add("users,iteration,operation," + "embedded_ms,referencing_ms," + "embedded_items,referencing_items");

        for (int iteration = 1; iteration <= repetitions; iteration++) {

            List<ReferencingBenchmarkRunner.Metric> metrics = runner.runSuite(users);

            Assertions.assertEquals(
                    OPERATIONS,
                    metrics.stream()
                            .map(ReferencingBenchmarkRunner.Metric::operation)
                            .toList());

            for (var metric : metrics) {

                Assertions.assertEquals(metric.embeddedItems(), metric.referencingItems(), metric.operation());

                Assertions.assertTrue(Double.isFinite(metric.embeddedMilliseconds()));

                Assertions.assertTrue(Double.isFinite(metric.referencingMilliseconds()));

                Assertions.assertTrue(metric.embeddedMilliseconds() >= 0);

                Assertions.assertTrue(metric.referencingMilliseconds() >= 0);

                csv.add(metric.csv(users, iteration));

                System.out.printf(
                        "%s (%d users): embedded %.3f ms vs referencing %.3f ms%n",
                        metric.operation(), users, metric.embeddedMilliseconds(), metric.referencingMilliseconds());
            }
        }

        Path outputDir = Path.of("target", "benchmarks");

        Files.createDirectories(outputDir);

        Files.write(outputDir.resolve("referencing-" + users + ".csv"), csv, StandardCharsets.UTF_8);
    }
}
