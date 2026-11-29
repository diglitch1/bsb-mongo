package at.spengergasse.sj2526pos1javaseed.persistance.mongo.referencing;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Referencing model: each user is stored separately.
 * Profiles are linked through their userId.
 */
@Document("ref_users")
public record RefUserDocument(@Id Long id, String username) {}
