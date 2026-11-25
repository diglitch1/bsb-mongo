package at.spengergasse.sj2526pos1javaseed.commands;

import at.spengergasse.sj2526pos1javaseed.domain.match.MatchType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Request body for creating a new content-blocking profile")
public record CreateProfileCommand(
        @Schema(description = "ID of the user who owns this profile", example = "1") Long userId,
        @Schema(description = "ID of the user who freezes/locks this profile, or null", example = "2") Long freezerId,
        @Schema(description = "Initial list of URL-matching rules") List<MatchInput> matches,
        @Schema(description = "Redirect URL when a rule matches", example = "https://example.com/blocked")
                String redirect) {

    @Schema(description = "A single URL-matching rule")
    public record MatchInput(
            @Schema(description = "Regex or glob pattern to match against URLs", example = ".*\\.ads\\..*")
                    String pattern,
            @Schema(description = "Whether this rule is a blacklist or whitelist entry") MatchType matchType) {}
}
