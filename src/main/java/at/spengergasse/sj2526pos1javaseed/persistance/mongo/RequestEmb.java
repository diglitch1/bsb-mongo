package at.spengergasse.sj2526pos1javaseed.persistance.mongo;

/**
 * Replaces table request (single-table inheritance with dtype). type is Edit, Unlock or
 * LockSet; only the fields of that type are set: newState for Edit, url for Unlock.
 * decision is Accept, Deny or null (open).
 */
public record RequestEmb(
        Long requestId,
        String type,
        UserRef sender,
        UserRef receiver,
        String reason,
        String decision,
        MatchEmb newState,
        String url) {}
