package at.spengergasse.sj2526pos1javaseed.commands;

import at.spengergasse.sj2526pos1javaseed.domain.match.MatchType;
import java.util.List;

public record UpdateProfileCommand(Long profileId, Long actorId, List<MatchInput> matches, String redirect) {
    public record MatchInput(String pattern, MatchType matchType) {}
}
