package at.spengergasse.sj2526pos1javaseed.benchmark;

import at.spengergasse.sj2526pos1javaseed.persistance.mongo.UserDocument;
import at.spengergasse.sj2526pos1javaseed.seed.Seeder;
import com.mongodb.client.model.Accumulators;
import com.mongodb.client.model.Aggregates;
import com.mongodb.client.model.Sorts;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import org.bson.conversions.Bson;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Aggregation comparison: the same question answered with SQL GROUP BY on PostgreSQL and with
 * an aggregation pipeline on the embedded MongoDB model. Both answers are checked to be equal,
 * then both are timed.
 *
 * In MongoDB the requests are nested (users -> profiles -> requests), so the pipeline first
 * flattens them with $unwind and then groups. In SQL they already are rows of one table.
 *
 * WARNING: calls Seeder.reset(), so only run it against throwaway databases (tests).
 */
@Service
public class AggregationBenchmarkRunner {
    /** Each query is run this many times and the average is reported. */
    static final int RUNS = 10;

    private final Seeder seeder;
    private final JdbcTemplate jdbc;
    private final MongoTemplate mongo;

    public AggregationBenchmarkRunner(Seeder seeder, JdbcTemplate jdbc, MongoTemplate mongo) {
        this.seeder = seeder;
        this.jdbc = jdbc;
        this.mongo = mongo;
    }

    /** The result rows are "key=count" strings so SQL and Mongo can be compared directly. */
    public record Metric(String operation, double sqlMs, double mongoMs, List<String> rows) {
        public static final String CSV_HEADER = "users,operation,sql_ms,mongo_ms,result";

        public String csv(int users) {
            return String.format(
                    Locale.ROOT, "%d,%s,%.3f,%.3f,%s", users, operation, sqlMs, mongoMs, String.join(" ", rows));
        }
    }

    public synchronized List<Metric> run(int users) {
        if (users < 2) throw new IllegalArgumentException("Need at least 2 users");
        seeder.reset();
        seeder.seed(users);

        List<Metric> result = new ArrayList<>();

        // 1. How many requests of each type exist?
        result.add(compare(
                "REQUESTS_PER_TYPE",
                () -> jdbc.query(
                        "select dtype, count(*) as n from request group by dtype order by dtype",
                        // SQL stores the Java class name (EditRequest), Mongo the short type (Edit)
                        (rs, i) -> rs.getString("dtype").replace("Request", "") + "=" + rs.getLong("n")),
                List.of(
                        Aggregates.unwind("$profiles"),
                        Aggregates.unwind("$profiles.requests"),
                        Aggregates.group("$profiles.requests.type", Accumulators.sum("n", 1)),
                        Aggregates.sort(Sorts.ascending("_id")))));

        // 2. Which 5 users received the most requests?
        // SQL needs a JOIN to get the username; Mongo has it copied into the request (UserRef).
        result.add(compare(
                "TOP5_REQUEST_RECEIVERS",
                () -> jdbc.query(
                        "select u.username, count(*) as n from request r join users u on u.id = r.receiver_id "
                                + "group by u.username order by n desc, u.username collate \"C\" limit 5",
                        (rs, i) -> rs.getString("username") + "=" + rs.getLong("n")),
                List.of(
                        Aggregates.unwind("$profiles"),
                        Aggregates.unwind("$profiles.requests"),
                        Aggregates.group("$profiles.requests.receiver.username", Accumulators.sum("n", 1)),
                        Aggregates.sort(Sorts.orderBy(Sorts.descending("n"), Sorts.ascending("_id"))),
                        Aggregates.limit(5))));

        return List.copyOf(result);
    }

    private Metric compare(String operation, Supplier<List<String>> sql, List<Bson> pipeline) {
        Supplier<List<String>> mongoQuery = () -> mongo.getCollection(mongo.getCollectionName(UserDocument.class))
                .aggregate(pipeline)
                .map(d -> d.get("_id") + "=" + d.get("n", Number.class).longValue())
                .into(new ArrayList<>());

        // same answer first, then the timing
        List<String> sqlRows = sql.get();
        List<String> mongoRows = mongoQuery.get();
        if (sqlRows.isEmpty() || !sqlRows.equals(mongoRows)) {
            throw new IllegalStateException(operation + " differs: SQL=" + sqlRows + " Mongo=" + mongoRows);
        }
        return new Metric(operation, averageMs(sql), averageMs(mongoQuery), sqlRows);
    }

    private static double averageMs(Supplier<?> query) {
        long start = System.nanoTime();
        for (int i = 0; i < RUNS; i++) {
            query.get();
        }
        return (System.nanoTime() - start) / 1_000_000.0 / RUNS;
    }
}
