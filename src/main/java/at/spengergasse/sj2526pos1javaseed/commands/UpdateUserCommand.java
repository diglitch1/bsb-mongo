package at.spengergasse.sj2526pos1javaseed.commands;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Request body for fully replacing a user's data")
public record UpdateUserCommand(
        @Schema(description = "New username, must be unique and non-blank", example = "alice_updated") @NotBlank
                String username) {}
