package com.smug.school.auth;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/auth")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class AuthController {

    private final AuthService authService;
    private final SecurityContextRepository securityContextRepository;
    private final CsrfTokenRepository csrfTokenRepository;
    private final boolean secureCookie;

    public AuthController(AuthService authService,
                          SecurityContextRepository securityContextRepository,
                          CsrfTokenRepository csrfTokenRepository,
                          @org.springframework.beans.factory.annotation.Value("${server.servlet.session.cookie.secure:true}") boolean secureCookie) {
        this.authService = authService;
        this.securityContextRepository = securityContextRepository;
        this.csrfTokenRepository = csrfTokenRepository;
        this.secureCookie = secureCookie;
    }

    @GetMapping("/session")
    public ResponseEntity<SessionResponse> session(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        AdminPrincipal current = currentPrincipal();
        if (current == null) {
            throw AuthException.unauthenticated();
        }
        try {
            AdminPrincipal fresh = authService.verifySession(current);
            return ResponseEntity.ok(SessionResponse.from(fresh));
        } catch (AuthException ex) {
            invalidateSession(request, response);
            throw ex;
        }
    }

    @PostMapping("/login")
    public ResponseEntity<SessionResponse> login(@RequestBody(required = false) LoginRequest body,
                                                 HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        AdminPrincipal principal = authService.login(
                body == null ? null : body.username(),
                body == null ? null : body.password());

        request.getSession(true);
        request.changeSessionId();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + principal.role()))));
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        return ResponseEntity.ok(SessionResponse.from(principal));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        invalidateSession(request, response);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@RequestBody(required = false) ChangePasswordRequest body,
                                               HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        AdminPrincipal current = currentPrincipal();
        if (current == null) {
            throw AuthException.unauthenticated();
        }
        authService.changePassword(
                current.id(),
                body == null ? null : body.currentPassword(),
                body == null ? null : body.newPassword());
        invalidateSession(request, response);
        return ResponseEntity.noContent().build();
    }

    private AdminPrincipal currentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        if (authentication.getPrincipal() instanceof AdminPrincipal principal) {
            return principal;
        }
        return null;
    }

    private void invalidateSession(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        csrfTokenRepository.saveToken(null, request, response);

        Cookie cookie = new Cookie("JSESSIONID", "");
        cookie.setPath(request.getContextPath() == null || request.getContextPath().isEmpty()
                ? "/" : request.getContextPath());
        cookie.setMaxAge(0);
        cookie.setHttpOnly(true);
        cookie.setSecure(secureCookie);
        cookie.setAttribute("SameSite", "Lax");
        response.addCookie(cookie);
    }

    public record LoginRequest(String username, String password) {
    }

    public record ChangePasswordRequest(String currentPassword, String newPassword) {
    }
}
