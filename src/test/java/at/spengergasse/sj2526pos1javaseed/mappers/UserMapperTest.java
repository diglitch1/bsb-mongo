package at.spengergasse.sj2526pos1javaseed.mappers;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.Username;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = {UserMapperImpl.class})
class UserMapperTest {

    @Autowired
    private UserMapper userMapper;

    private User user;

    @BeforeEach
    void setup() {
        user = User.builder().username(new Username("lara")).build();
        ReflectionTestUtils.setField(user, "id", 1L);
    }

    @Test
    void ensureUserMappingWorksProperly() {
        var dto = userMapper.toDto(user);

        assertThat(dto).isNotNull();
        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.username()).isEqualTo("lara");
    }
}
