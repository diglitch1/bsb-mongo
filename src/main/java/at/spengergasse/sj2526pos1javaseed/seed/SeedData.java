package at.spengergasse.sj2526pos1javaseed.seed;

import java.util.List;

/**
 * Plain in-memory test data, independent of both databases. The seeder generates this once
 * and then writes the exact same data into PostgreSQL and MongoDB, so both runs are fair.
 * User references are list indexes into the generated user list.
 */
public final class SeedData {
    private SeedData() {}

    public record SeedUser(String username, List<SeedProfile> profiles) {}

    /** freezerIndex: index of the freezing user, or null if the profile is not frozen. */
    public record SeedProfile(String redirect, Integer freezerIndex, List<SeedMatch> matches, SeedRequest request) {}

    /** type: "BlackList" or "WhiteList". */
    public record SeedMatch(String type, String pattern) {}

    /**
     * type: "Edit" (owner asks the freezer to change a rule) or "LockSet" (owner invites
     * someone to become freezer). decision: "Accept", "Deny" or null (still open).
     */
    public record SeedRequest(String type, int receiverIndex, String reason, String decision, SeedMatch newState) {}
}
