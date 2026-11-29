package at.spengergasse.sj2526pos1javaseed.persistance.mongo.referencing;

import at.spengergasse.sj2526pos1javaseed.persistance.mongo.MatchEmb;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Profiles are stored separately and reference their owner.
 * The match rules remain embedded value objects.
 */
@Document("ref_profiles")
public record RefProfileDocument(@Id Long id, Long userId, String redirect, Long freezerId, List<MatchEmb> matches) {}
