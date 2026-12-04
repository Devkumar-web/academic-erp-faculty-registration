package edu.erp.faculty;

import java.util.List;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

@Configuration
class SecurityConfig {
    static String roleFor(String email, Boolean verified, String admin) {
        if (!Boolean.TRUE.equals(verified) || email == null || email.isBlank()) {
            throw new OAuth2AuthenticationException(new OAuth2Error("unverified_email"));
        }
        return admin.trim().equalsIgnoreCase(email) ? "ADMIN" : "USER";
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, @Value("${app.admin-email}") String admin) throws Exception {
        var google = new OidcUserService();
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/index.html", "/assets/**", "/favicon.ico", "/error", "/api/session", "/actuator/health",
                        "/oauth2/**", "/login/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/catalog").authenticated()
                .requestMatchers("/api/faculty", "/api/faculty/**").hasRole("ADMIN")
                .anyRequest().denyAll())
            .exceptionHandling(errors -> errors.defaultAuthenticationEntryPointFor(
                (req, res, ex) -> res.sendError(HttpServletResponse.SC_UNAUTHORIZED),
                new AntPathRequestMatcher("/api/**")))
            .oauth2Login(login -> login.userInfoEndpoint(info -> info.oidcUserService(request -> {
                var user = google.loadUser(request);
                String role = roleFor(user.getEmail(), user.getEmailVerified(), admin);
                return new DefaultOidcUser(List.of(new SimpleGrantedAuthority("ROLE_" + role)),
                        user.getIdToken(), user.getUserInfo(), "email");
            })).defaultSuccessUrl("/", true).failureUrl("/?login=failed"))
            .logout(logout -> logout.logoutSuccessHandler((req, res, auth) -> res.setStatus(204)));
        return http.build();
    }
}
