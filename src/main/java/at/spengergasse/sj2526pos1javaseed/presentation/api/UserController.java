package at.spengergasse.sj2526pos1javaseed.presentation.api;

import at.spengergasse.sj2526pos1javaseed.commands.CreateUserCommand;
import at.spengergasse.sj2526pos1javaseed.commands.PatchUserCommand;
import at.spengergasse.sj2526pos1javaseed.commands.UpdateUserCommand;
import at.spengergasse.sj2526pos1javaseed.dtos.UserDto;
import at.spengergasse.sj2526pos1javaseed.presentation.assembler.UserModelAssembler;
import at.spengergasse.sj2526pos1javaseed.services.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.hateoas.EntityModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "Manage user accounts")
public class UserController {
    private final UserService userService;

    private final UserModelAssembler assembler;

    @PostMapping
    @Operation(summary = "Create a new user", description = "Registers a new user with a unique username.")
    @ApiResponses(
            value = {
                @ApiResponse(
                        responseCode = "201",
                        description = "Created the User",
                        content =
                                @Content(
                                        mediaType = "application/json",
                                        schema = @Schema(implementation = UserDto.class)))
            })
    public ResponseEntity<EntityModel<UserDto>> create(@Valid @RequestBody CreateUserCommand cmd) {
        log.debug("POST /api/users");
        var user = userService.create(cmd);
        return ResponseEntity.created(URI.create("/api/users/" + user.getId())).body(assembler.toModel(user));
    }

    @GetMapping("/by-username/{username}")
    @Operation(summary = "Get user by username", description = "Looks up a single user by their exact username.")
    @ApiResponses(
            value = {
                @ApiResponse(
                        responseCode = "200",
                        description = "Fetched a specific User by username",
                        content =
                                @Content(
                                        mediaType = "application/json",
                                        schema = @Schema(implementation = UserDto.class))),
                @ApiResponse(responseCode = "404", description = "User does not exist", content = @Content)
            })
    public ResponseEntity<EntityModel<UserDto>> getByUsername(@PathVariable String username) {
        log.debug("GET /api/users");
        var user = userService.findByUsername(username);
        return ResponseEntity.ok(assembler.toModel(user));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get user by ID", description = "Returns a single user by their numeric ID.")
    @ApiResponses(
            value = {
                @ApiResponse(
                        responseCode = "200",
                        description = "Fetched a specific User by id",
                        content =
                                @Content(
                                        mediaType = "application/json",
                                        schema = @Schema(implementation = UserDto.class))),
                @ApiResponse(responseCode = "404", description = "User does not exist", content = @Content)
            })
    public ResponseEntity<EntityModel<UserDto>> getById(@PathVariable Long id) {
        log.debug("GET /api/users/{}", id);
        var user = userService.getById(id);
        return ResponseEntity.ok(assembler.toModel(user));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete user", description = "Permanently removes a user by ID.")
    @ApiResponses(
            value = {
                @ApiResponse(responseCode = "204", description = "Successfully deleted User"),
                @ApiResponse(responseCode = "404", description = "User does not exist", content = @Content)
            })
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        log.debug("DELETE /api/users/{}", id);
        userService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace user", description = "Full replacement (PUT) of a user's data.")
    @ApiResponses(
            value = {
                @ApiResponse(
                        responseCode = "200",
                        description = "Successfully overrode User",
                        content =
                                @Content(
                                        mediaType = "application/json",
                                        schema = @Schema(implementation = UserDto.class))),
                @ApiResponse(responseCode = "404", description = "User does not exist", content = @Content)
            })
    public ResponseEntity<EntityModel<UserDto>> update(
            @PathVariable Long id, @Valid @RequestBody UpdateUserCommand cmd) {
        log.debug("PUT /api/users/{}", id);
        var user = userService.update(id, cmd);
        return ResponseEntity.ok(assembler.toModel(user));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Partially update user", description = "Applies a partial update (PATCH) to a user's data.")
    @ApiResponses(
            value = {
                @ApiResponse(
                        responseCode = "200",
                        description = "Successfully updated User",
                        content =
                                @Content(
                                        mediaType = "application/json",
                                        schema = @Schema(implementation = UserDto.class))),
                @ApiResponse(responseCode = "404", description = "User does not exist", content = @Content)
            })
    public ResponseEntity<EntityModel<UserDto>> patch(@PathVariable Long id, @Valid @RequestBody PatchUserCommand cmd) {
        log.debug("PATCH /api/users/{}", id);
        var user = userService.patch(id, cmd);
        return ResponseEntity.ok(assembler.toModel(user));
    }

    @GetMapping("/search/{usernameSearchTerm}")
    @Operation(
            summary = "Search users by username",
            description = "Returns a paged list of users whose username contains the search term. "
                    + "Returns 204 when no results are found.")
    @ApiResponses(
            value = {
                @ApiResponse(
                        responseCode = "200",
                        description = "Search paged users by username search term",
                        content =
                                @Content(
                                        mediaType = "application/json",
                                        schema = @Schema(implementation = UserDto.class)))
            })
    public ResponseEntity<?> search(@PathVariable String usernameSearchTerm, Pageable pageable) {

        log.trace("GET /api/users/search/{}", usernameSearchTerm);

        var users = userService.search(usernameSearchTerm, pageable);
        if (users.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        var pagedModel = assembler.toPagedModel(users, usernameSearchTerm, pageable);
        return ResponseEntity.ok(pagedModel);
    }
}
