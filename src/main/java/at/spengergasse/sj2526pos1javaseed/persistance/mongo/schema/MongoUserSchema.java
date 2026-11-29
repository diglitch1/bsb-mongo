package at.spengergasse.sj2526pos1javaseed.persistance.mongo.schema;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MongoUserSchema {

    public static final String VALIDATED = "users_validated";
    public static final String UNVALIDATED = "users_unvalidated";

    private final MongoTemplate mongoTemplate;

    public void recreateValidatedCollection() {
        mongoTemplate.dropCollection(VALIDATED);

        mongoTemplate
                .getDb()
                .runCommand(new Document("create", VALIDATED)
                        .append("validator", new Document("$jsonSchema", buildSchema()))
                        .append("validationLevel", "strict")
                        .append("validationAction", "error"));
    }

    public void recreateUnvalidatedCollection() {
        mongoTemplate.dropCollection(UNVALIDATED);
        mongoTemplate.createCollection(UNVALIDATED);
    }

    private static Document buildSchema() {

        // Extended reference: freezer, sender, receiver
        Document userRef = object(
                List.of("userId", "username"),
                new Document("userId", type("long")).append("username", nonEmptyString()));

        // Embedded match rule
        Document match = object(
                List.of("type", "pattern"),
                new Document("type", type("string").append("enum", List.of("BlackList", "WhiteList")))
                        .append("pattern", type("string")));

        // Embedded request
        Document request = object(
                List.of("requestId", "type", "sender", "receiver"),
                new Document("requestId", type("long"))
                        .append("type", type("string").append("enum", List.of("Edit", "Unlock", "LockSet")))
                        .append("sender", userRef)
                        .append("receiver", userRef)
                        .append("reason", nullable(type("string")))
                        .append("decision", nullable(type("string").append("enum", List.of("Accept", "Deny"))))
                        .append("newState", nullable(match))
                        .append("url", nullable(type("string"))));

        // Embedded profile
        Document profile = object(
                List.of("profileId", "matches", "requests"),
                new Document("profileId", type("long"))
                        .append("redirect", nullable(type("string")))
                        .append("freezer", nullable(userRef))
                        .append("matches", arrayOf(match))
                        .append("requests", arrayOf(request)));

        // Main user document
        return object(
                List.of("_id", "username", "profiles"),
                new Document("_id", type("long"))
                        .append("username", nonEmptyString())
                        .append("profiles", arrayOf(profile)));
    }

    private static Document type(String bsonType) {
        return new Document("bsonType", bsonType);
    }

    private static Document nonEmptyString() {
        return type("string").append("minLength", 1);
    }

    private static Document arrayOf(Document itemSchema) {
        return type("array").append("items", itemSchema);
    }

    private static Document object(List<String> required, Document properties) {
        return type("object").append("required", required).append("properties", properties);
    }

    private static Document nullable(Document schema) {
        return new Document("anyOf", List.of(schema, type("null")));
    }
}
