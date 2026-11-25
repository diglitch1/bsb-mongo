package at.spengergasse.sj2526pos1javaseed.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import at.spengergasse.sj2526pos1javaseed.commands.CreateProfileCommand;
import at.spengergasse.sj2526pos1javaseed.commands.DeleteProfileCommand;
import at.spengergasse.sj2526pos1javaseed.commands.UpdateProfileCommand;
import at.spengergasse.sj2526pos1javaseed.domain.Profile;
import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.Username;
import at.spengergasse.sj2526pos1javaseed.domain.match.Match;
import at.spengergasse.sj2526pos1javaseed.domain.match.MatchType;
import at.spengergasse.sj2526pos1javaseed.persistance.repositories.ProfileRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.AdditionalAnswers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.SliceImpl;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {
    @Mock
    ProfileRepository profileRepository;

    @Mock
    UserService userService;

    @InjectMocks
    ProfileService profileService;

    @Test
    void createProfile_setsOwnerFreezerAndMatches() {
        var owner = User.builder().username(new Username("owner")).build();
        var freezer = User.builder().username(new Username("freezer")).build();

        when(userService.getById(1L)).thenReturn(owner);
        when(userService.getById(2L)).thenReturn(freezer);
        when(profileRepository.save(any(Profile.class))).thenAnswer(AdditionalAnswers.returnsFirstArg());

        var created = profileService.create(new CreateProfileCommand(
                1L,
                2L,
                List.of(new CreateProfileCommand.MatchInput("tiktok\\.com", MatchType.BlackList)),
                "https://example.com"));

        assertThat(created.getUser()).isSameAs(owner);
        assertThat(created.getFreezer()).isSameAs(freezer);
        assertThat(created.getRedirect()).isEqualTo("https://example.com");
        assertThat(created.getMatches()).extracting(Match::getMatchType).containsExactly(MatchType.BlackList);
        assertThat(created.getMatches())
                .extracting(m -> m.getPattern().pattern())
                .containsExactly("tiktok\\.com");
    }

    @Test
    void createProfile_withoutFreezer_keepsFreezerNull() {
        var owner = User.builder().id(1L).username(new Username("owner")).build();

        when(userService.getById(1L)).thenReturn(owner);
        when(profileRepository.save(any(Profile.class))).thenAnswer(AdditionalAnswers.returnsFirstArg());

        var created = profileService.create(new CreateProfileCommand(1L, null, null, "https://example.com"));

        assertThat(created.getUser()).isSameAs(owner);
        assertThat(created.getFreezer()).isNull();
        assertThat(created.getMatches()).isEmpty();
    }

    @Test
    void createProfile_throwsWhenOwnerAndFreezerAreSameUser() {
        var owner = User.builder().id(1L).username(new Username("owner")).build();

        when(userService.getById(1L)).thenReturn(owner);

        assertThatThrownBy(
                        () -> profileService.create(new CreateProfileCommand(1L, 1L, List.of(), "https://example.com")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("different");
    }

    @Test
    void getByReference_throwsWhenMissing() {
        when(profileRepository.findById(new Profile.ProfileId(99L))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> profileService.getByReference(99L))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void listByUser_returnsProfilesForOwner() {
        var owner = User.builder().id(1L).username(new Username("owner")).build();
        var profile = Profile.builder()
                .id(new Profile.ProfileId(10L))
                .user(owner)
                .redirect("https://example.com")
                .matches(List.of())
                .build();

        when(userService.getById(1L)).thenReturn(owner);
        when(profileRepository.findByUser(PageRequest.of(0, 5), owner))
                .thenReturn(new SliceImpl<>(List.of(profile), PageRequest.of(0, 5), false));

        var result = profileService.listByUser(PageRequest.of(0, 5), 1L);

        assertThat(result).hasSize(1);
        verify(profileRepository).findByUser(PageRequest.of(0, 5), owner);
    }

    @Test
    void update_throwsWhenFrozen() {
        var owner = User.builder().username(new Username("owner")).build();
        var freezer = User.builder().username(new Username("freezer")).build();
        var profile = Profile.builder()
                .user(owner)
                .freezer(freezer)
                .redirect("x")
                .matches(List.of())
                .build();

        when(profileRepository.findById(new Profile.ProfileId(10L))).thenReturn(Optional.of(profile));
        when(userService.getById(1L)).thenReturn(owner);

        assertThatThrownBy(() ->
                        profileService.update(new UpdateProfileCommand(10L, 1L, List.of(), "https://example.com")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("frozen");
    }

    @Test
    void update_throwsWhenActorIsNotOwner() {
        var owner = User.builder().id(1L).username(new Username("owner")).build();
        var actor = User.builder().id(2L).username(new Username("actor")).build();
        var profile = Profile.builder()
                .user(owner)
                .freezer(null)
                .redirect("x")
                .matches(List.of())
                .build();

        when(profileRepository.findById(new Profile.ProfileId(10L))).thenReturn(Optional.of(profile));
        when(userService.getById(2L)).thenReturn(actor);

        assertThatThrownBy(() ->
                        profileService.update(new UpdateProfileCommand(10L, 2L, List.of(), "https://example.com")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("owner");
    }

    @Test
    void approveChange_updatesProfileMatches() {
        var owner = User.builder().username(new Username("owner")).build();
        var freezer = User.builder().username(new Username("freezer")).build();
        var profile = Profile.builder()
                .user(owner)
                .freezer(freezer)
                .redirect("x")
                .match(new Match(Pattern.compile("tiktok\\.com"), MatchType.BlackList))
                .build();

        when(profileRepository.findById(new Profile.ProfileId(10L))).thenReturn(Optional.of(profile));
        when(userService.getById(2L)).thenReturn(freezer);
        when(profileRepository.save(any(Profile.class))).thenAnswer(AdditionalAnswers.returnsFirstArg());

        var updated = profileService.applyApprovedMatchChange(10L, 2L, "instagram\\.com", MatchType.BlackList);

        assertThat(updated.getMatches())
                .extracting(m -> m.getPattern().pattern())
                .contains("tiktok\\.com", "instagram\\.com");
    }

    @Test
    void delete_deletesWhenUnfrozenAndOwner() {
        var owner = User.builder().username(new Username("owner")).build();
        var profile = Profile.builder()
                .user(owner)
                .freezer(null)
                .redirect("x")
                .matches(List.of())
                .build();

        when(profileRepository.findById(new Profile.ProfileId(10L))).thenReturn(Optional.of(profile));
        when(userService.getById(1L)).thenReturn(owner);

        profileService.delete(new DeleteProfileCommand(10L, 1L));

        verify(profileRepository).delete(profile);
    }

    @Test
    void delete_throwsWhenActorIsNotOwner() {
        var owner = User.builder().id(1L).username(new Username("owner")).build();
        var actor = User.builder().id(2L).username(new Username("actor")).build();
        var profile = Profile.builder()
                .user(owner)
                .freezer(null)
                .redirect("x")
                .matches(List.of())
                .build();

        when(profileRepository.findById(new Profile.ProfileId(10L))).thenReturn(Optional.of(profile));
        when(userService.getById(2L)).thenReturn(actor);

        assertThatThrownBy(() -> profileService.delete(new DeleteProfileCommand(10L, 2L)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("owner");
    }

    @Test
    void delete_throwsWhenProfileFrozen() {
        var owner = User.builder().id(1L).username(new Username("owner")).build();
        var freezer = User.builder().id(2L).username(new Username("freezer")).build();
        var profile = Profile.builder()
                .user(owner)
                .freezer(freezer)
                .redirect("x")
                .matches(List.of())
                .build();

        when(profileRepository.findById(new Profile.ProfileId(10L))).thenReturn(Optional.of(profile));
        when(userService.getById(1L)).thenReturn(owner);

        assertThatThrownBy(() -> profileService.delete(new DeleteProfileCommand(10L, 1L)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("frozen");
    }
}
