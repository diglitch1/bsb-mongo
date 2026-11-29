package at.spengergasse.sj2526pos1javaseed.benchmark;

import at.spengergasse.sj2526pos1javaseed.persistance.mongo.UserDocument;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.referencing.RefProfileDocument;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.referencing.RefRequestDocument;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.referencing.RefUserDocument;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.referencing.ReferencingMongoStore;
import at.spengergasse.sj2526pos1javaseed.seed.SeedData.SeedUser;
import at.spengergasse.sj2526pos1javaseed.seed.SeedGenerator;
import at.spengergasse.sj2526pos1javaseed.seed.Seeder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * Compares MongoDB embedding with referencing.
 *
 * WARNING: Drops the embedded users and ref_* collections.
 * Only run with temporary Testcontainers databases.
 */
@Service
public class ReferencingBenchmarkRunner {

    private static final String USERNAME_PREFIX = "user1";
    private static final String FILTER_REDIRECT = "https://benchmark.example/filtered";
    private static final String ALL_REDIRECT = "https://benchmark.example/all";

    private final MongoTemplate mongo;
    private final Seeder seeder;
    private final ReferencingMongoStore referencingStore;

    public ReferencingBenchmarkRunner(MongoTemplate mongo, Seeder seeder, ReferencingMongoStore referencingStore) {
        this.mongo = mongo;
        this.seeder = seeder;
        this.referencingStore = referencingStore;
    }

    public record Metric(
            String operation,
            double embeddedMilliseconds,
            double referencingMilliseconds,
            long embeddedItems,
            long referencingItems) {
        public String csv(int users, int iteration) {
            return String.format(
                    Locale.ROOT,
                    "%d,%d,%s,%.3f,%.3f,%d,%d",
                    users,
                    iteration,
                    operation,
                    embeddedMilliseconds,
                    referencingMilliseconds,
                    embeddedItems,
                    referencingItems);
        }
    }

    private record Timed<T>(T value, double milliseconds) {}

    private record UserDetails(long profiles, long matches, long requests) {}

    private static <T> Timed<T> timed(Supplier<T> operation) {
        long start = System.nanoTime();
        T value = operation.get();

        return new Timed<>(value, (System.nanoTime() - start) / 1_000_000.0);
    }

    public synchronized List<Metric> runSuite(int users) {

        if (users != 100 && users != 1_000 && users != 100_000) {
            throw new IllegalArgumentException("Expected 100, 1000 or 100000 users");
        }

        // Reset and generation are excluded from measured times.
        mongo.dropCollection(UserDocument.class);
        referencingStore.reset();

        List<SeedUser> data = SeedGenerator.generate(users);
        List<Metric> result = new ArrayList<>();

        // 1. WRITE
        Timed<Long> embeddedWrite = timed(() -> {
            seeder.writeMongo(data);
            return (long) users;
        });

        Timed<Long> referenceWrite = timed(() -> {
            referencingStore.write(data);
            return (long) users;
        });

        add(result, "WRITE", embeddedWrite, referenceWrite);

        long expectedProfiles = (long) users * SeedGenerator.PROFILES_PER_USER;

        long expectedRequests = data.stream()
                .flatMap(user -> user.profiles().stream())
                .filter(profile -> profile.request() != null)
                .count();

        if (mongo.count(new Query(), UserDocument.class) != users
                || mongo.count(new Query(), RefUserDocument.class) != users
                || mongo.count(new Query(), RefProfileDocument.class) != expectedProfiles
                || mongo.count(new Query(), RefRequestDocument.class) != expectedRequests) {

            throw new IllegalStateException("WRITE validation failed");
        }

        // 2. FIND without filter

        // 2. FIND without filter:
        // Read all users, profiles and requests in both models.
        Timed<ModelTotals> embeddedAll =
                timed(this::readAllEmbedded);

        Timed<ModelTotals> referenceAll =
                timed(this::readAllReferenced);

        if (!embeddedAll.value().equals(referenceAll.value())) {
            throw new IllegalStateException(
                    "FIND_ALL returned different data counts: "
                            + embeddedAll.value()
                            + " vs "
                            + referenceAll.value()
            );
        }

        result.add(new Metric(
                "FIND_ALL",
                embeddedAll.milliseconds(),
                referenceAll.milliseconds(),
                embeddedAll.value().users(),
                referenceAll.value().users()
        ));

        // 3. FIND with filter: complete data for user0
        String selectedUsername = "user0";

        Timed<UserDetails> embeddedDetails = timed(() -> embeddedDetails(selectedUsername));

        Timed<UserDetails> referenceDetails = timed(() -> referencingDetails(selectedUsername));

        if (!embeddedDetails.value().equals(referenceDetails.value())) {
            throw new IllegalStateException("FIND_FILTER returned different details");
        }

        result.add(new Metric("FIND_FILTER", embeddedDetails.milliseconds(), referenceDetails.milliseconds(), 1, 1));

        // 4. FIND with filter and projection
        Query embeddedProjection = queryPrefix(false);
        Query referenceProjection = queryPrefix(false);

        Timed<Long> embeddedProjected = timed(() -> {
            try (Stream<UserDocument> stream = mongo.stream(embeddedProjection, UserDocument.class)) {
                return stream.count();
            }
        });

        Timed<Long> referenceProjected = timed(() -> {
            try (Stream<RefUserDocument> stream = mongo.stream(referenceProjection, RefUserDocument.class)) {
                return stream.count();
            }
        });

        add(result, "FIND_FILTER_PROJECTION", embeddedProjected, referenceProjected);

        // 5. FIND with filter, projection and sorting
        Query embeddedSortedQuery = queryPrefix(true);
        Query referenceSortedQuery = queryPrefix(true);

        Timed<List<String>> embeddedSorted = timed(() -> {
            try (Stream<UserDocument> stream = mongo.stream(embeddedSortedQuery, UserDocument.class)) {
                return stream.map(UserDocument::username).toList();
            }
        });

        Timed<List<String>> referenceSorted = timed(() -> {
            try (Stream<RefUserDocument> stream = mongo.stream(referenceSortedQuery, RefUserDocument.class)) {
                return stream.map(RefUserDocument::username).toList();
            }
        });

        if (!embeddedSorted.value().equals(referenceSorted.value())) {
            throw new IllegalStateException("Sorted usernames differ");
        }

        result.add(new Metric(
                "FIND_FILTER_PROJECTION_SORT",
                embeddedSorted.milliseconds(),
                referenceSorted.milliseconds(),
                embeddedSorted.value().size(),
                referenceSorted.value().size()));

        // 6. UPDATE with filter
        Timed<Long> embeddedFilteredUpdate = timed(() -> mongo.updateMulti(
                                Query.query(Criteria.where("username").is(selectedUsername)),
                                new Update().set("profiles.$[].redirect", FILTER_REDIRECT),
                                UserDocument.class)
                        .getModifiedCount()
                * SeedGenerator.PROFILES_PER_USER);

        Timed<Long> referenceFilteredUpdate = timed(() -> mongo.updateMulti(
                        Query.query(Criteria.where("userId").is(1L)),
                        new Update().set("redirect", FILTER_REDIRECT),
                        RefProfileDocument.class)
                .getModifiedCount());

        add(result, "UPDATE_FILTER", embeddedFilteredUpdate, referenceFilteredUpdate);

        verifyRedirect(selectedUsername, FILTER_REDIRECT);

        // 7. UPDATE without filter
        Timed<Long> embeddedUpdateAll = timed(() -> mongo.updateMulti(
                                new Query(),
                                new Update().set("profiles.$[].redirect", ALL_REDIRECT),
                                UserDocument.class)
                        .getModifiedCount()
                * SeedGenerator.PROFILES_PER_USER);

        Timed<Long> referenceUpdateAll = timed(() -> mongo.updateMulti(
                        new Query(), new Update().set("redirect", ALL_REDIRECT), RefProfileDocument.class)
                .getModifiedCount());

        add(result, "UPDATE_ALL", embeddedUpdateAll, referenceUpdateAll);

        verifyRedirect(selectedUsername, ALL_REDIRECT);

        // 8. DELETE requests sent by one user
        String targetUsername = data.stream()
                .filter(user -> user.profiles().stream().anyMatch(profile -> profile.request() != null))
                .map(SeedUser::username)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No seeded requests exist"));

        long targetId = Long.parseLong(targetUsername.substring("user".length())) + 1;

        long expectedDeleted = data.stream()
                .filter(user -> user.username().equals(targetUsername))
                .flatMap(user -> user.profiles().stream())
                .filter(profile -> profile.request() != null)
                .count();

        Timed<Long> embeddedDeleted = timed(() -> mongo.updateMulti(
                        Query.query(Criteria.where("username").is(targetUsername)),
                        new Update().pull("profiles.$[].requests", new Document("sender.username", targetUsername)),
                        UserDocument.class)
                .getModifiedCount());

        Timed<Long> referenceDeleted =
                timed(() -> mongo.remove(Query.query(Criteria.where("senderId").is(targetId)), RefRequestDocument.class)
                        .getDeletedCount());

        // MongoDB's modified count for $pull counts
        // changed user documents, not individual requests.
        if (expectedDeleted == 0
                || embeddedDeleted.value() != 1L
                || referenceDeleted.value() != expectedDeleted
                || embeddedDetails(targetUsername).requests() != 0
                || mongo.count(Query.query(Criteria.where("senderId").is(targetId)), RefRequestDocument.class) != 0) {

            throw new IllegalStateException("DELETE_FILTER failed validation");
        }

        result.add(new Metric(
                "DELETE_FILTER",
                embeddedDeleted.milliseconds(),
                referenceDeleted.milliseconds(),
                expectedDeleted,
                expectedDeleted));

        return List.copyOf(result);
    }

    private record ModelTotals(
            long users,
            long profiles,
            long matches,
            long requests
    ) {}

    private ModelTotals readAllEmbedded() {
        long users = 0;
        long profiles = 0;
        long matches = 0;
        long requests = 0;

        try (Stream<UserDocument> stream =
                     mongo.stream(new Query(), UserDocument.class)) {

            var iterator = stream.iterator();

            while (iterator.hasNext()) {
                UserDocument user = iterator.next();
                users++;

                for (var profile : user.profiles()) {
                    profiles++;
                    matches += profile.matches().size();
                    requests += profile.requests().size();
                }
            }
        }

        return new ModelTotals(users, profiles, matches, requests);
    }

    private ModelTotals readAllReferenced() {
        long users = 0;
        long profiles = 0;
        long matches = 0;
        long requests = 0;

        // Read the users collection.
        try (Stream<RefUserDocument> stream =
                     mongo.stream(new Query(), RefUserDocument.class)) {

            var iterator = stream.iterator();

            while (iterator.hasNext()) {
                RefUserDocument user = iterator.next();

                if (user.username() == null) {
                    throw new IllegalStateException(
                            "Referencing user missing username"
                    );
                }

                users++;
            }
        }

        // Read the profiles collection.
        try (Stream<RefProfileDocument> stream =
                     mongo.stream(new Query(), RefProfileDocument.class)) {

            var iterator = stream.iterator();

            while (iterator.hasNext()) {
                RefProfileDocument profile = iterator.next();

                profiles++;
                matches += profile.matches().size();
            }
        }

        // Read the requests collection.
        try (Stream<RefRequestDocument> stream =
                     mongo.stream(new Query(), RefRequestDocument.class)) {

            var iterator = stream.iterator();

            while (iterator.hasNext()) {
                RefRequestDocument request = iterator.next();

                if (request.profileId() == null) {
                    throw new IllegalStateException(
                            "Request missing profile reference"
                    );
                }

                requests++;
            }
        }

        return new ModelTotals(users, profiles, matches, requests);
    }


    private Query queryPrefix(boolean sorted) {

        Query query = Query.query(Criteria.where("username").regex("^" + USERNAME_PREFIX));

        query.fields().include("username");

        if (sorted) {
            query.with(Sort.by(Sort.Direction.ASC, "username"));
        }

        return query;
    }

    private UserDetails embeddedDetails(String username) {

        UserDocument doc = mongo.findOne(Query.query(Criteria.where("username").is(username)), UserDocument.class);

        if (doc == null) {
            throw new IllegalStateException("Embedded user not found: " + username);
        }

        long matches = doc.profiles().stream()
                .mapToLong(profile -> profile.matches().size())
                .sum();

        long requests = doc.profiles().stream()
                .mapToLong(profile -> profile.requests().size())
                .sum();

        return new UserDetails(doc.profiles().size(), matches, requests);
    }

    private UserDetails referencingDetails(String username) {

        RefUserDocument user =
                mongo.findOne(Query.query(Criteria.where("username").is(username)), RefUserDocument.class);

        if (user == null) {
            throw new IllegalStateException("Referencing user not found: " + username);
        }

        List<RefProfileDocument> profiles =
                mongo.find(Query.query(Criteria.where("userId").is(user.id())), RefProfileDocument.class);

        long matches =
                profiles.stream().mapToLong(profile -> profile.matches().size()).sum();

        List<Long> profileIds = profiles.stream().map(RefProfileDocument::id).toList();

        long requests = profileIds.isEmpty()
                ? 0
                : mongo.find(Query.query(Criteria.where("profileId").in(profileIds)), RefRequestDocument.class)
                        .size();

        return new UserDetails(profiles.size(), matches, requests);
    }

    private void verifyRedirect(String username, String expected) {

        UserDocument embedded =
                mongo.findOne(Query.query(Criteria.where("username").is(username)), UserDocument.class);

        RefUserDocument user =
                mongo.findOne(Query.query(Criteria.where("username").is(username)), RefUserDocument.class);

        if (embedded == null || user == null) {
            throw new IllegalStateException("User not found");
        }

        List<RefProfileDocument> profiles =
                mongo.find(Query.query(Criteria.where("userId").is(user.id())), RefProfileDocument.class);

        if (embedded.profiles().size() != SeedGenerator.PROFILES_PER_USER
                || profiles.size() != embedded.profiles().size()
                || embedded.profiles().stream().anyMatch(profile -> !expected.equals(profile.redirect()))
                || profiles.stream().anyMatch(profile -> !expected.equals(profile.redirect()))) {

            throw new IllegalStateException("UPDATE verification failed for " + username);
        }
    }

    private static void add(List<Metric> result, String operation, Timed<Long> embedded, Timed<Long> referencing) {

        if (!embedded.value().equals(referencing.value())) {
            throw new IllegalStateException(
                    operation + " counts differ: " + embedded.value() + " vs " + referencing.value());
        }

        result.add(new Metric(
                operation, embedded.milliseconds(), referencing.milliseconds(), embedded.value(), referencing.value()));
    }
}
