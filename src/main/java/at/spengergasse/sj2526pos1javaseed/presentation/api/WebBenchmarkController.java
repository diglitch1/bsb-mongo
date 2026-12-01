package at.spengergasse.sj2526pos1javaseed.presentation.api;

import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Starts the existing CRUD benchmark through an isolated JUnit test.
 * Only for local development. Do not expose this on a public server.
 */
@RestController
@RequestMapping("/api/dashboard/benchmarks")
public class WebBenchmarkController {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final AtomicReference<Status> status =
            new AtomicReference<>(new Status("idle", 0, "Noch kein Benchmark gestartet"));

    @Value("${bsb.web-benchmarks.enabled:true}")
    private boolean enabled;

    public record RunRequest(int users) {}

    public record Status(String status, int users, String message) {}

    @PostMapping("/run")
    public synchronized ResponseEntity<Status> run(
            @RequestBody RunRequest request,
            @RequestHeader("X-BSB-Dashboard") String dashboardHeader,
            HttpServletRequest http) {

        guard(http);

        if (!"1".equals(dashboardHeader)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid dashboard request");
        }

        int users = request.users();

        if (users != 100 && users != 1000 && users != 100000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use 100, 1000 or 100000 users");
        }

        if ("running".equals(status.get().status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Another benchmark is running");
        }

        Status running = new Status("running", users, "Benchmark wird vorbereitet ...");

        status.set(running);
        executor.submit(() -> execute(users));

        return ResponseEntity.accepted().body(running);
    }

    @GetMapping("/status")
    public Status getStatus(HttpServletRequest http) {
        guard(http);
        return status.get();
    }

    @GetMapping(value = "/results/{users}", produces = "text/csv")
    public ResponseEntity<String> getResults(@PathVariable int users, HttpServletRequest http) throws IOException {

        guard(http);

        Status current = status.get();

        if (!"done".equals(current.status()) || current.users() != users) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No finished benchmark for this size");
        }

        Path result = resultPath(users);

        if (!Files.isRegularFile(result)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Benchmark CSV not found");
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(Files.readString(result, StandardCharsets.UTF_8));
    }

    private void execute(int users) {

        Path project = Path.of(System.getProperty("user.dir"));

        Path output = resultPath(users);

        Path log = project.resolve("target/benchmarks/web-last-run.log");

        try {
            Files.createDirectories(log.getParent());
            Files.deleteIfExists(output);

            boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");

            Path wrapper = project.resolve(windows ? "mvnw.cmd" : "mvnw");

            if (!Files.isRegularFile(wrapper)) {
                throw new IOException("Maven Wrapper not found: " + wrapper);
            }

            List<String> command = new ArrayList<>();

            if (windows) {
                command.add("cmd.exe");
                command.add("/c");
            }

            command.add(wrapper.toAbsolutePath().toString());
            command.add("-Dtest=WebBenchmarkManualTest");
            command.add("-Dbsb.benchmark.web=true");
            command.add("-Dbsb.benchmark.users=" + users);
            command.add("test");

            ProcessBuilder builder = new ProcessBuilder(command);

            builder.directory(project.toFile());
            builder.redirectErrorStream(true);
            builder.redirectOutput(log.toFile());

            // Do not pass cloud database credentials
            // to the isolated benchmark test.
            builder.environment().remove("MONGO_URI");
            builder.environment().remove("SPRING_DATASOURCE_URL");
            builder.environment().remove("SPRING_DATASOURCE_USERNAME");
            builder.environment().remove("SPRING_DATASOURCE_PASSWORD");

            status.set(new Status("running", users, "Messung läuft mit Testcontainers ..."));

            Process process = builder.start();

            if (!process.waitFor(25, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                throw new IOException("Benchmark timeout");
            }

            if (process.exitValue() != 0 || !Files.isRegularFile(output)) {
                throw new IOException("Benchmark test failed. See log: " + log);
            }

            status.set(new Status("done", users, "Benchmark abgeschlossen. CSV wurde erstellt."));

        } catch (Exception ex) {

            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }

            status.set(new Status("error", users, "Benchmark fehlgeschlagen: " + ex.getMessage()));
        }
    }

    private Path resultPath(int users) {
        return Path.of(System.getProperty("user.dir"), "target", "benchmarks", "web-crud-" + users + ".csv");
    }

    private void guard(HttpServletRequest request) {

        String address = request.getRemoteAddr();

        boolean local = "127.0.0.1".equals(address) || "::1".equals(address) || "0:0:0:0:0:0:0:1".equals(address);

        if (!enabled || !local) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Benchmark execution is local only");
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}
