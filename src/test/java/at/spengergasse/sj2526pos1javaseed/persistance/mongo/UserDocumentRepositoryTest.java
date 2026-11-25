package at.spengergasse.sj2526pos1javaseed.persistance.mongo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataMongoTest
@Testcontainers
class UserDocumentRepositoryTest {
    @Container
    @ServiceConnection
    static MongoDBContainer mongo = new MongoDBContainer("mongo:8");

    @Autowired
    UserDocumentRepository repository;

    @Test
    void savesAndLoadsWholeUserWithEmbeddedProfiles() {
        var owner = new UserRef(1L, "divi");
        var freezer = new UserRef(2L, "denisa");
        var request = new RequestEmb(
                10L,
                "Edit",
                owner,
                freezer,
                "need youtube for school",
                null,
                new MatchEmb("WhiteList", ".*youtube\\.com/watch.*"),
                null);
        var profile = new ProfileEmb(
                5L,
                "https://example.org/focus",
                freezer,
                List.of(new MatchEmb("BlackList", ".*youtube\\.com.*")),
                List.of(request));

        repository.save(new UserDocument(1L, "divi", List.of(profile)));

        var loaded = repository.findById(1L).orElseThrow();
        assertThat(loaded.profiles()).hasSize(1);
        assertThat(loaded.profiles().getFirst().freezer().username()).isEqualTo("denisa");
        assertThat(loaded.profiles().getFirst().matches().getFirst().type()).isEqualTo("BlackList");
        assertThat(loaded.profiles().getFirst().requests().getFirst().newState().pattern())
                .isEqualTo(".*youtube\\.com/watch.*");
    }
}
