package at.spengergasse.sj2526pos1javaseed.mappers;

import at.spengergasse.sj2526pos1javaseed.domain.Profile;
import at.spengergasse.sj2526pos1javaseed.dtos.ShallowProfileDto;
import org.mapstruct.Mapper;

@Mapper(
        componentModel = "spring",
        uses = {UserMapper.class})
public interface ShallowProfileMapper {
    // TODO: add Profile name to domain model (DB)
    ShallowProfileDto toDto(Profile profile);
}
