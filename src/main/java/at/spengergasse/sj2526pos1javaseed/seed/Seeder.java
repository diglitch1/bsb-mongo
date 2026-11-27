package at.spengergasse.sj2526pos1javaseed.seed;

import at.spengergasse.sj2526pos1javaseed.domain.Profile;
import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.Username;
import at.spengergasse.sj2526pos1javaseed.domain.match.Match;
import at.spengergasse.sj2526pos1javaseed.domain.match.MatchType;
import at.spengergasse.sj2526pos1javaseed.domain.request.EditRequest;
import at.spengergasse.sj2526pos1javaseed.domain.request.LockSetRequest;
import at.spengergasse.sj2526pos1javaseed.domain.request.Request;
import at.spengergasse.sj2526pos1javaseed.domain.response.ResponseDecision;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.MatchEmb;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.ProfileEmb;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.RequestEmb;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.UserDocument;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.UserRef;
import at.spengergasse.sj2526pos1javaseed.seed.SeedData.SeedMatch;
import at.spengergasse.sj2526pos1javaseed.seed.SeedData.SeedRequest;
import at.spengergasse.sj2526pos1javaseed.seed.SeedData.SeedUser;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes generated test data into both databases.
 *
 * <p>Usage (e.g. from the benchmark runner): {@code var data = SeedGenerator.generate(n);}
 * then time {@link #writeSql} and {@link #writeMongo} separately. {@link #reset} empties both.
 */
@Service
@RequiredArgsConstructor
public class Seeder {
    /** Rows per flush. Matches hibernate.jdbc.batch_size in application.properties. */
    static final int SQL_CHUNK = 500;
    /** Documents per insertMany call. */
    static final int MONGO_CHUNK = 1000;

    private final EntityManager entityManager;
    private final JdbcTemplate jdbcTemplate;
    private final MongoTemplate mongoTemplate;

    /** Empties both databases. TRUNCATE instead of deleteAll: deleteAll loads and deletes row by row. */
    @Transactional
    public void reset() {
        jdbcTemplate.execute("TRUNCATE request, profile_matches, profile, users CASCADE");
        mongoTemplate.dropCollection(UserDocument.class);
    }

    /** Convenience: generate n users and write them into both databases. */
    @Transactional
    public void seed(int n) {
        var data = SeedGenerator.generate(n);
        writeSql(data);
        writeMongo(data);
    }

    /**
     * Relational write through JPA (the OR mapper): users first, then profiles (with their
     * match rules), then requests, because profiles and requests reference users by FK.
     * flush() + clear() every chunk sends a JDBC batch and keeps memory flat at 100k users.
     */
    @Transactional
    public void writeSql(List<SeedUser> data) {
        var users = new ArrayList<User>(data.size());
        for (var seedUser : data) {
            var user =
                    User.builder().username(new Username(seedUser.username())).build();
            entityManager.persist(user);
            users.add(user);
            flushEvery(users.size());
        }

        int written = 0;
        for (int i = 0; i < data.size(); i++) {
            for (var seedProfile : data.get(i).profiles()) {
                var profile = Profile.builder()
                        .user(users.get(i))
                        .freezer(seedProfile.freezerIndex() == null ? null : users.get(seedProfile.freezerIndex()))
                        .matches(seedProfile.matches().stream()
                                .map(Seeder::toMatch)
                                .toList())
                        .redirect(seedProfile.redirect())
                        .build();
                entityManager.persist(profile);
                flushEvery(++written);

                if (seedProfile.request() != null) {
                    entityManager.persist(toRequest(seedProfile.request(), users.get(i), users, profile));
                    flushEvery(++written);
                }
            }
        }
        entityManager.flush();
        entityManager.clear();
    }

    /**
     * Document write: one UserDocument per user with everything embedded, inserted with
     * insertMany in chunks (one network round trip per chunk instead of per document).
     */
    public void writeMongo(List<SeedUser> data) {
        var chunk = new ArrayList<UserDocument>(MONGO_CHUNK);
        long profileId = 1;
        long requestId = 1;
        for (int i = 0; i < data.size(); i++) {
            var seedUser = data.get(i);
            var profiles = new ArrayList<ProfileEmb>(seedUser.profiles().size());
            for (var seedProfile : seedUser.profiles()) {
                var freezer = seedProfile.freezerIndex() == null ? null : ref(data, seedProfile.freezerIndex());
                var requests = new ArrayList<RequestEmb>(1);
                if (seedProfile.request() != null) {
                    var r = seedProfile.request();
                    requests.add(new RequestEmb(
                            requestId++,
                            r.type(),
                            ref(data, i),
                            ref(data, r.receiverIndex()),
                            r.reason(),
                            r.decision(),
                            r.newState() == null ? null : toMatchEmb(r.newState()),
                            null));
                }
                profiles.add(new ProfileEmb(
                        profileId++,
                        seedProfile.redirect(),
                        freezer,
                        seedProfile.matches().stream().map(Seeder::toMatchEmb).toList(),
                        requests));
            }
            chunk.add(new UserDocument((long) i + 1, seedUser.username(), profiles));
            if (chunk.size() == MONGO_CHUNK) {
                mongoTemplate.insert(chunk, UserDocument.class);
                chunk.clear();
            }
        }
        if (!chunk.isEmpty()) {
            mongoTemplate.insert(chunk, UserDocument.class);
        }
    }

    private void flushEvery(int count) {
        if (count % SQL_CHUNK == 0) {
            entityManager.flush();
            entityManager.clear();
        }
    }

    private static UserRef ref(List<SeedUser> data, int index) {
        return new UserRef((long) index + 1, data.get(index).username());
    }

    private static Match toMatch(SeedMatch m) {
        return new Match(Pattern.compile(m.pattern()), MatchType.valueOf(m.type()));
    }

    private static MatchEmb toMatchEmb(SeedMatch m) {
        return new MatchEmb(m.type(), m.pattern());
    }

    private static Request toRequest(SeedRequest r, User sender, List<User> users, Profile profile) {
        Request request;
        if (r.type().equals("Edit")) {
            var edit = new EditRequest();
            edit.setNewState(toMatch(r.newState()));
            request = edit;
        } else {
            request = new LockSetRequest();
        }
        request.setSender(sender);
        request.setReceiver(users.get(r.receiverIndex()));
        request.setProfile(profile);
        request.setReason(r.reason());
        request.setDecision(r.decision() == null ? null : ResponseDecision.valueOf(r.decision()));
        return request;
    }
}
