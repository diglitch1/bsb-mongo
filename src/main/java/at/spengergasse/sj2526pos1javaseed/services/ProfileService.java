package at.spengergasse.sj2526pos1javaseed.services;

import at.spengergasse.sj2526pos1javaseed.commands.CreateProfileCommand;
import at.spengergasse.sj2526pos1javaseed.commands.DeleteProfileCommand;
import at.spengergasse.sj2526pos1javaseed.commands.UpdateProfileCommand;
import at.spengergasse.sj2526pos1javaseed.domain.Profile;
import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.match.Match;
import at.spengergasse.sj2526pos1javaseed.domain.match.MatchType;
import at.spengergasse.sj2526pos1javaseed.persistance.repositories.ProfileRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.ArrayList;
import java.util.Objects;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProfileService {
    private final ProfileRepository profileRepository;
    private final UserService userService;

    @Transactional
    public Profile create(CreateProfileCommand command) {
        Objects.requireNonNull(command, "command");

        var user = userService.getById(command.userId());
        var freezer = command.freezerId() == null ? null : userService.getById(command.freezerId());
        if (freezer != null && User.sameIdentity(user, freezer)) {
            throw new IllegalArgumentException("Freezer user must be different from profile owner");
        }

        var matches = new ArrayList<Match>();
        if (command.matches() != null) {
            for (var match : command.matches()) {
                matches.add(new Match(Pattern.compile(match.pattern()), match.matchType()));
            }
        }

        var profile = Profile.builder()
                .user(user)
                .freezer(freezer)
                .matches(matches)
                .redirect(command.redirect())
                .build();

        var saved = profileRepository.save(profile);
        log.info(
                "Created profile (profileId='{}, userId={}, freezerId={})",
                saved.getId() == null ? null : saved.getId().id(),
                user.getId(),
                freezer == null ? null : freezer.getId());
        return saved;
    }

    @Transactional(readOnly = true)
    public Profile getByReference(Long id) {
        return profileRepository
                .findById(new Profile.ProfileId(id))
                .orElseThrow(() -> new EntityNotFoundException("Profile not found: " + id));
    }

    @Transactional(readOnly = true)
    public Slice<Profile> listByUser(Pageable pageable, Long userId) {
        var user = userService.getById(userId);
        return profileRepository.findByUser(pageable, user);
    }

    @Transactional
    public Profile update(UpdateProfileCommand command) {
        Objects.requireNonNull(command, "command");

        var profile = getByReference(command.profileId());
        var actor = userService.getById(command.actorId());

        if (!User.sameIdentity(profile.getUser(), actor)) {
            throw new IllegalArgumentException("Only the profile owner can update a profile");
        }
        if (profile.getFreezer() != null) {
            throw new IllegalStateException("Profile is frozen");
        }

        var matches = new ArrayList<Match>();
        if (command.matches() != null) {
            for (var match : command.matches()) {
                matches.add(new Match(Pattern.compile(match.pattern()), match.matchType()));
            }
        }

        profile.setMatches(matches);
        profile.setRedirect(command.redirect());
        var saved = profileRepository.save(profile);
        log.info("Updated profile (profileId={}, actorId={})", command.profileId(), command.actorId());
        return saved;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Profile applyApprovedMatchChange(Long profileId, Long freezerId, String pattern, MatchType matchType) {
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(freezerId, "freezerId");
        Objects.requireNonNull(pattern, "pattern");
        Objects.requireNonNull(matchType, "matchType");

        var profile = getByReference(profileId);
        var freezer = userService.getById(freezerId);

        if (profile.getFreezer() == null) {
            throw new IllegalStateException("Profile is not frozen");
        }
        if (!User.sameIdentity(profile.getFreezer(), freezer)) {
            throw new IllegalArgumentException("Only the configured freezer can approve changes");
        }

        var matches = profile.getMatches();
        var updatedMatches = matches == null ? new ArrayList<Match>() : new ArrayList<>(matches);

        updatedMatches.removeIf(
                m -> m.getPattern() != null && m.getPattern().pattern().equals(pattern));
        updatedMatches.add(new Match(Pattern.compile(pattern), matchType));

        profile.setMatches(updatedMatches);

        var saved = profileRepository.save(profile);
        log.info(
                "Applied approved match change (profileId={}, freezerId={}, pattern={})",
                profileId,
                freezerId,
                pattern);
        return saved;
    }

    @Transactional
    public Profile setFreezer(Long profileId, Long actorId, String freezerUsername) {
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(actorId, "actorId");
        Objects.requireNonNull(freezerUsername, "freezerUsername");

        var profile = getByReference(profileId);
        var actor = userService.getById(actorId);

        if (!User.sameIdentity(profile.getUser(), actor)) {
            throw new IllegalArgumentException("Only the profile owner can set the freezer");
        }
        if (profile.getFreezer() != null) {
            throw new IllegalStateException("Profile already has a freezer");
        }

        var freezer = userService.findByUsername(freezerUsername);
        if (freezer == null) {
            throw new EntityNotFoundException("User not found: " + freezerUsername);
        }
        if (User.sameIdentity(actor, freezer)) {
            throw new IllegalArgumentException("Freezer must be a different user");
        }

        profile.setFreezer(freezer);
        var saved = profileRepository.save(profile);
        log.info("Set freezer (profileId={}, actorId={}, freezerId={})", profileId, actorId, freezer.getId());
        return saved;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Profile acceptFreezerInvitation(Long profileId, Long freezerId) {
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(freezerId, "freezerId");

        var profile = getByReference(profileId);
        var freezer = userService.getById(freezerId);

        if (profile.getFreezer() != null) {
            throw new IllegalStateException("Profile already has a freezer");
        }

        profile.setFreezer(freezer);
        var saved = profileRepository.save(profile);
        log.info("Accepted freezer invitation (profileId={}, freezerId={})", profileId, freezerId);
        return saved;
    }

    @Transactional
    public void delete(DeleteProfileCommand command) {
        Objects.requireNonNull(command, "command");

        var profile = getByReference(command.profileId());
        var actor = userService.getById(command.actorId());

        if (!User.sameIdentity(profile.getUser(), actor)) {
            throw new IllegalArgumentException("Only the profile owner can delete a profile");
        }
        if (profile.getFreezer() != null) {
            throw new IllegalStateException("Profile is frozen");
        }

        profileRepository.delete(profile);
        log.info("Deleted profile (profileId={}, actorId={})", command.profileId(), command.actorId());
    }
}
