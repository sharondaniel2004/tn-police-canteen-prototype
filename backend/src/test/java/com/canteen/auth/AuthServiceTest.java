package com.canteen.auth;

import com.canteen.common.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RegistrationOtpRepository otpRepository;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        authService = new AuthService(userRepository, otpRepository, passwordEncoder, 3, 15, 10, 5, true);
    }

    @Test
    void unlistedIdCannotRequestRegistrationOtp() {
        when(userRepository.findByGovtIdCodeIgnoreCase("UNKNOWN99")).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class,
                () -> authService.requestRegistrationOtp("UNKNOWN99", "9000000999"));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("ID_NOT_APPROVED", ex.getCode());
    }

    @Test
    void accountLocksAfterMaxFailedPasswordAttempts() {
        User user = new User();
        user.setGovtIdCode("POL1001");
        user.setName("Test User");
        user.setMobile("9000000101");
        user.setRole(UserRole.USER);
        user.setRankCategory("CONSTABLE");
        user.setActive(true);
        user.setRegistered(true);
        user.setPasswordHash(passwordEncoder.encode("Correct@123"));

        when(userRepository.findByGovtIdCodeIgnoreCase("POL1001")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(ApiException.class, () -> authService.authenticate("POL1001", "wrong1"));
        assertThrows(ApiException.class, () -> authService.authenticate("POL1001", "wrong2"));

        ApiException lockEx = assertThrows(ApiException.class,
                () -> authService.authenticate("POL1001", "wrong3"));

        assertEquals(HttpStatus.LOCKED, lockEx.getStatus());
        assertNotNull(user.getLockedUntil());
    }

    @Test
    void validLoginResetsFailedAttempts() {
        User user = new User();
        user.setGovtIdCode("POL1001");
        user.setName("Test User");
        user.setMobile("9000000101");
        user.setRole(UserRole.USER);
        user.setRankCategory("CONSTABLE");
        user.setActive(true);
        user.setRegistered(true);
        user.setFailedAttempts(2);
        user.setPasswordHash(passwordEncoder.encode("Correct@123"));

        when(userRepository.findByGovtIdCodeIgnoreCase("POL1001")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User loggedIn = authService.authenticate("POL1001", "Correct@123");
        assertEquals(0, loggedIn.getFailedAttempts());
    }
}
