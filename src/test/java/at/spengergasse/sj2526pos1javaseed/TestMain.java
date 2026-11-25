package at.spengergasse.sj2526pos1javaseed;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.containers.PostgreSQLContainer;

@TestConfiguration
public class TestMain {
    @Bean
    @ServiceConnection
    @SuppressWarnings("resource") // ignore resource-leak
    PostgreSQLContainer<?> testMainPostgreContainer() {
        return new PostgreSQLContainer<>("postgres:18-alpine")
                .withExposedPorts(5432)
                .withUsername("admin")
                .withPassword("Moin1234")
                .withReuse(true);
    }

    @Bean
    @ServiceConnection
    @SuppressWarnings("resource") // ignore resource-leak
    MongoDBContainer testMainMongoContainer() {
        return new MongoDBContainer("mongo:8").withReuse(true);
    }

    public static void main(String[] args) {
        SpringApplication.from(Sj2526Pos1JavaSeedApplication::main)
                .with(TestMain.class)
                .run(args);
    }
}
