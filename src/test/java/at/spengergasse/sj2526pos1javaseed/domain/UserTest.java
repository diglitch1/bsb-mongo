package at.spengergasse.sj2526pos1javaseed.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import at.spengergasse.sj2526pos1javaseed.TestContainersConfiguration;
import at.spengergasse.sj2526pos1javaseed.persistance.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.InvalidDataAccessApiUsageException;

@DataJpaTest
@Import(TestContainersConfiguration.class)
class UserTest {
    @Autowired
    UserRepository users;

    @Test
    void can_create() {
        User.builder().username(new Username("max")).build();
    }

    @Test
    void can_save() {
        var user = User.builder().username(new Username("ben")).build();
        var saved = users.save(user);

        assertEquals(user, saved);
    }

    @Test
    void can_save_with_profiles() {
        var user1 = User.builder().username(new Username("max")).build();
        var user2 = User.builder().username(new Username("ben")).build();

        var testProfile = Profile.builder().user(user1).freezer(user2).build();
        user1.getProfiles().add(testProfile);

        // Make sure user2 isn't saved
        // (Users should never be created implicitly)
        assertThrows(InvalidDataAccessApiUsageException.class, () -> {
            users.save(user1);
            users.flush();
        });

        users.save(user1);
        users.save(user2);
        users.flush();

        assertEquals(user2, users.findByUsername(new Username("ben")));

        users.delete(user1);

        // Ensure user2 doesn't have the freezer anymore
        assert users.findByUsername(new Username("ben")).getFreezes().isEmpty();
    }
}
