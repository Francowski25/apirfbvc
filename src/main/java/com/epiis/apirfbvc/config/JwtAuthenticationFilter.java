package com.epiis.apirfbvc.config;

import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import com.epiis.apirfbvc.repository.RepositoryUser;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String ROLE_USER = "ROLE_USER";

    private final JwtService jwtService;
    private final RepositoryUser repositoryUser;
    private final String authPathPrefix;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            RepositoryUser repositoryUser,
            @Value("${app.auth.path-prefix:/auth/}") String authPathPrefix) {
        this.jwtService = jwtService;
        this.repositoryUser = repositoryUser;
        this.authPathPrefix = authPathPrefix;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        String path = request.getServletPath();
        return path.startsWith(authPathPrefix);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        final String authHeader = request.getHeader(AUTH_HEADER);

        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        final String jwt = authHeader.substring(BEARER_PREFIX.length());

        try {
            final String tokenType = jwtService.extractType(jwt);
            if (!"access".equals(tokenType)) {
                filterChain.doFilter(request, response);
                return;
            }

            final String email = jwtService.extractUsername(jwt);

            if (email != null
                    && SecurityContextHolder.getContext().getAuthentication() == null
                    && jwtService.isTokenValid(jwt, email)) {

                String id = jwtService.extractIdUser(jwt);
                var user = id == null ? java.util.Optional.<com.epiis.apirfbvc.entity.EntityUser>empty()
                        : repositoryUser.findById(id).filter(account -> email.equals(account.getEmail())
                                && "activo".equalsIgnoreCase(account.getStatus()));
                if (user.isPresent()) {
                    List<SimpleGrantedAuthority> authorities = buildAuthorities(user.get().getRole());
                    var authToken = new UsernamePasswordAuthenticationToken(email, null, authorities);
                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                }
            }
        } catch (RuntimeException e) {
            LOGGER.debug("No se pudo autenticar el JWT ({})", e.getClass().getSimpleName());
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }

    private List<SimpleGrantedAuthority> buildAuthorities(String rawRole) {
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority(ROLE_USER));

        if (rawRole != null && !rawRole.trim().isEmpty()) {
            String normalized = Normalizer.normalize(rawRole, Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "")
                    .trim()
                    .toUpperCase(Locale.ROOT);
            if (!normalized.isEmpty()) {
                authorities.add(new SimpleGrantedAuthority("ROLE_" + normalized));
            }
        }
        return authorities;
    }
}