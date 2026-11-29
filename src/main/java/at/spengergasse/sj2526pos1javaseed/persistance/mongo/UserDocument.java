package at.spengergasse.sj2526pos1javaseed.persistance.mongo;

import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Embedded model: one document per user.
 * Profiles, matches and requests are stored inside the user document.
 */
@Document("users")
public record UserDocument(@Id Long id, String username, List<ProfileEmb> profiles) {}
