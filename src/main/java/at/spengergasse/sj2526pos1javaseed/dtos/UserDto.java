package at.spengergasse.sj2526pos1javaseed.dtos;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Representation of a user account")
public record UserDto(
        @Schema(description = "Unique numeric identifier", example = "1") Long id,
        @Schema(description = "Unique username", example = "alice") String username) {}
