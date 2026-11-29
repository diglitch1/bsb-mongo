package at.spengergasse.sj2526pos1javaseed.persistance.mongo.referencing;

import at.spengergasse.sj2526pos1javaseed.persistance.mongo.MatchEmb;
import at.spengergasse.sj2526pos1javaseed.seed.SeedData.SeedMatch;
import at.spengergasse.sj2526pos1javaseed.seed.SeedData.SeedUser;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

/**
 * MongoDB storage using referencing instead of embedding.
 * Does not modify PostgreSQL or the existing embedded model.
 */
@Service
@RequiredArgsConstructor
public class ReferencingMongoStore {

    private static final int CHUNK_SIZE = 1000;

    private final MongoTemplate mongo;

    /**
     * Deletes only the referencing collections.
     * Use only with disposable benchmark databases.
     */
    public void reset() {
        mongo.dropCollection(RefRequestDocument.class);
        mongo.dropCollection(RefProfileDocument.class);
        mongo.dropCollection(RefUserDocument.class);
    }

    /**
     * Writes the same generated data as the embedded MongoDB model.
     * IDs are deterministic to keep comparisons reproducible.
     */
    public void write(List<SeedUser> data) {

        var users = new ArrayList<RefUserDocument>(CHUNK_SIZE);

        for (int i = 0; i < data.size(); i++) {

            users.add(new RefUserDocument((long) i + 1, data.get(i).username()));

            if (users.size() == CHUNK_SIZE) {
                mongo.insert(users, RefUserDocument.class);
                users.clear();
            }
        }

        if (!users.isEmpty()) {
            mongo.insert(users, RefUserDocument.class);
        }

        var profiles = new ArrayList<RefProfileDocument>(CHUNK_SIZE);
        var requests = new ArrayList<RefRequestDocument>(CHUNK_SIZE);

        long profileId = 1;
        long requestId = 1;

        for (int i = 0; i < data.size(); i++) {

            for (var seedProfile : data.get(i).profiles()) {

                long currentProfileId = profileId++;

                profiles.add(new RefProfileDocument(
                        currentProfileId,
                        (long) i + 1,
                        seedProfile.redirect(),
                        seedProfile.freezerIndex() == null ? null : (long) seedProfile.freezerIndex() + 1,
                        seedProfile.matches().stream()
                                .map(ReferencingMongoStore::toMatchEmb)
                                .toList()));

                if (profiles.size() == CHUNK_SIZE) {
                    mongo.insert(profiles, RefProfileDocument.class);
                    profiles.clear();
                }

                if (seedProfile.request() != null) {

                    var r = seedProfile.request();

                    requests.add(new RefRequestDocument(
                            requestId++,
                            currentProfileId,
                            r.type(),
                            (long) i + 1,
                            (long) r.receiverIndex() + 1,
                            r.reason(),
                            r.decision(),
                            r.newState() == null ? null : toMatchEmb(r.newState()),
                            null));

                    if (requests.size() == CHUNK_SIZE) {
                        mongo.insert(requests, RefRequestDocument.class);
                        requests.clear();
                    }
                }
            }
        }

        if (!profiles.isEmpty()) {
            mongo.insert(profiles, RefProfileDocument.class);
        }

        if (!requests.isEmpty()) {
            mongo.insert(requests, RefRequestDocument.class);
        }
    }

    private static MatchEmb toMatchEmb(SeedMatch match) {
        return new MatchEmb(match.type(), match.pattern());
    }
}
