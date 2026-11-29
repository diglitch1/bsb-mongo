package at.spengergasse.sj2526pos1javaseed.benchmark;

import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.UserDocument;
import at.spengergasse.sj2526pos1javaseed.seed.SeedData.SeedUser;
import at.spengergasse.sj2526pos1javaseed.seed.SeedGenerator;
import at.spengergasse.sj2526pos1javaseed.seed.Seeder;
import jakarta.persistence.EntityManager;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Compares CRUD operations on the project's JPA/PostgreSQL and embedded MongoDB models.
 *
 * WARNING: Seeder.reset() truncates SQL tables and DROPS MongoDB's users collection.
 * Only call from tests using temporary Testcontainers databases, or explicitly
 * disposable benchmark databases. Never run this against important data.
 *
 * A run generates one deterministic data set, writes it to both databases,
 * and performs the same logical operations in each one. The database timing
 * excludes data generation, reset, and result validation.
 */
@Service
public class BenchmarkRunner {
    private static final String USERNAME_PREFIX = "user1";
    private static final String FILTER_REDIRECT = "https://benchmark.example/filtered";
    private static final String ALL_REDIRECT = "https://benchmark.example/all";

    private final Seeder seeder;
    private final EntityManager em;
    private final MongoTemplate mongo;
    private final TransactionTemplate transactions;

    public BenchmarkRunner(
            Seeder seeder, EntityManager em, MongoTemplate mongo, PlatformTransactionManager transactionManager) {
        this.seeder = seeder;
        this.em = em;
        this.mongo = mongo;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    public record WriteResult(int users, double sqlMilliseconds, double mongoMilliseconds) {}

    /** Items are logical user/profile/request counts, not raw database row counts. */
    public record Metric(
            String operation, double sqlMilliseconds, double mongoMilliseconds, long sqlItems, long mongoItems) {
        public String csv(int users, int iteration) {
            return String.format(
                    Locale.ROOT,
                    "%d,%d,%s,%.3f,%.3f,%d,%d",
                    users,
                    iteration,
                    operation,
                    sqlMilliseconds,
                    mongoMilliseconds,
                    sqlItems,
                    mongoItems);
        }
    }

    private record Timed<T>(T value, double milliseconds) {}

    private record UserDetails(long profiles, long matches, long requests) {}

    private static <T> Timed<T> timed(Supplier<T> operation) {
        long start = System.nanoTime();
        T result = operation.get();
        return new Timed<>(result, (System.nanoTime() - start) / 1_000_000.0);
    }

    private static void validateSize(int users) {
        if (users != 100 && users != 1_000 && users != 100_000) {
            throw new IllegalArgumentException("Expected 100, 1000 or 100000 users");
        }
    }

    /** Compatible with your existing BenchmarkRunnerTest (the first write-only test). */
    public synchronized WriteResult measureWrites(int users) {
        validateSize(users);
        seeder.reset();
        List<SeedUser> data = SeedGenerator.generate(users);

        Timed<Integer> sql = timed(() -> {
            seeder.writeSql(data);
            return users;
        });
        Timed<Integer> mongoResult = timed(() -> {
            seeder.writeMongo(data);
            return users;
        });
        return new WriteResult(users, sql.milliseconds(), mongoResult.milliseconds());
    }

    /** Eight compulsory operations, in order: write; four finds; two updates; delete. */
    public synchronized List<Metric> runCrudSuite(int users) {
        validateSize(users);
        seeder.reset();
        List<SeedUser> data = SeedGenerator.generate(users);
        List<Metric> result = new ArrayList<>();

        // 1. WRITE: Both databases receive the exact same generated data.
        Timed<Long> sqlWrite = timed(() -> {
            seeder.writeSql(data);
            return (long) users;
        });
        Timed<Long> mongoWrite = timed(() -> {
            seeder.writeMongo(data);
            return (long) users;
        });
        add(result, "WRITE", sqlWrite, mongoWrite);
        // Verify inserts after timing, instead of trusting the requested input size.
        long sqlUserCount = inSqlTransaction(
                () -> em.createQuery("select count(u) from User u", Long.class).getSingleResult());
        long mongoUserCount = mongo.count(new Query(), UserDocument.class);
        if (sqlUserCount != users || mongoUserCount != users) {
            throw new IllegalStateException("WRITE verification failed: SQL=" + sqlUserCount + ", Mongo="
                    + mongoUserCount + ", expected=" + users);
        }

        // 2. FIND without filter.
        // SQL loads user rows; Mongo loads entire embedded user documents.
        // That difference in retrieved data size must be noted in the report.
        Timed<Long> sqlAll = timed(() -> inSqlTransaction(() -> {
            long count = 0;
            try (Stream<User> stream =
                    em.createQuery("select u from User u", User.class).getResultStream()) {
                var iterator = stream.iterator();
                while (iterator.hasNext()) {
                    User user = iterator.next();
                    if (user.getUsername() == null) {
                        throw new IllegalStateException("Null SQL username");
                    }
                    count++;
                }
            }
            return count;
        }));
        Timed<Long> mongoAll = timed(() -> {
            long count = 0;
            try (Stream<UserDocument> stream = mongo.stream(new Query(), UserDocument.class)) {
                var iterator = stream.iterator();
                while (iterator.hasNext()) {
                    UserDocument user = iterator.next();
                    if (user.username() == null) {
                        throw new IllegalStateException("Null MongoDB username");
                    }
                    count++;
                }
            }
            return count;
        });
        add(result, "FIND_ALL", sqlAll, mongoAll);

        // 3. FIND with filter: complete data belonging to user0.
        String selectedUsername = "user0";
        Timed<UserDetails> sqlFiltered = timed(() -> sqlUserDetails(selectedUsername));
        Timed<UserDetails> mongoFiltered = timed(() -> mongoUserDetails(selectedUsername));
        if (!sqlFiltered.value().equals(mongoFiltered.value())) {
            throw new IllegalStateException("FIND_FILTER returned different data: SQL=" + sqlFiltered.value()
                    + ", Mongo=" + mongoFiltered.value());
        }
        result.add(new Metric("FIND_FILTER", sqlFiltered.milliseconds(), mongoFiltered.milliseconds(), 1, 1));

        // 4. FIND with filter + projection: usernames starting with "user1".
        Timed<Long> sqlProjected = timed(() -> inSqlTransaction(() -> {
            try (Stream<String> names = em.createQuery(
                            "select u.username.username from User u " + "where u.username.username like :prefix",
                            String.class)
                    .setParameter("prefix", USERNAME_PREFIX + "%")
                    .getResultStream()) {
                return names.count();
            }
        }));
        Query projection = Query.query(Criteria.where("username").regex("^" + USERNAME_PREFIX));
        projection.fields().include("username");
        Timed<Long> mongoProjected = timed(() -> {
            try (Stream<UserDocument> stream = mongo.stream(projection, UserDocument.class)) {
                return stream.count();
            }
        });
        add(result, "FIND_FILTER_PROJECTION", sqlProjected, mongoProjected);

        // 5. FIND with filter + projection + sorting (ascending usernames).
        Timed<List<String>> sqlSorted = timed(() -> inSqlTransaction(() -> em.createQuery(
                        "select u.username.username from User u "
                                + "where u.username.username like :prefix "
                                + "order by u.username.username asc",
                        String.class)
                .setParameter("prefix", USERNAME_PREFIX + "%")
                .getResultList()));
        Query sorted = Query.query(Criteria.where("username").regex("^" + USERNAME_PREFIX));
        sorted.fields().include("username");
        sorted.with(Sort.by(Sort.Direction.ASC, "username"));
        Timed<List<String>> mongoSorted = timed(() -> {
            try (Stream<UserDocument> stream = mongo.stream(sorted, UserDocument.class)) {
                return stream.map(UserDocument::username).toList();
            }
        });
        if (!sqlSorted.value().equals(mongoSorted.value())) {
            throw new IllegalStateException("Sorted projected usernames differ between SQL and MongoDB");
        }
        result.add(new Metric(
                "FIND_FILTER_PROJECTION_SORT",
                sqlSorted.milliseconds(),
                mongoSorted.milliseconds(),
                sqlSorted.value().size(),
                mongoSorted.value().size()));

        // 6. UPDATE with filter: change both redirects in user0's profiles.
        Timed<Long> sqlFilteredUpdate =
                timed(() -> inSqlTransaction(() -> (long) em.createQuery("update Profile p set p.redirect = :redirect "
                                + "where p.user.id in "
                                + "(select u.id from User u where u.username.username = :username)")
                        .setParameter("redirect", FILTER_REDIRECT)
                        .setParameter("username", selectedUsername)
                        .executeUpdate()));
        Timed<Long> mongoFilteredUpdate = timed(() -> mongo.updateMulti(
                                Query.query(Criteria.where("username").is(selectedUsername)),
                                new Update().set("profiles.$[].redirect", FILTER_REDIRECT),
                                UserDocument.class)
                        .getModifiedCount()
                * SeedGenerator.PROFILES_PER_USER);
        add(result, "UPDATE_FILTER", sqlFilteredUpdate, mongoFilteredUpdate);
        verifyRedirect(selectedUsername, FILTER_REDIRECT);

        // 7. UPDATE without filter: change redirects in every profile.
        Timed<Long> sqlUpdateAll =
                timed(() -> inSqlTransaction(() -> (long) em.createQuery("update Profile p set p.redirect = :redirect")
                        .setParameter("redirect", ALL_REDIRECT)
                        .executeUpdate()));
        Timed<Long> mongoUpdateAll = timed(() -> mongo.updateMulti(
                                new Query(),
                                new Update().set("profiles.$[].redirect", ALL_REDIRECT),
                                UserDocument.class)
                        .getModifiedCount()
                * SeedGenerator.PROFILES_PER_USER);
        add(result, "UPDATE_ALL", sqlUpdateAll, mongoUpdateAll);
        verifyRedirect(selectedUsername, ALL_REDIRECT);

        // 8. DELETE with filter: remove requests SENT by one specific user.
        // SQL deletes rows from the request table; MongoDB uses $pull to delete
        // matching embedded requests from that user's profiles.
        String targetUsername = findUserWithRequests(data);
        long expectedRequests = data.stream()
                .filter(u -> u.username().equals(targetUsername))
                .flatMap(u -> u.profiles().stream())
                .filter(p -> p.request() != null)
                .count();
        Timed<Long> sqlDeleted =
                timed(() -> inSqlTransaction(() -> (long) em.createQuery("delete from Request r where r.sender.id in "
                                + "(select u.id from User u where u.username.username = :username)")
                        .setParameter("username", targetUsername)
                        .executeUpdate()));
        Timed<Long> mongoDeleted = timed(() -> mongo.updateMulti(
                        Query.query(Criteria.where("username").is(targetUsername)),
                        new Update().pull("profiles.$[].requests", new Document("sender.username", targetUsername)),
                        UserDocument.class)
                .getModifiedCount());

        // MongoDB reports modified user DOCUMENTS, not removed embedded requests.
        // Validate the actual number removed outside the stopwatch.
        long sqlRemaining = inSqlTransaction(() -> em.createQuery(
                        "select count(r) from Request r where r.sender.id in "
                                + "(select u.id from User u where u.username.username = :username)",
                        Long.class)
                .setParameter("username", targetUsername)
                .getSingleResult());
        long mongoRemaining = mongoUserDetails(targetUsername).requests();
        if (expectedRequests == 0
                || !sqlDeleted.value().equals(expectedRequests)
                || mongoDeleted.value() != 1L
                || sqlRemaining != 0L
                || mongoRemaining != 0L) {
            throw new IllegalStateException("DELETE_FILTER failed: expected " + expectedRequests
                    + " requests; SQL deleted " + sqlDeleted.value()
                    + ", Mongo changed docs " + mongoDeleted.value()
                    + ", remaining SQL/Mongo " + sqlRemaining + "/" + mongoRemaining);
        }
        result.add(new Metric(
                "DELETE_FILTER",
                sqlDeleted.milliseconds(),
                mongoDeleted.milliseconds(),
                expectedRequests,
                expectedRequests));

        return List.copyOf(result);
    }

    /** Result validation is intentionally not part of the measured duration. */
    private void verifyRedirect(String username, String expected) {
        List<String> sqlValues = inSqlTransaction(() -> em.createQuery(
                        "select p.redirect from Profile p where p.user.id in "
                                + "(select u.id from User u where u.username.username = :username)",
                        String.class)
                .setParameter("username", username)
                .getResultList());
        UserDocument doc = mongo.findOne(Query.query(Criteria.where("username").is(username)), UserDocument.class);
        if (doc == null
                || sqlValues.size() != SeedGenerator.PROFILES_PER_USER
                || doc.profiles().size() != sqlValues.size()
                || sqlValues.stream().anyMatch(value -> !expected.equals(value))
                || doc.profiles().stream().anyMatch(p -> !expected.equals(p.redirect()))) {
            throw new IllegalStateException("Update verification failed for " + username);
        }
    }

    private UserDetails sqlUserDetails(String username) {
        return inSqlTransaction(() -> {
            User user = em.createQuery("select u from User u where u.username.username = :username", User.class)
                    .setParameter("username", username)
                    .getSingleResult();
            long profiles = 0;
            long matches = 0;
            for (var profile : user.getProfiles()) {
                profiles++;
                matches += profile.getMatches().size();
            }
            long requests = em.createQuery("select count(r) from Request r where r.sender.id = :id", Long.class)
                    .setParameter("id", user.getId())
                    .getSingleResult();
            return new UserDetails(profiles, matches, requests);
        });
    }

    private UserDetails mongoUserDetails(String username) {
        UserDocument doc = mongo.findOne(Query.query(Criteria.where("username").is(username)), UserDocument.class);
        if (doc == null) throw new IllegalStateException("Missing MongoDB user " + username);
        long matches = 0;
        long requests = 0;
        for (var profile : doc.profiles()) {
            matches += profile.matches().size();
            requests += profile.requests().size();
        }
        return new UserDetails(doc.profiles().size(), matches, requests);
    }

    private static String findUserWithRequests(List<SeedUser> data) {
        return data.stream()
                .filter(user -> user.profiles().stream().anyMatch(p -> p.request() != null))
                .map(SeedUser::username)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No seeded requests exist"));
    }

    private <T> T inSqlTransaction(Supplier<T> action) {
        T value = transactions.execute(status -> action.get());
        if (value == null) throw new IllegalStateException("SQL transaction returned null");
        return value;
    }

    private static void add(List<Metric> metrics, String operation, Timed<Long> sql, Timed<Long> mongo) {
        if (!sql.value().equals(mongo.value())) {
            throw new IllegalStateException(
                    operation + " counts differ: SQL=" + sql.value() + " Mongo=" + mongo.value());
        }
        metrics.add(new Metric(operation, sql.milliseconds(), mongo.milliseconds(), sql.value(), mongo.value()));
    }
}
