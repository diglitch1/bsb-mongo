package at.spengergasse.sj2526pos1javaseed.presentation.web;

import at.spengergasse.sj2526pos1javaseed.commands.ApproveEditRequestCommand;
import at.spengergasse.sj2526pos1javaseed.commands.CreateEditRequestCommand;
import at.spengergasse.sj2526pos1javaseed.commands.CreateProfileCommand;
import at.spengergasse.sj2526pos1javaseed.commands.CreateProfileCommand.MatchInput;
import at.spengergasse.sj2526pos1javaseed.commands.CreateUserCommand;
import at.spengergasse.sj2526pos1javaseed.commands.DeleteProfileCommand;
import at.spengergasse.sj2526pos1javaseed.commands.DenyRequestCommand;
import at.spengergasse.sj2526pos1javaseed.commands.UpdateProfileCommand;
import at.spengergasse.sj2526pos1javaseed.commands.UpdateUserCommand;
import at.spengergasse.sj2526pos1javaseed.domain.Profile;
import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.match.MatchType;
import at.spengergasse.sj2526pos1javaseed.security.OidcLogoutRedirectService;
import at.spengergasse.sj2526pos1javaseed.services.ProfileService;
import at.spengergasse.sj2526pos1javaseed.services.RequestService;
import at.spengergasse.sj2526pos1javaseed.services.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Controller
@RequestMapping("/ext")
@RequiredArgsConstructor
public class ExtensionViewController {
    private static final String CURRENT_USER_ID_SESSION_KEY = "bsbCurrentUserId";

    private final UserService userService;
    private final ProfileService profileService;
    private final RequestService requestService;
    private final OidcLogoutRedirectService oidcLogoutRedirectService;

    @ModelAttribute("notificationCount")
    public long notificationCount(Authentication authentication) {
        if (authentication == null) return 0;
        try {
            var user = currentUser(authentication);
            return requestService.listReceivedBy(user.getId()).stream()
                    .filter(r -> r.getDecision() == null)
                    .count();
        } catch (Exception e) {
            return 0;
        }
    }

    @GetMapping("/home")
    public String home(Authentication authentication, Model model) {
        var user = currentUser(authentication);
        var profiles = profileService.listByUser(Pageable.ofSize(5), user.getId());
        var pendingRequests = requestService.listReceivedBy(user.getId()).stream()
                .filter(r -> r.getDecision() == null)
                .toList();
        model.addAttribute("user", user);
        model.addAttribute("profiles", profiles);
        model.addAttribute("pendingRequests", pendingRequests);
        return "extension/home";
    }

    @GetMapping("/profiles")
    public String profiles(
            Authentication authentication,
            Pageable pageable,
            Model model,
            @RequestParam(required = false) String freezerError) {
        var user = currentUser(authentication);
        var profiles = profileService.listByUser(pageable, user.getId());
        model.addAttribute("user", user);
        model.addAttribute("profiles", profiles);
        model.addAttribute("matchTypes", MatchType.values());
        model.addAttribute("freezerError", freezerError);
        return "extension/profiles";
    }

    @GetMapping("/profiles/{id}")
    public String profileDetail(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean requestSent,
            @RequestParam(required = false) String freezerError,
            Model model) {
        var profile = profileService.getByReference(id);
        model.addAttribute("profile", profile);
        model.addAttribute("matchTypes", MatchType.values());
        model.addAttribute("requestSent", requestSent);
        model.addAttribute("freezerError", freezerError);
        return "extension/profile";
    }

    @GetMapping("/users")
    public String users(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "false") boolean showAll,
            Model model) {
        var pageable = showAll ? Pageable.ofSize(100) : Pageable.ofSize(10);
        var users = hasText(search) ? userService.search(search, pageable) : userService.list(pageable);
        model.addAttribute("users", users);
        model.addAttribute("search", search);
        model.addAttribute("showAll", showAll);
        model.addAttribute("hasMoreUsers", users.hasNext());
        return "extension/users";
    }

    @PostMapping("/users")
    public String createUser(@RequestParam String username) {
        userService.create(new CreateUserCommand(username));
        return "redirect:/ext/users";
    }

    @GetMapping("/requests")
    public String requests(Authentication authentication, Model model) {
        var user = currentUser(authentication);
        var sent = requestService.listSentBy(user.getId());
        var received = requestService.listReceivedBy(user.getId());
        model.addAttribute("sent", sent);
        model.addAttribute("received", received);
        return "extension/requests";
    }

    @GetMapping("/account")
    public String account(
            Authentication authentication, @RequestParam(defaultValue = "false") boolean updated, Model model) {
        var user = currentUser(authentication);
        model.addAttribute("user", user);
        model.addAttribute("updated", updated);
        return "extension/account";
    }

    @PostMapping("/account")
    public String updateAccount(Authentication authentication, @RequestParam String username) {
        var user = currentUser(authentication);
        var updated = userService.update(user.getId(), new UpdateUserCommand(username.trim()));
        rememberCurrentUser(updated);
        refreshStringAuthentication(authentication, updated);
        return "redirect:/ext/account?updated=true";
    }

    @PostMapping("/account/delete")
    public String deleteAccount(
            Authentication authentication,
            @RequestParam(required = false) String confirmDelete,
            HttpServletRequest request,
            HttpServletResponse response) {
        var user = currentUser(authentication);
        if (!"delete".equals(confirmDelete)) {
            throw new IllegalArgumentException("Account deletion must be confirmed");
        }

        userService.delete(user.getId());
        clearCurrentUserSession();
        new SecurityContextLogoutHandler().logout(request, response, authentication);
        return "redirect:" + oidcLogoutRedirectService.loginRedirect(authentication, request);
    }

    @PostMapping("/profiles")
    public String createProfile(
            Authentication authentication,
            @RequestParam(required = false) String freezerUsername,
            @RequestParam String redirect,
            @RequestParam(required = false) String pattern,
            @RequestParam(defaultValue = "BlackList") MatchType matchType) {

        var user = currentUser(authentication);
        var matches = new ArrayList<MatchInput>();
        if (hasText(pattern)) {
            matches.add(new MatchInput(pattern.trim(), matchType));
        }

        Long freezerId = null;
        if (hasText(freezerUsername)) {
            try {
                var freezer = userService.findByUsername(freezerUsername.trim());
                if (freezer == null) {
                    return "redirect:/ext/profiles?freezerError=User+not+found%3A+" + freezerUsername.trim();
                }
                freezerId = freezer.getId();
            } catch (IllegalArgumentException e) {
                return "redirect:/ext/profiles?freezerError=User+not+found%3A+" + freezerUsername.trim();
            }
        }

        profileService.create(new CreateProfileCommand(user.getId(), freezerId, matches, redirect));
        return "redirect:/ext/profiles";
    }

    @PostMapping("/profiles/{id}/freezer")
    public String setFreezer(
            @PathVariable Long id, Authentication authentication, @RequestParam String freezerUsername) {
        var user = currentUser(authentication);
        var trimmed = freezerUsername.trim();
        try {
            var freezer = userService.findByUsername(trimmed);
            if (freezer == null) {
                return "redirect:/ext/profiles/" + id + "?freezerError=User+not+found%3A+" + trimmed;
            }
            requestService.createLockSetRequest(id, user.getId(), freezer.getId());
        } catch (IllegalArgumentException | jakarta.persistence.EntityNotFoundException e) {
            return "redirect:/ext/profiles/" + id + "?freezerError=" + trimmed;
        }
        return "redirect:/ext/profiles/" + id;
    }

    @PostMapping("/profiles/{id}/redirect")
    public String updateRedirect(@PathVariable Long id, Authentication authentication, @RequestParam String redirect) {
        var user = currentUser(authentication);
        var profile = profileService.getByReference(id);
        profileService.update(new UpdateProfileCommand(id, user.getId(), toUpdateInputs(profile), redirect));
        return "redirect:/ext/profiles/" + id;
    }

    @PostMapping("/profiles/{id}/rules")
    public String addRule(
            @PathVariable Long id,
            Authentication authentication,
            @RequestParam String pattern,
            @RequestParam MatchType matchType,
            @RequestParam(required = false) String reason) {

        var user = currentUser(authentication);
        var profile = profileService.getByReference(id);
        var trimmedPattern = pattern.trim();
        if (trimmedPattern.isBlank()) {
            throw new IllegalArgumentException("Rule pattern must not be blank");
        }

        if (profile.getFreezer() == null) {
            var matches = toUpdateInputs(profile);
            matches.removeIf(match -> match.pattern().equals(trimmedPattern));
            matches.add(new UpdateProfileCommand.MatchInput(trimmedPattern, matchType));
            profileService.update(new UpdateProfileCommand(id, user.getId(), matches, profile.getRedirect()));
        } else {
            requestService.createEditRequest(
                    new CreateEditRequestCommand(user.getId(), id, trimmedPattern, matchType, reason));
            return "redirect:/ext/profiles/" + id + "?requestSent=true";
        }

        return "redirect:/ext/profiles/" + id;
    }

    @PostMapping("/profiles/{id}/delete")
    public String deleteProfile(@PathVariable Long id, Authentication authentication) {
        var user = currentUser(authentication);
        profileService.delete(new DeleteProfileCommand(id, user.getId()));
        return "redirect:/ext/profiles";
    }

    @PostMapping("/requests/{id}/approve")
    public String approveRequest(@PathVariable Long id, Authentication authentication) {
        var user = currentUser(authentication);
        requestService.approveEditRequest(new ApproveEditRequestCommand(id, user.getId()));
        return "redirect:/ext/requests";
    }

    @PostMapping("/requests/{id}/deny")
    public String denyRequest(@PathVariable Long id, Authentication authentication) {
        var user = currentUser(authentication);
        requestService.denyRequest(new DenyRequestCommand(id, user.getId()));
        return "redirect:/ext/requests";
    }

    @ResponseBody
    @GetMapping("/api/blocking-rules")
    public List<Map<String, Object>> blockingRules(Authentication authentication) {
        var user = currentUser(authentication);
        return profileService.listByUser(Pageable.ofSize(50), user.getId()).stream()
                .map(profile -> {
                    Map<String, Object> profileMap = new LinkedHashMap<>();
                    profileMap.put("redirect", profile.getRedirect());
                    profileMap.put(
                            "rules",
                            profile.getMatches() == null
                                    ? List.of()
                                    : profile.getMatches().stream()
                                            .map(match -> {
                                                Map<String, Object> matchMap = new LinkedHashMap<>();
                                                matchMap.put(
                                                        "pattern",
                                                        match.getPattern().pattern());
                                                matchMap.put(
                                                        "type",
                                                        match.getMatchType().name());
                                                return matchMap;
                                            })
                                            .toList());
                    return profileMap;
                })
                .toList();
    }

    private User currentUser(Authentication authentication) {
        if (authentication == null) {
            throw new IllegalStateException("Not authenticated");
        }
        var principal = authentication.getPrincipal();
        String username =
                switch (principal) {
                    case OidcUser oidcUser -> {
                        var preferred = oidcUser.getPreferredUsername();
                        yield (preferred != null && !preferred.isBlank()) ? preferred : oidcUser.getEmail();
                    }
                    case String name -> name;
                    default -> throw new IllegalStateException("Unsupported principal type: " + principal.getClass());
                };
        var user = userService.findByUsername(username);
        if (user == null) {
            var sessionUser = currentSessionUser();
            if (sessionUser != null) {
                return sessionUser;
            }
            throw new IllegalStateException("No local user for authenticated principal: " + username);
        }
        rememberCurrentUser(user);
        return user;
    }

    private List<UpdateProfileCommand.MatchInput> toUpdateInputs(Profile profile) {
        if (profile.getMatches() == null) {
            return new ArrayList<>();
        }

        return profile.getMatches().stream()
                .map(match ->
                        new UpdateProfileCommand.MatchInput(match.getPattern().pattern(), match.getMatchType()))
                .collect(ArrayList::new, ArrayList::add, ArrayList::addAll);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private void refreshStringAuthentication(Authentication authentication, User updated) {
        if (!(authentication instanceof UsernamePasswordAuthenticationToken)) {
            return;
        }

        var refreshed = new UsernamePasswordAuthenticationToken(
                updated.getUsername().username(), authentication.getCredentials(), authentication.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(refreshed);
    }

    private void rememberCurrentUser(User user) {
        var session = currentSession(false);
        if (session != null) {
            session.setAttribute(CURRENT_USER_ID_SESSION_KEY, user.getId());
        }
    }

    private User currentSessionUser() {
        var session = currentSession(false);
        if (session == null) {
            return null;
        }

        var userId = session.getAttribute(CURRENT_USER_ID_SESSION_KEY);
        if (!(userId instanceof Long id)) {
            return null;
        }

        return userService.getById(id);
    }

    private void clearCurrentUserSession() {
        var session = currentSession(false);
        if (session != null) {
            session.removeAttribute(CURRENT_USER_ID_SESSION_KEY);
        }
    }

    private HttpSession currentSession(boolean create) {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return null;
        }
        return attributes.getRequest().getSession(create);
    }
}
