package at.spengergasse.sj2526pos1javaseed.security;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Service
public class OidcLogoutRedirectService {
    @Value("${app.oidc.logout-url:http://localhost:8081/realms/bsb/protocol/openid-connect/logout}")
    private String logoutUrl;

    @Value("${spring.security.oauth2.client.registration.oidc.client-id:bsb-web}")
    private String clientId;

    public String loginRedirect(Authentication authentication, HttpServletRequest request) {
        var loginUrl = ServletUriComponentsBuilder.fromRequest(request)
                .replacePath(request.getContextPath() + "/oauth2/authorization/oidc")
                .replaceQuery(null)
                .build()
                .toUriString();

        var redirect = logoutUrl + "?client_id=" + encode(clientId) + "&post_logout_redirect_uri=" + encode(loginUrl);
        if (authentication != null && authentication.getPrincipal() instanceof OidcUser oidcUser) {
            redirect += "&id_token_hint=" + encode(oidcUser.getIdToken().getTokenValue());
        }
        return redirect;
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
