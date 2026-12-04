package com.doctorpointera.security;

import com.doctorpointera.dto.ApiError;
import com.doctorpointera.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Authenticates each request from the JWT found in the auth cookie (browser) or the
 * "Authorization: Bearer" header (API clients such as Postman).
 *
 * <ul>
 *   <li>Invalid / expired tokens are ignored (request continues anonymous => 401 if the route is protected).</li>
 *   <li>The role is read from the database, not from the token, so a role change or a deleted account
 *       takes effect immediately.</li>
 *   <li>CSRF defence in depth: a state-changing request authenticated by cookie must carry the
 *       custom header {@code X-Requested-With}, which a cross-site form cannot send.</li>
 * </ul>
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {
    public static final String CSRF_HEADER = "X-Requested-With";
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    private final JwtService jwtService;
    private final AuthCookies cookies;
    private final UserRepository users;
    private final ObjectMapper mapper;

    public JwtAuthFilter(JwtService jwtService, AuthCookies cookies, UserRepository users, ObjectMapper mapper) {
        this.jwtService = jwtService;
        this.cookies = cookies;
        this.users = users;
        this.mapper = mapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        Optional<String> token;
        boolean fromCookie = false;
        if (header != null && header.startsWith("Bearer ")) {
            token = Optional.of(header.substring(7).trim());
        } else {
            token = cookies.read(request);
            fromCookie = token.isPresent();
        }

        if (fromCookie && !SAFE_METHODS.contains(request.getMethod()) && request.getHeader(CSRF_HEADER) == null) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            mapper.writeValue(response.getOutputStream(),
                    ApiError.of(403, "Forbidden", "Missing " + CSRF_HEADER + " header"));
            return;
        }

        token.flatMap(jwtService::parseUserId)
                .flatMap(users::findById)
                .ifPresent(user -> {
                    var principal = new AuthUser(user.getId(), user.getEmail(), user.getRole());
                    var auth = new UsernamePasswordAuthenticationToken(principal, null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
                    auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                });

        chain.doFilter(request, response);
    }
}
