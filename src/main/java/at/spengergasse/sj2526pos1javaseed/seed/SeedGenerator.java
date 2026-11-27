package at.spengergasse.sj2526pos1javaseed.seed;

import at.spengergasse.sj2526pos1javaseed.seed.SeedData.SeedMatch;
import at.spengergasse.sj2526pos1javaseed.seed.SeedData.SeedProfile;
import at.spengergasse.sj2526pos1javaseed.seed.SeedData.SeedRequest;
import at.spengergasse.sj2526pos1javaseed.seed.SeedData.SeedUser;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Generates n users of test data. Fixed random seed: the same n always gives the same data,
 * so runs are repeatable and comparable.
 *
 * <p>Shape per user: 2 profiles, 3 match rules each. About half the profiles have a freezer
 * and an Edit request to that freezer; about a quarter of the others have a LockSet
 * invitation.
 */
public final class SeedGenerator {
    public static final long RANDOM_SEED = 42;
    public static final int PROFILES_PER_USER = 2;
    public static final int MATCHES_PER_PROFILE = 3;

    private static final List<String> DOMAINS = List.of(
            "youtube.com",
            "tiktok.com",
            "instagram.com",
            "reddit.com",
            "netflix.com",
            "twitch.tv",
            "facebook.com",
            "x.com",
            "twitter.com",
            "9gag.com",
            "discord.com",
            "pinterest.com",
            "snapchat.com",
            "amazon.com",
            "ebay.com",
            "steampowered.com",
            "spotify.com",
            "wikipedia.org",
            "github.com",
            "stackoverflow.com",
            "docs.oracle.com",
            "moodle.org",
            "news.ycombinator.com",
            "linkedin.com",
            "tumblr.com",
            "imgur.com",
            "roblox.com",
            "epicgames.com",
            "disneyplus.com",
            "primevideo.com");

    private static final List<String> REDIRECTS =
            List.of("https://example.org/focus", "https://example.org/study", "https://example.org/break");

    private static final List<String> REASONS = List.of(
            "need it for school",
            "only for 10 minutes",
            "work project",
            "watching a tutorial",
            "please, just this once");

    private static final String[] DECISIONS = {"Accept", "Deny", null};

    private SeedGenerator() {}

    public static List<SeedUser> generate(int n) {
        var random = new Random(RANDOM_SEED);
        var users = new ArrayList<SeedUser>(n);
        for (int i = 0; i < n; i++) {
            var profiles = new ArrayList<SeedProfile>(PROFILES_PER_USER);
            for (int p = 0; p < PROFILES_PER_USER; p++) {
                profiles.add(profile(random, i, n));
            }
            // must match the Username rule [a-z]([-_]?[a-z0-9]){2,25} and be unique
            users.add(new SeedUser("user" + i, profiles));
        }
        return users;
    }

    private static SeedProfile profile(Random random, int owner, int n) {
        var matches = new ArrayList<SeedMatch>(MATCHES_PER_PROFILE);
        for (int m = 0; m < MATCHES_PER_PROFILE; m++) {
            matches.add(match(random));
        }
        var redirect = REDIRECTS.get(random.nextInt(REDIRECTS.size()));

        Integer freezer = null;
        SeedRequest request = null;
        if (n > 1 && random.nextBoolean()) {
            freezer = otherUser(random, owner, n);
            request = new SeedRequest(
                    "Edit",
                    freezer,
                    REASONS.get(random.nextInt(REASONS.size())),
                    DECISIONS[random.nextInt(DECISIONS.length)],
                    match(random));
        } else if (n > 1 && random.nextInt(4) == 0) {
            request = new SeedRequest(
                    "LockSet", otherUser(random, owner, n), null, DECISIONS[random.nextInt(DECISIONS.length)], null);
        }
        return new SeedProfile(redirect, freezer, matches, request);
    }

    private static SeedMatch match(Random random) {
        var domain = DOMAINS.get(random.nextInt(DOMAINS.size()));
        var type = random.nextInt(5) == 0 ? "WhiteList" : "BlackList";
        return new SeedMatch(type, ".*" + domain.replace(".", "\\.") + ".*");
    }

    private static int otherUser(Random random, int owner, int n) {
        int other = random.nextInt(n - 1);
        return other >= owner ? other + 1 : other;
    }
}
