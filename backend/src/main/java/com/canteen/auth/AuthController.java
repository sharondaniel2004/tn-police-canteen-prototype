package com.canteen.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final SecurityContextRepository securityContextRepository;

    public AuthController(AuthService authService, SecurityContextRepository securityContextRepository) {
        this.authService = authService;
        this.securityContextRepository = securityContextRepository;
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }

    @PostMapping("/login")
    public AuthDtos.UserResponse login(
            @Valid @RequestBody AuthDtos.LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        User user = authService.authenticate(request.govtIdCode(), request.password());
        establishSession(user, httpRequest, httpResponse);
        return AuthDtos.UserResponse.from(user);
    }

    @PostMapping("/register/request-otp")
    public AuthDtos.RequestOtpResponse requestOtp(
            @Valid @RequestBody AuthDtos.RequestOtpRequest request
    ) {
        return authService.requestRegistrationOtp(request.govtIdCode(), request.mobile());
    }

    @PostMapping("/register/complete")
    public ResponseEntity<AuthDtos.UserResponse> completeRegistration(
            @Valid @RequestBody AuthDtos.CompleteRegistrationRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        User user = authService.completeRegistration(request.govtIdCode(), request.otp(), request.password());
        establishSession(user, httpRequest, httpResponse);
        return ResponseEntity.status(HttpStatus.CREATED).body(AuthDtos.UserResponse.from(user));
    }

    @GetMapping("/me")
    public ResponseEntity<AuthDtos.UserResponse> me(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof Long userId)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = authService.getById(userId);
        return ResponseEntity.ok(AuthDtos.UserResponse.from(user));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(HttpServletRequest request) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.ok(Map.of("message", "Logged out."));
    }

    private void establishSession(User user, HttpServletRequest request, HttpServletResponse response) {
        var authority = new SimpleGrantedAuthority("ROLE_" + user.getRole().name());
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                user.getId(), null, List.of(authority));

        // Rotate session id to prevent session fixation
        HttpSession oldSession = request.getSession(false);
        if (oldSession != null) {
            request.changeSessionId();
        } else {
            request.getSession(true);
        }

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }
}
