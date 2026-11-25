package at.spengergasse.sj2526pos1javaseed.services;

import at.spengergasse.sj2526pos1javaseed.commands.ApproveEditRequestCommand;
import at.spengergasse.sj2526pos1javaseed.commands.CreateEditRequestCommand;
import at.spengergasse.sj2526pos1javaseed.commands.DenyRequestCommand;
import at.spengergasse.sj2526pos1javaseed.domain.Profile;
import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.match.Match;
import at.spengergasse.sj2526pos1javaseed.domain.request.EditRequest;
import at.spengergasse.sj2526pos1javaseed.domain.request.LockSetRequest;
import at.spengergasse.sj2526pos1javaseed.domain.request.Request;
import at.spengergasse.sj2526pos1javaseed.domain.response.ResponseDecision;
import at.spengergasse.sj2526pos1javaseed.persistance.repositories.RequestRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class RequestService {
    private final RequestRepository requestRepository;
    private final UserService userService;
    private final ProfileService profileService;

    @Transactional
    public EditRequest createEditRequest(CreateEditRequestCommand command) {
        Objects.requireNonNull(command, "command");

        var sender = userService.getById(command.senderId());
        var profile = profileService.getByReference(command.profileId());

        if (!User.sameIdentity(profile.getUser(), sender)) {
            throw new IllegalArgumentException("Only the profile owner can request changes");
        }
        if (profile.getFreezer() == null) {
            throw new IllegalStateException("Profile has no freezer configured");
        }

        var receiver = profile.getFreezer();
        var request = new EditRequest();
        request.setSender(sender);
        request.setReceiver(receiver);
        request.setProfile(profile);
        request.setReason(command.reason());
        request.setNewState(new Match(Pattern.compile(command.pattern()), command.matchType()));

        var saved = requestRepository.save(request);
        log.info(
                "Created edit request (requestId={}, senderId={}, receiverId={}, profileId={})",
                saved.getId(),
                sender.getId(),
                receiver.getId(),
                command.profileId());
        return saved;
    }

    @Transactional
    public LockSetRequest createLockSetRequest(Long profileId, Long senderId, Long proposedFreezerId) {
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(senderId, "senderId");
        Objects.requireNonNull(proposedFreezerId, "proposedFreezerId");

        var profile = profileService.getByReference(profileId);
        var sender = userService.getById(senderId);

        if (!User.sameIdentity(profile.getUser(), sender)) {
            throw new IllegalArgumentException("Only the profile owner can send a freezer invitation");
        }
        if (profile.getFreezer() != null) {
            throw new IllegalStateException("Profile already has a freezer");
        }

        var receiver = userService.getById(proposedFreezerId);

        var request = new LockSetRequest();
        request.setSender(sender);
        request.setReceiver(receiver);
        request.setProfile(profile);

        var saved = requestRepository.save(request);
        log.info(
                "Created lock-set request (requestId={}, senderId={}, receiverId={}, profileId={})",
                saved.getId(),
                sender.getId(),
                receiver.getId(),
                profileId);
        return saved;
    }

    @Transactional(readOnly = true)
    public Request getByReference(Long id) {
        return requestRepository
                .findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Request not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<Request> listSentBy(Long senderId) {
        var sender = userService.getById(senderId);
        return requestRepository.findBySender(sender);
    }

    @Transactional(readOnly = true)
    public List<Request> listReceivedBy(Long receiverId) {
        var receiver = userService.getById(receiverId);
        return requestRepository.findByReceiver(receiver);
    }

    @Transactional
    public Profile approveEditRequest(ApproveEditRequestCommand command) {
        Objects.requireNonNull(command, "command");

        var request = getByReference(command.requestId());
        var approver = userService.getById(command.approverId());

        if (request.getDecision() != null) {
            throw new IllegalStateException("Request has already been decided");
        }
        if (!User.sameIdentity(request.getReceiver(), approver)) {
            throw new IllegalArgumentException("Only the request receiver can approve");
        }

        if (request instanceof LockSetRequest) {
            if (request.getProfile() == null || request.getProfile().getId() == null) {
                throw new IllegalStateException("Lock-set request is missing profile reference");
            }
            var updatedProfile = profileService.acceptFreezerInvitation(
                    request.getProfile().getId().id(), command.approverId());
            request.setDecision(ResponseDecision.Accept);
            requestRepository.save(request);
            log.info(
                    "Approved lock-set request (requestId={}, approverId={})",
                    command.requestId(),
                    command.approverId());
            return updatedProfile;
        }

        if (!(request instanceof EditRequest editRequest)) {
            throw new IllegalArgumentException("Request is not an edit request");
        }
        if (request.getProfile() == null) {
            throw new IllegalStateException("Request is missing a profile reference");
        }
        if (editRequest.getNewState() == null) {
            throw new IllegalStateException("Edit request is missing a new state");
        }

        var newState = editRequest.getNewState();
        if (request.getProfile().getId() == null || request.getProfile().getId().id() == null) {
            throw new IllegalStateException("Request is missing the profile id");
        }

        var updatedProfile = profileService.applyApprovedMatchChange(
                request.getProfile().getId().id(),
                command.approverId(),
                newState.getPattern().pattern(),
                newState.getMatchType());

        request.setDecision(ResponseDecision.Accept);
        requestRepository.save(request);
        log.info(
                "Approved edit request (requestId={}, approverId={}, profileId={})",
                command.requestId(),
                command.approverId(),
                request.getProfile().getId().id());
        return updatedProfile;
    }

    @Transactional
    public void denyRequest(DenyRequestCommand command) {
        Objects.requireNonNull(command, "command");

        var request = getByReference(command.requestId());
        var approver = userService.getById(command.approverId());

        if (request.getDecision() != null) {
            throw new IllegalStateException("Request has already been decided");
        }
        if (!User.sameIdentity(request.getReceiver(), approver)) {
            throw new IllegalArgumentException("Only the request receiver can deny");
        }

        request.setDecision(ResponseDecision.Deny);
        requestRepository.save(request);
        log.info("Denied request (requestId={}, approverId={})", command.requestId(), command.approverId());
    }
}
