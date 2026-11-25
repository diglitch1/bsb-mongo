package at.spengergasse.sj2526pos1javaseed.mappers;

import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.Username;
import at.spengergasse.sj2526pos1javaseed.dtos.UserDto;
import java.util.List;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface UserMapper {

    UserDto toDto(User user);

    List<UserDto> toDtos(List<User> users);

    default String map(Username username) {
        if (username == null) {
            return null;
        }
        return username.username();
    }
}
