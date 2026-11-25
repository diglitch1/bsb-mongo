package at.spengergasse.sj2526pos1javaseed.persistance.mongo;

import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Embedded model: one document per user. Everything the extension needs (profiles, their
 * match rules and requests) is nested inside, so one read replaces the joins over
 * users, profile, profile_matches and request.
 */
@Document("users")
public record UserDocument(@Id Long id, String username, List<ProfileEmb> profiles) {}
