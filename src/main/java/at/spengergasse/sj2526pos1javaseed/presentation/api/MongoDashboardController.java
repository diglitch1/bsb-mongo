package at.spengergasse.sj2526pos1javaseed.presentation.api;

import at.spengergasse.sj2526pos1javaseed.persistance.mongo.UserDocument;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.UserDocumentRepository;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/dashboard/mongo/users")
@RequiredArgsConstructor
public class MongoDashboardController {

    private final UserDocumentRepository repository;
    private final MongoTemplate mongoTemplate;

    public record CreateUserRequest(Long id, String username) {}

    public record UpdateUserRequest(String username) {}

    @GetMapping
    public Page<UserDocument> list(
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {

        return repository.findAll(PageRequest.of(Math.max(0, page), Math.max(1, Math.min(100, size)), Sort.by("id")));
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserDocument> get(@PathVariable Long id) {
        return ResponseEntity.of(repository.findById(id));
    }

    @PostMapping
    public ResponseEntity<UserDocument> create(@RequestBody CreateUserRequest request) {

        if (request.id() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ID is required");
        }

        UserDocument user = new UserDocument(request.id(), validUsername(request.username()), List.of());

        try {
            mongoTemplate.insert(user);
        } catch (DuplicateKeyException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "User ID already exists", ex);
        }

        return ResponseEntity.created(URI.create("/api/dashboard/mongo/users/" + user.id()))
                .body(user);
    }

    @PutMapping("/{id}")
    public UserDocument update(@PathVariable Long id, @RequestBody UpdateUserRequest request) {

        UserDocument existing = repository
                .findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        UserDocument updated = new UserDocument(id, validUsername(request.username()), existing.profiles());

        return repository.save(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {

        if (!repository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        }

        repository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private String validUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username is required");
        }
        return username.trim();
    }
}
