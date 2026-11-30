package at.spengergasse.sj2526pos1javaseed.benchmark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import at.spengergasse.sj2526pos1javaseed.TestContainersConfiguration;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Runs the index comparison and the aggregation comparison and writes
 * target/benchmarks/index-N.csv and aggregation-N.csv.
 * Uses the throwaway Testcontainers databases (the runners reset all data).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@Import(TestContainersConfiguration.class)
class IndexAggregationBenchmarkTest {

    @Autowired
    private IndexBenchmarkRunner indexRunner;

    @Autowired
    private AggregationBenchmarkRunner aggregationRunner;

    @ParameterizedTest(name = "index + aggregation with {0} users")
    @ValueSource(ints = {100, 1000})
    void smallAndMedium(int users) throws IOException {
        runAndSave(users);
    }

    @Disabled("100,000-user benchmark is run manually, not in CI")
    @Test
    void large() throws IOException {
        runAndSave(100_000);
    }

    private void runAndSave(int users) throws IOException {
        List<IndexBenchmarkRunner.Metric> index = indexRunner.run(users);
        List<String> indexCsv = new ArrayList<>(List.of(IndexBenchmarkRunner.Metric.CSV_HEADER));
        System.out.printf(Locale.US, "%n=== Index, %d users ===%n", users);
        System.out.printf("%-30s %12s %12s %12s %12s%n", "Query", "no idx (ms)", "idx (ms)", "docs no idx", "docs idx");
        for (var m : index) {
            // without an index MongoDB has to read every document
            assertEquals(users, m.noIndexDocsExamined(), m.operation());
            // with an index it reads at most the matching ones
            assertTrue(m.indexDocsExamined() <= m.results(), m.operation());
            System.out.printf(
                    Locale.US,
                    "%-30s %12.3f %12.3f %12d %12d%n",
                    m.operation(),
                    m.noIndexMs(),
                    m.indexMs(),
                    m.noIndexDocsExamined(),
                    m.indexDocsExamined());
            indexCsv.add(m.csv(users));
        }

        List<AggregationBenchmarkRunner.Metric> aggregation = aggregationRunner.run(users);
        List<String> aggregationCsv = new ArrayList<>(List.of(AggregationBenchmarkRunner.Metric.CSV_HEADER));
        System.out.printf(Locale.US, "%n=== Aggregation, %d users ===%n", users);
        for (var m : aggregation) {
            System.out.printf(
                    Locale.US,
                    "%-25s SQL %10.3f ms  Mongo %10.3f ms  %s%n",
                    m.operation(),
                    m.sqlMs(),
                    m.mongoMs(),
                    m.rows());
            aggregationCsv.add(m.csv(users));
        }

        Path dir = Path.of("target", "benchmarks");
        Files.createDirectories(dir);
        Files.write(dir.resolve("index-" + users + ".csv"), indexCsv);
        Files.write(dir.resolve("aggregation-" + users + ".csv"), aggregationCsv);
    }
}
