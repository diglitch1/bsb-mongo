package at.spengergasse.sj2526pos1javaseed.benchmark;

import at.spengergasse.sj2526pos1javaseed.TestContainersConfiguration;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Manually triggered CRUD benchmark for the local frontend.
 * Uses isolated PostgreSQL and MongoDB Testcontainers.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@Import(TestContainersConfiguration.class)
class WebBenchmarkManualTest {

    @Autowired
    private BenchmarkRunner runner;

    @Test
    @EnabledIfSystemProperty(named = "bsb.benchmark.web", matches = "true")
    void runFromDashboard() throws IOException {

        int users = Integer.parseInt(System.getProperty("bsb.benchmark.users", "100"));

        Assertions.assertTrue(users == 100 || users == 1000 || users == 100000, "Invalid benchmark size");

        int repetitions = users == 100000 ? 1 : 3;

        List<String> csv = new ArrayList<>();
        csv.add("users,iteration,operation," + "sql_ms,mongo_ms,sql_items,mongo_items");

        for (int iteration = 1; iteration <= repetitions; iteration++) {

            var results = runner.runCrudSuite(users);

            Assertions.assertEquals(8, results.size());

            for (var metric : results) {

                Assertions.assertEquals(metric.sqlItems(), metric.mongoItems(), metric.operation());

                csv.add(metric.csv(users, iteration));
            }
        }

        Path output = Path.of("target", "benchmarks", "web-crud-" + users + ".csv");

        Files.createDirectories(output.getParent());

        Files.write(output, csv, StandardCharsets.UTF_8);

        System.out.println("Benchmark results saved: " + output.toAbsolutePath());
    }
}
