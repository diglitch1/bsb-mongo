package at.spengergasse.sj2526pos1javaseed.domain.match;

import jakarta.persistence.Embeddable;
import java.util.regex.Pattern;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Embeddable
@NoArgsConstructor
@AllArgsConstructor
@Getter
public class Match {
    private Pattern pattern;
    private MatchType matchType;

    public String getPatternString() {
        return pattern != null ? pattern.pattern() : null;
    }
}
