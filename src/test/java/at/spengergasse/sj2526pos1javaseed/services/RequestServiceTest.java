package at.spengergasse.sj2526pos1javaseed.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import at.spengergasse.sj2526pos1javaseed.commands.ApproveEditRequestCommand;
import at.spengergasse.sj2526pos1javaseed.commands.CreateEditRequestCommand;
import at.spengergasse.sj2526pos1javaseed.commands.DenyRequestCommand;
import at.spengergasse.sj2526pos1javaseed.domain.Profile;
import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.Username;
import at.spengergasse.sj2526pos1javaseed.domain.match.MatchType;
import at.spengergasse.sj2526pos1javaseed.domain.request.EditRequest;
import at.spengergasse.sj2526pos1javaseed.domain.request.LockSetRequest;
import at.spengergasse.sj2526pos1javaseed.domain.request.Request;
import at.spengergasse.sj2526pos1javaseed.domain.response.ResponseDecision;
import at.spengergasse.sj2526pos1javaseed.persistance.repositories.RequestRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.AdditionalAnswers;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RequestServiceTest {
    @Mock
    RequestRepository requestRepository;

    @Mock
    UserService userService;

    @Mock
    ProfileService profileService;

    @InjectMocks
    RequestService requestService;

    @Test
    void createEditRequest_createsRequestToFreezer() {
        var owner = User.builder().username(new Username("owner")).build();
        var freezer = User.builder().username(new Username("freezer")).build();
        var profile =
                Profile.builder().user(owner).freezer(freezer).redirect("x").build();

        when(userService.getById(1L)).thenReturn(owner);
        when(profileService.getByReference(10L)).thenReturn(profile);
        when(requestRepository.save(any(EditRequest.class))).thenAnswer(AdditionalAnswers.returnsFirstArg());

        var created = requestService.createEditRequest(
                new CreateEditRequestCommand(1L, 10L, "tiktok\\.com", MatchType.BlackList, "please"));

        assertThat(created.getSender()).isSameAs(owner);
        assertThat(created.getReceiver()).isSameAs(freezer);
        assertThat(created.getProfile()).isSameAs(profile);
        assertThat(created.getNewState().getMatchType()).isEqualTo(MatchType.BlackList);
        assertThat(created.getNewState().getPattern().pattern()).isEqualTo("tiktok\\.com");
        assertThat(created.getReason()).isEqualTo("please");
    }

    @Test
    void createEditRequest_throwsWhenProfileHasNoFreezer() {
        var owner = User.builder().username(new Username("owner")).build();
        var profile = Profile.builder().user(owner).freezer(null).redirect("x").build();

        when(userService.getById(1L)).thenReturn(owner);
        when(profileService.getByReference(10L)).thenReturn(profile);

        assertThatThrownBy(() -> requestService.createEditRequest(
                        new CreateEditRequestCommand(1L, 10L, "tiktok\\.com", MatchType.BlackList, "please")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("freezer");
    }

    @Test
    void createEditRequest_throwsWhenNotOwner() {
        var owner = User.builder().username(new Username("owner")).build();
        var other = User.builder().username(new Username("other")).build();
        var freezer = User.builder().username(new Username("freezer")).build();
        var profile =
                Profile.builder().user(owner).freezer(freezer).redirect("x").build();

        when(userService.getById(1L)).thenReturn(other);
        when(profileService.getByReference(10L)).thenReturn(profile);

        assertThatThrownBy(() -> requestService.createEditRequest(
                        new CreateEditRequestCommand(1L, 10L, "tiktok\\.com", MatchType.BlackList, "please")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("profile owner");
    }

    @Test
    void createLockSetRequest_createsNotificationToProposedFreezer() {
        var owner = User.builder().id(1L).username(new Username("owner")).build();
        var freezer = User.builder().id(2L).username(new Username("freezer")).build();
        var profile = Profile.builder().user(owner).freezer(null).redirect("x").build();

        when(profileService.getByReference(10L)).thenReturn(profile);
        when(userService.getById(1L)).thenReturn(owner);
        when(userService.getById(2L)).thenReturn(freezer);
        when(requestRepository.save(any(LockSetRequest.class))).thenAnswer(AdditionalAnswers.returnsFirstArg());

        var result = requestService.createLockSetRequest(10L, 1L, 2L);

        assertThat(result.getSender()).isSameAs(owner);
        assertThat(result.getReceiver()).isSameAs(freezer);
        assertThat(result.getProfile()).isSameAs(profile);
        assertThat(result.getDecision()).isNull();
    }

    @Test
    void createLockSetRequest_throwsWhenProfileAlreadyHasFreezer() {
        var owner = User.builder().id(1L).username(new Username("owner")).build();
        var existingFreezer =
                User.builder().id(3L).username(new Username("existing")).build();
        var profile = Profile.builder()
                .user(owner)
                .freezer(existingFreezer)
                .redirect("x")
                .build();

        when(profileService.getByReference(10L)).thenReturn(profile);
        when(userService.getById(1L)).thenReturn(owner);

        assertThatThrownBy(() -> requestService.createLockSetRequest(10L, 1L, 2L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already has a freezer");
    }

    @Test
    void approveRequest_forLockSetRequest_setsFreezerOnProfile() {
        var freezer = User.builder().id(2L).username(new Username("freezer")).build();
        var profile = Profile.builder()
                .user(User.builder().username(new Username("owner")).build())
                .freezer(null)
                .build();
        profile.setId(new Profile.ProfileId(10L));

        var request = new LockSetRequest();
        request.setReceiver(freezer);
        request.setProfile(profile);

        when(requestRepository.findById(55L)).thenReturn(Optional.of(request));
        when(userService.getById(2L)).thenReturn(freezer);
        when(profileService.acceptFreezerInvitation(10L, 2L)).thenReturn(profile);
        when(requestRepository.save(any(Request.class))).thenAnswer(AdditionalAnswers.returnsFirstArg());

        requestService.approveEditRequest(new ApproveEditRequestCommand(55L, 2L));

        assertThat(request.getDecision()).isEqualTo(ResponseDecision.Accept);
        verify(profileService).acceptFreezerInvitation(10L, 2L);
        verify(profileService, never())
                .applyApprovedMatchChange(any(Long.class), any(Long.class), any(String.class), any(MatchType.class));
    }

    @Test
    void denyRequest_forLockSetRequest_doesNotTouchProfile() {
        var freezer = User.builder().id(2L).username(new Username("freezer")).build();
        var profile = Profile.builder()
                .user(User.builder().username(new Username("owner")).build())
                .freezer(null)
                .build();
        profile.setId(new Profile.ProfileId(10L));

        var request = new LockSetRequest();
        request.setReceiver(freezer);
        request.setProfile(profile);

        when(requestRepository.findById(55L)).thenReturn(Optional.of(request));
        when(userService.getById(2L)).thenReturn(freezer);
        when(requestRepository.save(any(Request.class))).thenAnswer(AdditionalAnswers.returnsFirstArg());

        requestService.denyRequest(new DenyRequestCommand(55L, 2L));

        assertThat(request.getDecision()).isEqualTo(ResponseDecision.Deny);
        verify(profileService, never()).acceptFreezerInvitation(any(Long.class), any(Long.class));
    }

    @Test
    void listSentBy_returnsRequestsForSender() {
        var sender = User.builder().username(new Username("sender")).build();
        var request = new EditRequest();
        request.setSender(sender);

        when(userService.getById(1L)).thenReturn(sender);
        when(requestRepository.findBySender(sender)).thenReturn(List.of(request));

        var result = requestService.listSentBy(1L);

        assertThat(result).containsExactly(request);
        verify(requestRepository).findBySender(sender);
    }

    @Test
    void listReceivedBy_returnsRequestsForReceiver() {
        var receiver = User.builder().username(new Username("receiver")).build();
        var request = new EditRequest();
        request.setReceiver(receiver);

        when(userService.getById(2L)).thenReturn(receiver);
        when(requestRepository.findByReceiver(receiver)).thenReturn(List.of(request));

        var result = requestService.listReceivedBy(2L);

        assertThat(result).containsExactly(request);
        verify(requestRepository).findByReceiver(receiver);
    }

    @Test
    void getByReference_throwsWhenMissing() {
        when(requestRepository.findById(55L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> requestService.getByReference(55L))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("55");
    }

    @Test
    void approveEditRequest_appliesChangeAndDeletesRequest() {
        var freezer = User.builder().username(new Username("freezer")).build();
        var profile = Profile.builder()
                .user(User.builder().username(new Username("owner")).build())
                .freezer(freezer)
                .build();
        profile.setId(new Profile.ProfileId(10L));

        var request = new EditRequest();
        request.setReceiver(freezer);
        request.setProfile(profile);
        request.setNewState(new at.spengergasse.sj2526pos1javaseed.domain.match.Match(
                java.util.regex.Pattern.compile("tiktok\\.com"), MatchType.BlackList));

        when(requestRepository.findById(55L)).thenReturn(Optional.of(request));
        when(userService.getById(2L)).thenReturn(freezer);
        when(profileService.applyApprovedMatchChange(
                        any(Long.class), any(Long.class), any(String.class), any(MatchType.class)))
                .thenReturn(profile);
        when(requestRepository.save(any(Request.class))).thenAnswer(AdditionalAnswers.returnsFirstArg());

        requestService.approveEditRequest(new ApproveEditRequestCommand(55L, 2L));

        var profileIdCaptor = ArgumentCaptor.forClass(Long.class);
        var freezerIdCaptor = ArgumentCaptor.forClass(Long.class);
        var patternCaptor = ArgumentCaptor.forClass(String.class);
        var matchTypeCaptor = ArgumentCaptor.forClass(MatchType.class);
        verify(profileService)
                .applyApprovedMatchChange(
                        profileIdCaptor.capture(),
                        freezerIdCaptor.capture(),
                        patternCaptor.capture(),
                        matchTypeCaptor.capture());
        assertThat(profileIdCaptor.getValue()).isEqualTo(10L);
        assertThat(freezerIdCaptor.getValue()).isEqualTo(2L);
        assertThat(patternCaptor.getValue()).isEqualTo("tiktok\\.com");
        assertThat(matchTypeCaptor.getValue()).isEqualTo(MatchType.BlackList);

        verify(requestRepository).save(request);
        assertThat(request.getDecision()).isEqualTo(ResponseDecision.Accept);
    }

    @Test
    void approveEditRequest_throwsWhenAlreadyDecided() {
        var freezer = User.builder().username(new Username("freezer")).build();
        var request = new EditRequest();
        request.setReceiver(freezer);
        request.setDecision(ResponseDecision.Accept);

        when(requestRepository.findById(55L)).thenReturn(Optional.of(request));
        when(userService.getById(2L)).thenReturn(freezer);

        assertThatThrownBy(() -> requestService.approveEditRequest(new ApproveEditRequestCommand(55L, 2L)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already been decided");
    }

    @Test
    void denyRequest_deletesWithoutApplying() {
        var freezer = User.builder().username(new Username("freezer")).build();
        Request request = new EditRequest();
        request.setReceiver(freezer);

        when(requestRepository.findById(55L)).thenReturn(Optional.of(request));
        when(userService.getById(2L)).thenReturn(freezer);
        when(requestRepository.save(any(Request.class))).thenAnswer(AdditionalAnswers.returnsFirstArg());

        requestService.denyRequest(new DenyRequestCommand(55L, 2L));

        verify(profileService, never())
                .applyApprovedMatchChange(any(Long.class), any(Long.class), any(String.class), any(MatchType.class));
        verify(requestRepository).save(request);
        assertThat(request.getDecision()).isEqualTo(ResponseDecision.Deny);
    }

    @Test
    void denyRequest_throwsWhenAlreadyDecided() {
        var freezer = User.builder().username(new Username("freezer")).build();
        var request = new EditRequest();
        request.setReceiver(freezer);
        request.setDecision(ResponseDecision.Accept);

        when(requestRepository.findById(55L)).thenReturn(Optional.of(request));
        when(userService.getById(2L)).thenReturn(freezer);

        assertThatThrownBy(() -> requestService.denyRequest(new DenyRequestCommand(55L, 2L)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already been decided");
    }
}
