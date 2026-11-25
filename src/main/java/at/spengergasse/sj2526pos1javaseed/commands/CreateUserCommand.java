package at.spengergasse.sj2526pos1javaseed.commands;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Request body for creating a new user")
public record CreateUserCommand(
        @Schema(description = "Desired username, must be unique and non-blank", example = "alice") @NotBlank
                String username) {}
