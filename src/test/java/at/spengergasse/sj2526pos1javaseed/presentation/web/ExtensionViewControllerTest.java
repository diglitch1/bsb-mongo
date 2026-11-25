package at.spengergasse.sj2526pos1javaseed.presentation.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import at.spengergasse.sj2526pos1javaseed.commands.CreateEditRequestCommand;
import at.spengergasse.sj2526pos1javaseed.commands.CreateProfileCommand;
import at.spengergasse.sj2526pos1javaseed.commands.UpdateProfileCommand;
import at.spengergasse.sj2526pos1javaseed.commands.UpdateUserCommand;
import at.spengergasse.sj2526pos1javaseed.domain.Profile;
import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.Username;
import at.spengergasse.sj2526pos1javaseed.domain.match.Match;
import at.spengergasse.sj2526pos1javaseed.domain.match.MatchType;
import at.spengergasse.sj2526pos1javaseed.domain.request.EditRequest;
import at.spengergasse.sj2526pos1javaseed.domain.request.Request;
import at.spengergasse.sj2526pos1javaseed.security.OidcLogoutRedirectService;
import at.spengergasse.sj2526pos1javaseed.services.ProfileService;
import at.spengergasse.sj2526pos1javaseed.services.RequestService;
import at.spengergasse.sj2526pos1javaseed.services.UserService;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.SliceImpl;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.ui.Model;
import org.springframework.validation.support.BindingAwareModelMap;

@WebMvcTest(ExtensionViewController.class)
class ExtensionViewControllerTest {
    @Autowired
    private ExtensionViewController controller;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private ProfileService profileService;

    @MockitoBean
    private RequestService requestService;

    @MockitoBean
    private OidcLogoutRedirectService oidcLogoutRedirectService;

    private static User testUser() {
        return User.builder().id(5L).username(new Username("testuser")).build();
    }

    private static Authentication authAs(User user) {
        return new UsernamePasswordAuthenticationToken(user.getUsername().username(), null);
    }

    @Test
    void home_shows_pending_requests_and_profiles() {
        var user = testUser();
        var profile = Profile.builder()
                .id(new Profile.ProfileId(10L))
                .user(user)
                .redirect("https://example.com")
                .matches(List.of())
                .build();
        var pending = new Request();
        pending.setSender(User.builder().id(8L).username(new Username("other")).build());
        pending.setReceiver(user);
        pending.setReason("Need it for school");
        var denied = new Request();
        denied.setSender(User.builder().id(8L).username(new Username("other")).build());
        denied.setReceiver(user);
        denied.setReason("Nope");
        denied.setDecision(at.spengergasse.sj2526pos1javaseed.domain.response.ResponseDecision.Deny);

        when(userService.findByUsername("testuser")).thenReturn(user);
        when(profileService.listByUser(Pageable.ofSize(5), 5L))
                .thenReturn(new SliceImpl<>(List.of(profile), PageRequest.of(0, 5), false));
        when(requestService.listReceivedBy(5L)).thenReturn(List.of(pending, denied));

        Model model = new BindingAwareModelMap();
        var viewName = controller.home(authAs(user), model);

        assertThat(viewName).isEqualTo("extension/home");
        assertThat(model.getAttribute("user")).isEqualTo(user);
        assertThat(model.getAttribute("profiles")).isNotNull();
        assertThat(model.getAttribute("pendingRequests")).asList().hasSize(1);

        verify(userService).findByUsername("testuser");
        verify(profileService).listByUser(Pageable.ofSize(5), 5L);
        verify(requestService).listReceivedBy(5L);
    }

    @Test
    void profiles_lists_user_profiles() {
        var user = testUser();
        var profile = Profile.builder()
                .id(new Profile.ProfileId(10L))
                .user(user)
                .redirect("https://example.com")
                .matches(List.of())
                .build();
        when(userService.findByUsername("testuser")).thenReturn(user);
        when(profileService.listByUser(any(), eq(5L)))
                .thenReturn(new SliceImpl<>(List.of(profile), PageRequest.of(0, 10), false));

        Model model = new BindingAwareModelMap();
        var viewName = controller.profiles(authAs(user), PageRequest.of(0, 10), model, null);

        assertThat(viewName).isEqualTo("extension/profiles");
        assertThat(model.getAttribute("user")).isEqualTo(user);
        assertThat(model.getAttribute("profiles")).isNotNull();
        assertThat(model.getAttribute("matchTypes")).isNotNull();
    }

    @Test
    void profileDetail_shows_profile_and_request_flag() {
        var owner = testUser();
        var profile = Profile.builder()
                .id(new Profile.ProfileId(10L))
                .user(owner)
                .redirect("https://example.com")
                .matches(List.of())
                .build();
        when(profileService.getByReference(10L)).thenReturn(profile);

        Model model = new BindingAwareModelMap();
        var viewName = controller.profileDetail(10L, true, null, model);

        assertThat(viewName).isEqualTo("extension/profile");
        assertThat(model.getAttribute("profile")).isEqualTo(profile);
        assertThat(model.getAttribute("requestSent")).isEqualTo(true);
        assertThat(model.getAttribute("matchTypes")).isNotNull();

        verify(profileService).getByReference(10L);
    }

    @Test
    void requests_shows_received_and_sent_requests() {
        var user = testUser();
        var sender = User.builder().id(8L).username(new Username("other")).build();
        var received = new Request();
        received.setSender(sender);
        received.setReceiver(user);
        received.setReason("Need it");
        var sent = new Request();
        sent.setSender(user);
        sent.setReceiver(sender);
        sent.setReason("Please");

        when(userService.findByUsername("testuser")).thenReturn(user);
        when(requestService.listReceivedBy(5L)).thenReturn(List.of(received));
        when(requestService.listSentBy(5L)).thenReturn(List.of(sent));

        Model model = new BindingAwareModelMap();
        var viewName = controller.requests(authAs(user), model);

        assertThat(viewName).isEqualTo("extension/requests");
        assertThat(model.getAttribute("received")).asList().hasSize(1);
        assertThat(model.getAttribute("sent")).asList().hasSize(1);
    }

    @Test
    void account_shows_current_user_details() {
        var user = testUser();
        when(userService.findByUsername("testuser")).thenReturn(user);

        Model model = new BindingAwareModelMap();
        var viewName = controller.account(authAs(user), false, model);

        assertThat(viewName).isEqualTo("extension/account");
        assertThat(model.getAttribute("user")).isEqualTo(user);
        assertThat(model.getAttribute("updated")).isEqualTo(false);
    }

    @Test
    void updateAccount_updates_current_user_and_redirects() {
        var user = testUser();
        var updated = User.builder().id(5L).username(new Username("new_user")).build();
        when(userService.findByUsername("testuser")).thenReturn(user);
        when(userService.update(eq(5L), any(UpdateUserCommand.class))).thenReturn(updated);

        var viewName = controller.updateAccount(authAs(user), "  new_user  ");

        assertThat(viewName).isEqualTo("redirect:/ext/account?updated=true");
        verify(userService).update(eq(5L), argThat(command -> command.username().equals("new_user")));
    }

    @Test
    void deleteAccount_deletes_current_user_when_confirmed() {
        var user = testUser();
        var authentication = authAs(user);
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        when(userService.findByUsername("testuser")).thenReturn(user);
        when(oidcLogoutRedirectService.loginRedirect(eq(authentication), eq(request)))
                .thenReturn("http://localhost:8081/logout");

        var viewName = controller.deleteAccount(authentication, "delete", request, response);

        assertThat(viewName).isEqualTo("redirect:http://localhost:8081/logout");
        verify(userService).delete(5L);
    }

    @Test
    void createProfile_creates_initial_match_and_redirects() {
        var user = testUser();
        var freezer = User.builder().id(8L).username(new Username("freezer")).build();
        var profile = Profile.builder()
                .id(new Profile.ProfileId(10L))
                .user(user)
                .freezer(freezer)
                .redirect("https://example.com")
                .matches(List.of())
                .build();
        when(userService.findByUsername("testuser")).thenReturn(user);
        when(userService.findByUsername("freezer")).thenReturn(freezer);
        when(profileService.create(any(CreateProfileCommand.class))).thenReturn(profile);

        var viewName = controller.createProfile(
                authAs(user), "freezer", "https://example.com", "  .*tiktok\\.com.*  ", MatchType.BlackList);

        assertThat(viewName).isEqualTo("redirect:/ext/profiles");
        verify(profileService)
                .create(argThat(arg -> arg.userId().equals(5L)
                        && arg.freezerId().equals(8L)
                        && arg.redirect().equals("https://example.com")
                        && arg.matches().size() == 1
                        && arg.matches().get(0).pattern().equals(".*tiktok\\.com.*")
                        && arg.matches().get(0).matchType() == MatchType.BlackList));
    }

    @Test
    void createProfile_withoutPattern_still_redirects() {
        var user = testUser();
        var profile = Profile.builder()
                .id(new Profile.ProfileId(10L))
                .user(user)
                .redirect("https://example.com")
                .matches(List.of())
                .build();
        when(userService.findByUsername("testuser")).thenReturn(user);
        when(profileService.create(any(CreateProfileCommand.class))).thenReturn(profile);

        var viewName = controller.createProfile(authAs(user), null, "https://example.com", "   ", MatchType.BlackList);

        assertThat(viewName).isEqualTo("redirect:/ext/profiles");
        verify(profileService).create(argThat(arg -> arg.matches().isEmpty()));
    }

    @Test
    void addRule_withoutFreezer_updates_profile_directly() {
        var user = testUser();
        var profile = Profile.builder()
                .id(new Profile.ProfileId(10L))
                .user(user)
                .redirect("https://example.com")
                .matches(List.of(new Match(Pattern.compile(".*\\.tiktok\\.com"), MatchType.BlackList)))
                .build();
        when(userService.findByUsername("testuser")).thenReturn(user);
        when(profileService.getByReference(10L)).thenReturn(profile);
        when(profileService.update(any(UpdateProfileCommand.class))).thenReturn(profile);

        var viewName = controller.addRule(10L, authAs(user), "  .*\\.instagram\\.com  ", MatchType.BlackList, null);

        assertThat(viewName).isEqualTo("redirect:/ext/profiles/10");
        verify(profileService)
                .update(argThat(arg -> arg.profileId().equals(10L)
                        && arg.actorId().equals(5L)
                        && arg.redirect().equals("https://example.com")
                        && arg.matches().stream()
                                .map(UpdateProfileCommand.MatchInput::pattern)
                                .toList()
                                .contains(".*\\.instagram\\.com")));
    }

    @Test
    void addRule_withFreezer_creates_request_and_marks_sent() {
        var user = testUser();
        var freezer = User.builder().id(8L).username(new Username("freezer")).build();
        var profile = Profile.builder()
                .id(new Profile.ProfileId(10L))
                .user(user)
                .freezer(freezer)
                .redirect("https://example.com")
                .matches(List.of(new Match(Pattern.compile(".*\\.tiktok\\.com"), MatchType.BlackList)))
                .build();
        when(userService.findByUsername("testuser")).thenReturn(user);
        when(profileService.getByReference(10L)).thenReturn(profile);
        var editRequest = new EditRequest();
        editRequest.setSender(user);
        editRequest.setReceiver(freezer);
        editRequest.setProfile(profile);
        editRequest.setReason("for school");
        editRequest.setNewState(new Match(Pattern.compile(".*\\.youtube\\.com"), MatchType.WhiteList));
        when(requestService.createEditRequest(any(CreateEditRequestCommand.class)))
                .thenReturn(editRequest);

        var viewName =
                controller.addRule(10L, authAs(user), "  .*\\.youtube\\.com  ", MatchType.WhiteList, "for school");

        assertThat(viewName).isEqualTo("redirect:/ext/profiles/10?requestSent=true");
        verify(requestService)
                .createEditRequest(argThat(arg -> arg.senderId().equals(5L)
                        && arg.profileId().equals(10L)
                        && arg.pattern().equals(".*\\.youtube\\.com")
                        && arg.matchType() == MatchType.WhiteList
                        && arg.reason().equals("for school")));
    }

    @Test
    void approveRequest_redirects_to_requests() {
        var user = testUser();
        var profile = Profile.builder()
                .id(new Profile.ProfileId(10L))
                .user(user)
                .redirect("https://example.com")
                .matches(List.of())
                .build();
        when(userService.findByUsername("testuser")).thenReturn(user);
        when(requestService.approveEditRequest(any())).thenReturn(profile);

        var viewName = controller.approveRequest(1L, authAs(user));

        assertThat(viewName).isEqualTo("redirect:/ext/requests");
        verify(requestService).approveEditRequest(any());
    }

    @Test
    void denyRequest_redirects_to_requests() {
        var user = testUser();
        when(userService.findByUsername("testuser")).thenReturn(user);

        assertThat(controller.denyRequest(1L, authAs(user))).isEqualTo("redirect:/ext/requests");
        verify(requestService).denyRequest(any());
    }

    @Test
    void blockingRules_returns_redirect_configuration() {
        var user = testUser();
        var profile = Profile.builder()
                .id(new Profile.ProfileId(10L))
                .user(user)
                .redirect("https://example.com")
                .matches(List.of(
                        new Match(Pattern.compile(".*\\.tiktok\\.com"), MatchType.BlackList),
                        new Match(Pattern.compile(".*\\.example\\.com"), MatchType.WhiteList)))
                .build();
        when(userService.findByUsername("testuser")).thenReturn(user);
        when(profileService.listByUser(Pageable.ofSize(50), 5L))
                .thenReturn(new SliceImpl<>(List.of(profile), PageRequest.of(0, 50), false));

        var result = controller.blockingRules(authAs(user));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("redirect")).isEqualTo("https://example.com");
        assertThat(result.get(0).get("rules")).isInstanceOf(List.class);

        var rules = (List<?>) result.get(0).get("rules");
        assertThat(rules).hasSize(2);
        var firstRule = (Map<?, ?>) rules.get(0);
        assertThat(firstRule.get("pattern")).isEqualTo(".*\\.tiktok\\.com");
        assertThat(firstRule.get("type")).isEqualTo("BlackList");
    }
}
