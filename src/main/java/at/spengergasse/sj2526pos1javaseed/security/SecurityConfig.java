package at.spengergasse.sj2526pos1javaseed.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri:}")
    private String jwtIssuerUri;

    @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri:}")
    private String jwtJwkSetUri;

    @Autowired(required = false)
    private ClientRegistrationRepository clientRegistrationRepository;

    @Autowired
    private OidcLogoutRedirectService oidcLogoutRedirectService;

    @Bean
    @Order(1)
    public SecurityFilterChain apiFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/api/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (!jwtIssuerUri.isBlank() || !jwtJwkSetUri.isBlank()) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()));
        } else {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        }

        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain webFilterChain(HttpSecurity http) throws Exception {
        http.headers(headers -> headers.frameOptions(fo -> fo.disable()));

        if (clientRegistrationRepository != null) {
            http.authorizeHttpRequests(
                            auth -> auth.requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/actuator/**", "/error")
                                    .permitAll()
                                    .anyRequest()
                                    .authenticated())
                    .oauth2Login(login ->
                            login.loginPage("/oauth2/authorization/oidc").defaultSuccessUrl("/ext/home", true))
                    .logout(logout -> logout.logoutSuccessHandler((request, response, authentication) ->
                            response.sendRedirect(oidcLogoutRedirectService.loginRedirect(authentication, request))));
        } else {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        }

        return http.build();
    }
}
