package at.spengergasse.sj2526pos1javaseed.domain;

import at.spengergasse.sj2526pos1javaseed.domain.match.Match;
import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.Singular;

@Builder
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Profile {
    @EmbeddedId
    ProfileId id;

    @ManyToOne
    @JoinColumn(name = "user_id", foreignKey = @ForeignKey(name = "FKProfileUser"))
    User user;

    @Singular
    @ElementCollection
    @CollectionTable(
            name = "profile_matches",
            joinColumns = @JoinColumn(name = "profile_id", foreignKey = @ForeignKey(name = "FKProfileMatchesProfile")))
    List<Match> matches;

    @ManyToOne
    @JoinColumn(name = "freezer_id", foreignKey = @ForeignKey(name = "FKProfileFreezer"))
    User freezer;

    String redirect;

    // JsonValue: this makes the controller return `{id: <id>}` instead of `{id: {id: <id>}}`
    public record ProfileId(@GeneratedValue @JsonValue Long id) {}
}
