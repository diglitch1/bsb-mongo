package at.spengergasse.sj2526pos1javaseed.benchmark;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Cloud half of the local-vs-cloud comparison: the same suite against Neon (PostgreSQL) and
 * MongoDB Atlas M0, both AWS eu-central-1 (Frankfurt). No Testcontainers here, so the
 * connection really goes over the internet; checkCloudHosts() proves it before measuring.
 *
 * Needs CLOUD_BENCHMARK=true, NEON_URL and MONGO_URI (see docs/cloud.md). Credentials only come
 * from the environment and are never printed or written to the CSV.
 *
 * WARNING: the runner resets both databases, so use dedicated benchmark databases only.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@EnabledIfEnvironmentVariable(named = "CLOUD_BENCHMARK", matches = "true")
class CloudBenchmarkTest extends LocationBenchmark {
    static final String MONGO_DATABASE = "bsb_cloud_benchmark";

    @Autowired
    private BenchmarkRunner runner;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private MongoTemplate mongo;

    @DynamicPropertySource
    static void cloudDatabases(DynamicPropertyRegistry registry) {
        // Neon gives postgresql://user:password@host/db?sslmode=require; JDBC wants user and password separately
        URI neon = URI.create(System.getenv("NEON_URL"));
        String[] credentials = neon.getUserInfo().split(":", 2);
        registry.add(
                "spring.datasource.url",
                () -> "jdbc:postgresql://" + neon.getHost() + neon.getPath() + "?sslmode=require");
        registry.add("spring.datasource.username", () -> credentials[0]);
        registry.add("spring.datasource.password", () -> credentials[1]);
        registry.add("spring.data.mongodb.uri", () -> System.getenv("MONGO_URI"));
        registry.add("spring.data.mongodb.database", () -> MONGO_DATABASE);
    }

    /** A green test alone proves nothing: make sure both connections really point to the cloud. */
    @BeforeEach
    void checkCloudHosts() throws SQLException {
        try (var connection = dataSource.getConnection()) {
            String url = connection.getMetaData().getURL();
            assertTrue(url.contains(".neon.tech"), "PostgreSQL is not Neon");
            System.out.println("PostgreSQL: Neon, " + connection.getMetaData().getDatabaseProductVersion());
        }
        var hello = mongo.getDb().runCommand(new org.bson.Document("hello", 1));
        assertTrue(hello.getString("me").contains(".mongodb.net"), "MongoDB is not Atlas");
        System.out.println("MongoDB: Atlas, database " + mongo.getDb().getName());
    }

    @ParameterizedTest(name = "cloud CRUD benchmark with {0} users")
    @ValueSource(ints = {100, 1000})
    void cloud(int users) throws IOException {
        runAndSave(runner, new Location("cloud", "neon", "atlas", "aws-eu-central-1"), users);
    }
}
