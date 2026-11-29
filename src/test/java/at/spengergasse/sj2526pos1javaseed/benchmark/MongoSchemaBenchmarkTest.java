package at.spengergasse.sj2526pos1javaseed.benchmark;

import at.spengergasse.sj2526pos1javaseed.TestContainersConfiguration;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.UserDocument;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.schema.MongoUserSchema;
import at.spengergasse.sj2526pos1javaseed.seed.SeedGenerator;
import at.spengergasse.sj2526pos1javaseed.seed.Seeder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bson.Document;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@Import(TestContainersConfiguration.class)
class MongoSchemaBenchmarkTest {

    private static final int CHUNK_SIZE = 1000;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private MongoUserSchema schema;

    @Autowired
    private Seeder seeder;

    @Test
    void benchmarkSmallDatasets() throws IOException {
        benchmark(100, 3);
        benchmark(1000, 3);
    }

    @Test
    @Disabled("Run manually for the 100,000-user benchmark")
    void benchmark100000Users() throws IOException {
        benchmark(100000, 4);
    }

    private void benchmark(int users, int repetitions) throws IOException {

        // Generate identical test data before timing.
        mongoTemplate.dropCollection(UserDocument.class);
        seeder.writeMongo(SeedGenerator.generate(users));

        List<Document> documents = mongoTemplate.getCollection("users").find().into(new ArrayList<>());

        if (documents.size() != users) {
            throw new IllegalStateException("Expected " + users + " documents, got " + documents.size());
        }

        List<String> csv = new ArrayList<>();
        csv.add("iteration,unvalidated_ms,validated_ms,overhead_percent");

        for (int iteration = 1; iteration <= repetitions; iteration++) {

            schema.recreateUnvalidatedCollection();
            schema.recreateValidatedCollection();

            double unvalidatedMs;
            double validatedMs;

            // Alternate execution order to reduce warm-up bias.
            if (iteration % 2 == 1) {
                unvalidatedMs = insertTimed(documents, MongoUserSchema.UNVALIDATED);
                validatedMs = insertTimed(documents, MongoUserSchema.VALIDATED);
            } else {
                validatedMs = insertTimed(documents, MongoUserSchema.VALIDATED);
                unvalidatedMs = insertTimed(documents, MongoUserSchema.UNVALIDATED);
            }

            verifyCount(MongoUserSchema.UNVALIDATED, users);
            verifyCount(MongoUserSchema.VALIDATED, users);

            double overheadPercent = (validatedMs - unvalidatedMs) / unvalidatedMs * 100.0;

            System.out.printf(
                    Locale.US,
                    "JSON SCHEMA | users=%d | run=%d | " + "without=%.2f ms | with=%.2f ms | " + "difference=%+.2f%%%n",
                    users,
                    iteration,
                    unvalidatedMs,
                    validatedMs,
                    overheadPercent);

            csv.add(String.format(
                    Locale.US, "%d,%.3f,%.3f,%.2f", iteration, unvalidatedMs, validatedMs, overheadPercent));
        }

        Path directory = Path.of("target", "benchmarks");
        Files.createDirectories(directory);

        Path output = directory.resolve("json-schema-" + users + ".csv");

        Files.write(output, csv);

        System.out.println("CSV saved to: " + output.toAbsolutePath());
    }

    private double insertTimed(List<Document> documents, String collection) {
        long start = System.nanoTime();

        for (int i = 0; i < documents.size(); i += CHUNK_SIZE) {

            int end = Math.min(i + CHUNK_SIZE, documents.size());

            List<Document> chunk = new ArrayList<>(documents.subList(i, end));

            mongoTemplate.getCollection(collection).insertMany(chunk);
        }

        long finish = System.nanoTime();

        return (finish - start) / 1_000_000.0;
    }

    private void verifyCount(String collection, int expected) {

        long actual = mongoTemplate.getCollection(collection).countDocuments();

        if (actual != expected) {
            throw new IllegalStateException(collection + ": expected " + expected + " documents, got " + actual);
        }
    }
}
