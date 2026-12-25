package com.smug.school.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

public class PasswordChangeRequiredFilter extends OncePerRequestFilter {

    private final AuthService authService;
    private final ObjectMapper objectMapper;

    public PasswordChangeRequiredFilter(AuthService authService, ObjectMapper objectMapper) {
        this.authService = authService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof AdminPrincipal principal) {
            try {
                AdminPrincipal fresh = authService.verifySession(principal);
                if (fresh.mustChangePassword() && !allowedDuringForcedChange(request)) {
                    SecurityErrorWriter.write(response, objectMapper, 403, "PASSWORD_CHANGE_REQUIRED",
                            "Password change required",
                            "You must change your password before accessing the application.");
                    return;
                }
            } catch (AuthException ex) {
                HttpSession session = request.getSession(false);
                if (session != null) {
                    session.invalidate();
                }
                SecurityContextHolder.clearContext();
                SecurityErrorWriter.write(response, objectMapper, 401, "UNAUTHENTICATED", "Unauthorized",
                        "Authentication is required.");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private boolean allowedDuringForcedChange(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return path.equals("/api/v1/auth/session")
                || path.equals("/api/v1/auth/logout")
                || path.equals("/api/v1/auth/change-password")
                || path.equals("/api/v1/auth/login")
                || path.equals("/actuator/health")
                || path.startsWith("/actuator/health/");
    }
}
