package at.spengergasse.sj2526pos1javaseed.commands;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Request body for partially updating a user's data")
public record PatchUserCommand(
        @Schema(description = "New username to set, must be non-blank", example = "alice_patched") @NotBlank
                String username) {}
