package at.spengergasse.sj2526pos1javaseed.presentation.api;

import at.spengergasse.sj2526pos1javaseed.commands.CreateProfileCommand;
import at.spengergasse.sj2526pos1javaseed.commands.ListProfileCommand;
import at.spengergasse.sj2526pos1javaseed.dtos.ShallowProfileDto;
import at.spengergasse.sj2526pos1javaseed.presentation.assembler.ProfileModelAssembler;
import at.spengergasse.sj2526pos1javaseed.services.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.hateoas.EntityModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/profiles")
@Tag(name = "Profiles", description = "Manage content-blocking profiles and URL-matching rules")
public class ProfileController {
    private final ProfileService profileService;
    private final ProfileModelAssembler profileAssembler;

    @PostMapping
    @Operation(summary = "Create a new profile")
    @ApiResponses(
            value = {
                @ApiResponse(
                        responseCode = "201",
                        description = "Profile created",
                        content =
                                @Content(
                                        mediaType = "application/json",
                                        schema = @Schema(implementation = ShallowProfileDto.class)))
            })
    public ResponseEntity<EntityModel<ShallowProfileDto>> create(@RequestBody CreateProfileCommand cmd) {
        log.trace("POST /api/profiles");

        var profile = profileService.create(cmd);
        var assembled = profileAssembler.toModel(profile);

        return ResponseEntity.created(
                        URI.create("/api/profiles/" + profile.getId().id()))
                .body(assembled);
    }

    @GetMapping
    @Operation(summary = "List profiles for a user")
    @ApiResponses(
            value = {
                @ApiResponse(
                        responseCode = "200",
                        description = "List profiles of a user",
                        content =
                                @Content(
                                        mediaType = "application/json",
                                        schema = @Schema(implementation = ShallowProfileDto.class)))
            })
    public ResponseEntity<Slice<EntityModel<ShallowProfileDto>>> list(
            Pageable pageable, @RequestBody ListProfileCommand cmd) {
        log.trace("GET /api/profiles");

        var profiles = profileService.listByUser(pageable, cmd.userId());
        var assembled = profiles.map(profileAssembler::toModel);

        return ResponseEntity.ok(assembled);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get profile by ID", description = "Returns a single profile by its numeric ID.")
    @ApiResponses(
            value = {
                @ApiResponse(
                        responseCode = "200",
                        description = "Profile found",
                        content =
                                @Content(
                                        mediaType = "application/json",
                                        schema = @Schema(implementation = ShallowProfileDto.class))),
                @ApiResponse(responseCode = "404", description = "Profile not found", content = @Content)
            })
    public ResponseEntity<EntityModel<ShallowProfileDto>> getSingle(
            @Parameter(description = "Numeric profile ID") @PathVariable Long id) {
        log.trace("GET /api/profiles/{}", id);

        var profile = profileService.getByReference(id);
        var assembled = profileAssembler.toModel(profile);

        return ResponseEntity.ok(assembled);
    }
}
