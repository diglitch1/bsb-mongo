package at.spengergasse.sj2526pos1javaseed.security;

import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.Username;
import at.spengergasse.sj2526pos1javaseed.persistance.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationListener;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class OidcUserSyncListener implements ApplicationListener<AuthenticationSuccessEvent> {

    private final UserRepository userRepository;

    @Override
    @Transactional
    public void onApplicationEvent(AuthenticationSuccessEvent event) {
        if (!(event.getAuthentication().getPrincipal() instanceof OidcUser oidcUser)) {
            return;
        }

        var preferred = oidcUser.getPreferredUsername();
        var username = (preferred != null && !preferred.isBlank()) ? preferred : oidcUser.getEmail();

        if (username == null || username.isBlank()) {
            log.warn(
                    "OIDC subject '{}' has no preferred_username or email claim — skipping user sync",
                    oidcUser.getSubject());
            return;
        }

        var existing = userRepository.findByUsername(new Username(username));
        if (existing == null) {
            var user = userRepository.save(
                    User.builder().username(new Username(username)).build());
            log.info("Auto-provisioned user '{}' from OIDC login (id={})", username, user.getId());
        } else {
            log.debug("OIDC user '{}' already exists in DB (id={})", username, existing.getId());
        }
    }
}
