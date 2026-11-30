package at.spengergasse.sj2526pos1javaseed.benchmark;

import at.spengergasse.sj2526pos1javaseed.persistance.mongo.UserDocument;
import at.spengergasse.sj2526pos1javaseed.seed.SeedData.SeedUser;
import at.spengergasse.sj2526pos1javaseed.seed.SeedGenerator;
import at.spengergasse.sj2526pos1javaseed.seed.Seeder;
import com.mongodb.ExplainVerbosity;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.Sorts;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

/**
 * Index comparison on the embedded MongoDB model: every query runs first without an index,
 * then again after the matching index was created.
 *
 * Besides the time, it records how many documents MongoDB had to read (explain), which shows
 * the effect independent of the machine: without an index every query reads all documents
 * (COLLSCAN), with an index only the matching ones (IXSCAN).
 *
 * WARNING: calls Seeder.reset(), so only run it against throwaway databases (tests).
 */
@Service
public class IndexBenchmarkRunner {
    /** Each query is run this many times and the average is reported (single runs are too noisy). */
    static final int RUNS = 10;

    private final Seeder seeder;
    private final MongoTemplate mongo;

    public IndexBenchmarkRunner(Seeder seeder, MongoTemplate mongo) {
        this.seeder = seeder;
        this.mongo = mongo;
    }

    /** One query, measured without and with index. */
    public record Metric(
            String operation,
            String index,
            double noIndexMs,
            double indexMs,
            long noIndexDocsExamined,
            long indexDocsExamined,
            long results) {

        public static final String CSV_HEADER =
                "users,operation,index,no_index_ms,index_ms,no_index_docs_examined,index_docs_examined,results";

        public String csv(int users) {
            return String.format(
                    Locale.ROOT,
                    "%d,%s,%s,%.3f,%.3f,%d,%d,%d",
                    users,
                    operation,
                    index,
                    noIndexMs,
                    indexMs,
                    noIndexDocsExamined,
                    indexDocsExamined,
                    results);
        }
    }

    /** A query plus the index that should speed it up. */
    private record IndexedQuery(String operation, String indexField, Bson filter, Bson projection, Bson sort) {}

    public synchronized List<Metric> run(int users) {
        if (users < 2) throw new IllegalArgumentException("Need at least 2 users");
        seeder.reset();
        List<SeedUser> data = SeedGenerator.generate(users);
        seeder.writeMongo(data);

        String username = "user" + (users / 2);
        String receiver = someReceiver(data);
        List<IndexedQuery> queries = List.of(
                // 1. exact match on a top-level field
                new IndexedQuery("FIND_BY_USERNAME", "username", Filters.eq("username", username), null, null),
                // 2. match on a field deep inside the embedded requests (multikey index)
                new IndexedQuery(
                        "FIND_BY_REQUEST_RECEIVER",
                        "profiles.requests.receiver.username",
                        Filters.eq("profiles.requests.receiver.username", receiver),
                        null,
                        null),
                // 3. prefix filter + projection + sort, the index serves both filter and sort
                new IndexedQuery(
                        "FIND_PREFIX_PROJECTION_SORT",
                        "username",
                        Filters.regex("username", "^user1"),
                        Projections.include("username"),
                        Sorts.ascending("username")));

        MongoCollection<Document> collection = mongo.getCollection(mongo.getCollectionName(UserDocument.class));
        List<Metric> result = new ArrayList<>();
        for (IndexedQuery q : queries) {
            collection.dropIndexes(); // the _id index always stays
            long before = count(collection, q);
            double noIndexMs = averageMs(collection, q);
            long noIndexDocs = docsExamined(collection, q);

            collection.createIndex(Indexes.ascending(q.indexField()));
            long after = count(collection, q);
            double indexMs = averageMs(collection, q);
            long indexDocs = docsExamined(collection, q);

            // an index must never change the result, only the speed
            if (before != after || before == 0) {
                throw new IllegalStateException(q.operation() + ": results " + before + " vs " + after);
            }
            result.add(new Metric(q.operation(), q.indexField(), noIndexMs, indexMs, noIndexDocs, indexDocs, after));
        }
        collection.dropIndexes();
        return List.copyOf(result);
    }

    private static double averageMs(MongoCollection<Document> users, IndexedQuery q) {
        count(users, q); // warm-up, not measured
        long start = System.nanoTime();
        for (int i = 0; i < RUNS; i++) {
            count(users, q);
        }
        return (System.nanoTime() - start) / 1_000_000.0 / RUNS;
    }

    /** Runs the query and reads every returned document, like an application would. */
    private static long count(MongoCollection<Document> users, IndexedQuery q) {
        var find = users.find(q.filter());
        if (q.projection() != null) find = find.projection(q.projection());
        if (q.sort() != null) find = find.sort(q.sort());
        long n = 0;
        for (Document ignored : find) n++;
        return n;
    }

    /** How many documents MongoDB had to read to answer the query. */
    private static long docsExamined(MongoCollection<Document> users, IndexedQuery q) {
        var find = users.find(q.filter());
        if (q.projection() != null) find = find.projection(q.projection());
        if (q.sort() != null) find = find.sort(q.sort());
        Document plan = find.explain(ExplainVerbosity.EXECUTION_STATS);
        return plan.get("executionStats", Document.class)
                .get("totalDocsExamined", Number.class)
                .longValue();
    }

    /** The receiver of the first generated request, so query 2 always finds something. */
    private static String someReceiver(List<SeedUser> data) {
        return data.stream()
                .flatMap(u -> u.profiles().stream())
                .filter(p -> p.request() != null)
                .map(p -> data.get(p.request().receiverIndex()).username())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No seeded requests exist"));
    }
}
