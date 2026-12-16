package SkillSpike.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/** Reads "Authorization: Bearer <jwt>" and, if valid, marks the request as authenticated. */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    /** Request attribute read by the entry point to explain why a request was rejected. */
    public static final String AUTH_ERROR_ATTR = "skillspike.authError";

    private final JwtService jwtService;
    private final UserStatusCache userStatus;

    public JwtAuthFilter(JwtService jwtService, UserStatusCache userStatus) {
        this.jwtService = jwtService;
        this.userStatus = userStatus;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            try {
                AuthUser parsed = jwtService.parse(header.substring(7).trim());
                var role = userStatus.currentRole(parsed.id());
                if (role.isEmpty()) {
                    request.setAttribute(AUTH_ERROR_ATTR, "Account no longer exists");
                } else {
                    // Use the current role, so demoted admins lose access right away.
                    AuthUser user = new AuthUser(parsed.id(), parsed.username(), role.get());
                    var auth = new UsernamePasswordAuthenticationToken(user, null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name())));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            } catch (ExpiredJwtException e) {
                request.setAttribute(AUTH_ERROR_ATTR, "Token expired, please log in again");
            } catch (JwtException | IllegalArgumentException e) {
                request.setAttribute(AUTH_ERROR_ATTR, "Invalid token");
            }
        }
        chain.doFilter(request, response);
    }
}
