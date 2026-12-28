package com.canteen.common;

import com.canteen.auth.AuthDtos;
import com.canteen.auth.AuthService;
import com.canteen.auth.User;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class RoleDemoController {

    private final AuthService authService;

    public RoleDemoController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/user/dashboard")
    public Map<String, Object> userDashboard(Authentication authentication) {
        Long userId = (Long) authentication.getPrincipal();
        User user = authService.getById(userId);
        return Map.of(
                "user", AuthDtos.UserResponse.from(user),
                "message", "User area verified on server."
        );
    }

    @GetMapping("/staff/dashboard")
    public Map<String, Object> staffDashboard(Authentication authentication) {
        Long userId = (Long) authentication.getPrincipal();
        User user = authService.getById(userId);
        return Map.of(
                "user", AuthDtos.UserResponse.from(user),
                "message", "Staff area verified on server."
        );
    }
}
