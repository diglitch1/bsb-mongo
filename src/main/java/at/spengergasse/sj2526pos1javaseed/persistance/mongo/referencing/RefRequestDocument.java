package at.spengergasse.sj2526pos1javaseed.persistance.mongo.referencing;

import at.spengergasse.sj2526pos1javaseed.persistance.mongo.MatchEmb;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Requests are stored separately.
 * They reference their profile, sender, and receiver by ID.
 */
@Document("ref_requests")
public record RefRequestDocument(
        @Id Long id,
        Long profileId,
        String type,
        Long senderId,
        Long receiverId,
        String reason,
        String decision,
        MatchEmb newState,
        String url) {}
