package com.epiis.apirfbvc.config;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

class JwtAuthenticationFilterTest {

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private JwtService jwtService() {
        JwtProperties props = new JwtProperties();
        props.setSecretKey("404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970");
        props.setTimeAuthMs(60000);
        props.setRefreshTimeMs(120000);
        return new JwtService(props);
    }

    @Test
    @DisplayName("PS-01: normaliza el rol del JWT a ROLE_ADMINISTRADOR")
    void asignaRolAdministradorNormalizado() throws Exception {
        JwtService jwtService = jwtService();
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, "/auth/");
        String token = jwtService.generateToken("u1", "admin@bvc.com", "administrador");

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/notification/login-summary");
        req.addHeader("Authorization", "Bearer " + token);

        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertTrue(auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMINISTRADOR")));
    }

    @Test
    @DisplayName("PS-02: usuario sin rol no recibe ROLE_ADMINISTRADOR")
    void usuarioSinRolNoRecibeRolAdmin() throws Exception {
        JwtService jwtService = jwtService();
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, "/auth/");
        String token = jwtService.generateToken("u2", "sinrol@bvc.com", null);

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/notification/login-summary");
        req.addHeader("Authorization", "Bearer " + token);

        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertFalse(auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMINISTRADOR")));
    }
}
