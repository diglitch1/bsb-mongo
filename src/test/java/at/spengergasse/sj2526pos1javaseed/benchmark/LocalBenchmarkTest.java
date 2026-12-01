package at.spengergasse.sj2526pos1javaseed.benchmark;

import at.spengergasse.sj2526pos1javaseed.TestContainersConfiguration;
import java.io.IOException;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Local half of the local-vs-cloud comparison: same suite, databases in local Docker containers
 * (Testcontainers, postgres:18-alpine + mongo:8). Run together with CloudBenchmarkTest on the same PC.
 * Only runs when CLOUD_BENCHMARK=true, so the normal test suite is unchanged.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@Import(TestContainersConfiguration.class)
@EnabledIfEnvironmentVariable(named = "CLOUD_BENCHMARK", matches = "true")
class LocalBenchmarkTest extends LocationBenchmark {

    @Autowired
    private BenchmarkRunner runner;

    @ParameterizedTest(name = "local CRUD benchmark with {0} users")
    @ValueSource(ints = {100, 1000})
    void local(int users) throws IOException {
        runAndSave(runner, new Location("local", "docker", "docker", "local"), users);
    }
}
