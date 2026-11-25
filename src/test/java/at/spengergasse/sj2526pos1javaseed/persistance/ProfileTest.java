package at.spengergasse.sj2526pos1javaseed.persistance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import at.spengergasse.sj2526pos1javaseed.TestContainersConfiguration;
import at.spengergasse.sj2526pos1javaseed.domain.Profile;
import at.spengergasse.sj2526pos1javaseed.domain.match.Match;
import at.spengergasse.sj2526pos1javaseed.domain.match.MatchType;
import at.spengergasse.sj2526pos1javaseed.persistance.repositories.ProfileRepository;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(TestContainersConfiguration.class)
class ProfileTest {
    @Autowired
    ProfileRepository profiles;

    @Test
    void can_save() {
        var profile = Profile.builder()
                .match(new Match(Pattern.compile("tiktok.com"), MatchType.BlackList))
                .redirect("google.com")
                .build();

        assertEquals(profile, profiles.save(profile));
    }
}
