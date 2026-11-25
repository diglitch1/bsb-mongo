package at.spengergasse.sj2526pos1javaseed.commands;

import at.spengergasse.sj2526pos1javaseed.domain.match.MatchType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateEditRequestCommand(
        @NotNull Long senderId,
        @NotNull Long profileId,
        @NotBlank String pattern,
        @NotNull MatchType matchType,
        @NotBlank String reason) {}
