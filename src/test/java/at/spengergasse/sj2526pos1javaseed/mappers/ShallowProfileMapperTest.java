package at.spengergasse.sj2526pos1javaseed.mappers;

import static org.assertj.core.api.Assertions.assertThat;

import at.spengergasse.sj2526pos1javaseed.domain.Profile;
import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.Username;
import at.spengergasse.sj2526pos1javaseed.dtos.ShallowProfileDto;
import at.spengergasse.sj2526pos1javaseed.dtos.UserDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = {ShallowProfileMapperImpl.class, UserMapperImpl.class})
public class ShallowProfileMapperTest {
    @Autowired
    private ShallowProfileMapper mapper;

    @Test
    void test_basic() {
        var validProfile = Profile.builder()
                .id(new Profile.ProfileId(1L))
                .freezer(User.builder().id(3L).username(new Username("test")).build())
                .build();

        ShallowProfileDto dto = mapper.toDto(validProfile);

        assertThat(dto).isNotNull();
        assertThat(dto).isEqualTo(new ShallowProfileDto(new Profile.ProfileId(1L), new UserDto(3L, "test")));
    }

    @Test
    void test_null_username() {
        var test_null_username_profile = Profile.builder()
                .id(new Profile.ProfileId(1L))
                .freezer(User.builder().id(3L).username(null).build())
                .build();

        ShallowProfileDto dto = mapper.toDto(test_null_username_profile);

        assertThat(dto).isNotNull();
        assertThat(dto).isEqualTo(new ShallowProfileDto(new Profile.ProfileId(1L), new UserDto(3L, null)));
    }

    @Test
    void test_null() {
        Profile invalidProfile = null;
        ShallowProfileDto dto = mapper.toDto(invalidProfile);

        assertThat(dto).isNull();
    }
}
