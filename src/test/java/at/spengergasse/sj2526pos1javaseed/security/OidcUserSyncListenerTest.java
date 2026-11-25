package at.spengergasse.sj2526pos1javaseed.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.Username;
import at.spengergasse.sj2526pos1javaseed.persistance.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

class OidcUserSyncListenerTest {
    private final UserRepository userRepository = mock(UserRepository.class);
    private final OidcUserSyncListener listener = new OidcUserSyncListener(userRepository);

    @Test
    void storesMissingOidcUserByPreferredUsername() {
        var oidcUser = oidcUser("test1", "test1@example.com");
        when(userRepository.findByUsername(new Username("test1"))).thenReturn(null);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        listener.onApplicationEvent(successEvent(oidcUser));

        verify(userRepository).save(argThat(user -> user.getUsername().equals(new Username("test1"))));
    }

    @Test
    void doesNotDuplicateExistingOidcUser() {
        var oidcUser = oidcUser("test1", "test1@example.com");
        var existing = User.builder().id(1L).username(new Username("test1")).build();
        when(userRepository.findByUsername(new Username("test1"))).thenReturn(existing);

        listener.onApplicationEvent(successEvent(oidcUser));

        verify(userRepository, never()).save(org.mockito.ArgumentMatchers.any(User.class));
    }

    private AuthenticationSuccessEvent successEvent(OidcUser oidcUser) {
        var authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(oidcUser);
        return new AuthenticationSuccessEvent(authentication);
    }

    private OidcUser oidcUser(String preferredUsername, String email) {
        var oidcUser = mock(OidcUser.class);
        when(oidcUser.getPreferredUsername()).thenReturn(preferredUsername);
        when(oidcUser.getEmail()).thenReturn(email);
        when(oidcUser.getSubject()).thenReturn("subject");
        return oidcUser;
    }
}
