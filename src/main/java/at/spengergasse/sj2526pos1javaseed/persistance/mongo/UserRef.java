package at.spengergasse.sj2526pos1javaseed.persistance.mongo;

/**
 * Replaces the foreign keys freezer_id, sender_id and receiver_id. Keeps a copy of the
 * username so the frontend can show names without a second query (extended reference).
 */
public record UserRef(Long userId, String username) {}
