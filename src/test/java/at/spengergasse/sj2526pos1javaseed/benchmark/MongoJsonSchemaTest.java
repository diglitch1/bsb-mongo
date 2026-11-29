package at.spengergasse.sj2526pos1javaseed.benchmark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import at.spengergasse.sj2526pos1javaseed.TestContainersConfiguration;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.MatchEmb;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.ProfileEmb;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.UserDocument;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.schema.MongoUserSchema;
import com.mongodb.MongoWriteException;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@Import(TestContainersConfiguration.class)
class MongoJsonSchemaTest {

    @Autowired
    private MongoUserSchema schema;

    @Autowired
    private MongoTemplate mongoTemplate;

    @BeforeEach
    void setup() {
        schema.recreateValidatedCollection();
    }

    @Test
    void validDocumentIsAccepted() {

        var user = new UserDocument(
                1L,
                "test_user",
                List.of(new ProfileEmb(1L, null, null, List.of(new MatchEmb("BlackList", "ads.*")), List.of())));

        mongoTemplate.insert(user, MongoUserSchema.VALIDATED);

        assertEquals(1L, mongoTemplate.getCollection(MongoUserSchema.VALIDATED).countDocuments());
    }

    @Test
    void invalidUsernameTypeIsRejected() {

        var invalid = new Document("_id", 2L).append("username", 123).append("profiles", List.of());

        assertThrows(
                MongoWriteException.class,
                () -> mongoTemplate.getCollection(MongoUserSchema.VALIDATED).insertOne(invalid));
    }

    @Test
    void invalidMatchTypeIsRejected() {

        var invalidMatch = new Document("type", "UnknownType").append("pattern", "ads.*");

        var profile = new Document("profileId", 1L)
                .append("matches", List.of(invalidMatch))
                .append("requests", List.of());

        var invalidUser =
                new Document("_id", 3L).append("username", "test_user").append("profiles", List.of(profile));

        assertThrows(
                MongoWriteException.class,
                () -> mongoTemplate.getCollection(MongoUserSchema.VALIDATED).insertOne(invalidUser));
    }

    @Test
    void missingRequiredUsernameIsRejected() {

        var invalid = new Document("_id", 4L).append("profiles", List.of());

        assertThrows(
                MongoWriteException.class,
                () -> mongoTemplate.getCollection(MongoUserSchema.VALIDATED).insertOne(invalid));
    }
}
