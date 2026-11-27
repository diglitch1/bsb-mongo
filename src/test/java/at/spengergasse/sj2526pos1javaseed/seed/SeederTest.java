package at.spengergasse.sj2526pos1javaseed.seed;

import static org.assertj.core.api.Assertions.assertThat;

import at.spengergasse.sj2526pos1javaseed.TestContainersConfiguration;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.UserDocument;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
@Import(TestContainersConfiguration.class)
class SeederTest {
    static final int N = 200;

    @Autowired
    Seeder seeder;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    MongoTemplate mongo;

    @Test
    void writesTheSameDataIntoBothDatabases() {
        seeder.reset();
        seeder.seed(N);

        int profiles = N * SeedGenerator.PROFILES_PER_USER;
        int matches = profiles * SeedGenerator.MATCHES_PER_PROFILE;

        assertThat(sql("select count(*) from users")).isEqualTo(N);
        assertThat(sql("select count(*) from profile")).isEqualTo(profiles);
        assertThat(sql("select count(*) from profile_matches")).isEqualTo(matches);
        assertThat(mongo.count(new Query(), UserDocument.class)).isEqualTo(N);

        // same frozen profiles and same requests on both sides
        long frozenSql = sql("select count(*) from profile where freezer_id is not null");
        long requestsSql = sql("select count(*) from request");
        assertThat(mongoCount("$profiles", new Document("profiles.freezer", new Document("$ne", null))))
                .isEqualTo(frozenSql);
        assertThat(mongoCount("$profiles.requests", null)).isEqualTo(requestsSql);
        assertThat(requestsSql).isPositive();
    }

    @Test
    void resetEmptiesBothDatabases() {
        seeder.reset();
        seeder.seed(10);
        seeder.reset();
        assertThat(sql("select count(*) from users")).isZero();
        assertThat(mongo.count(new Query(), UserDocument.class)).isZero();
    }

    private long sql(String query) {
        return jdbc.queryForObject(query, Long.class);
    }

    /** Counts embedded elements: unwind profiles (and optionally requests), optional match. */
    private long mongoCount(String unwindPath, Document match) {
        var pipeline = new java.util.ArrayList<Document>();
        pipeline.add(new Document("$unwind", "$profiles"));
        if (unwindPath.equals("$profiles.requests")) {
            pipeline.add(new Document("$unwind", "$profiles.requests"));
        }
        if (match != null) {
            pipeline.add(new Document("$match", match));
        }
        pipeline.add(new Document("$count", "n"));
        var result = mongo.getCollection("users").aggregate(pipeline).first();
        return result == null ? 0 : ((Number) result.get("n")).longValue();
    }
}
