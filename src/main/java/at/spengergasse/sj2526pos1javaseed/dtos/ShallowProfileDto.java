package at.spengergasse.sj2526pos1javaseed.dtos;

import at.spengergasse.sj2526pos1javaseed.domain.Profile.ProfileId;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Shallow representation of a content-blocking profile")
public record ShallowProfileDto(
        @Schema(description = "Profile identifier") ProfileId id,
        @Schema(description = "The user who froze/locked this profile, or null if unlocked") UserDto freezer) {}
