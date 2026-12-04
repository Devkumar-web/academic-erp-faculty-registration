package edu.erp.faculty;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import static org.junit.jupiter.api.Assertions.*;

class RoleTest {
    @Test void onlyConfiguredVerifiedAccountIsAdmin() {
        assertEquals("ADMIN",SecurityConfig.roleFor("Admin@example.org",true,"admin@example.org"));
        assertEquals("USER",SecurityConfig.roleFor("user@example.org",true,"admin@example.org"));
        assertThrows(OAuth2AuthenticationException.class,()-> SecurityConfig.roleFor("admin@example.org",false,"admin@example.org"));
    }
}
