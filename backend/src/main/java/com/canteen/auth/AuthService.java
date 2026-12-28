package com.canteen.auth;

import com.canteen.common.ApiException;
import com.canteen.common.HashUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RegistrationOtpRepository otpRepository;
    private final PasswordEncoder passwordEncoder;

    private final int maxFailedAttempts;
    private final int lockoutMinutes;
    private final int otpExpiryMinutes;
    private final int otpMaxAttempts;
    private final boolean demoOtpVisible;

    public AuthService(
            UserRepository userRepository,
            RegistrationOtpRepository otpRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.auth.max-failed-attempts:5}") int maxFailedAttempts,
            @Value("${app.auth.lockout-minutes:15}") int lockoutMinutes,
            @Value("${app.auth.otp-expiry-minutes:10}") int otpExpiryMinutes,
            @Value("${app.auth.otp-max-attempts:5}") int otpMaxAttempts,
            @Value("${app.demo-otp-visible:false}") boolean demoOtpVisible
    ) {
        this.userRepository = userRepository;
        this.otpRepository = otpRepository;
        this.passwordEncoder = passwordEncoder;
        this.maxFailedAttempts = maxFailedAttempts;
        this.lockoutMinutes = lockoutMinutes;
        this.otpExpiryMinutes = otpExpiryMinutes;
        this.otpMaxAttempts = otpMaxAttempts;
        this.demoOtpVisible = demoOtpVisible;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public User authenticate(String govtIdCode, String rawPassword) {
        String normalized = govtIdCode.trim().toUpperCase();
        User user = userRepository.findByGovtIdCodeIgnoreCase(normalized)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                        "Invalid Government ID code or password."));

        if (!user.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_INACTIVE",
                    "This account is inactive. Contact canteen staff.");
        }

        if (!user.isRegistered() || user.getPasswordHash() == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_REGISTERED",
                    "Please complete first-time registration before logging in.");
        }

        Instant now = Instant.now();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            long minutesLeft = Math.max(1, Duration.between(now, user.getLockedUntil()).toMinutes() + 1);
            throw new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED",
                    "Too many failed attempts. Try again in " + minutesLeft + " minute(s).");
        }

        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            int attempts = user.getFailedAttempts() + 1;
            user.setFailedAttempts(attempts);
            if (attempts >= maxFailedAttempts) {
                user.setLockedUntil(now.plus(Duration.ofMinutes(lockoutMinutes)));
                user.setFailedAttempts(0);
                userRepository.save(user);
                throw new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED",
                        "Account locked for " + lockoutMinutes + " minutes after repeated wrong passwords.");
            }
            userRepository.save(user);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                    "Invalid Government ID code or password.");
        }

        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        return userRepository.save(user);
    }

    @Transactional
    public AuthDtos.RequestOtpResponse requestRegistrationOtp(String govtIdCode, String mobile) {
        String normalized = govtIdCode.trim().toUpperCase();
        User user = userRepository.findByGovtIdCodeIgnoreCase(normalized)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "ID_NOT_APPROVED",
                        "This Government ID code is not on the approved beneficiary list."));

        if (!user.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_INACTIVE",
                    "This account is inactive.");
        }
        if (user.isRegistered()) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_REGISTERED",
                    "This ID is already registered. Please log in with your password.");
        }
        if (!user.getMobile().equals(mobile.trim())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MOBILE_MISMATCH",
                    "Mobile number does not match our approved record for this ID.");
        }

        String rawOtp = String.format("%06d", RANDOM.nextInt(1_000_000));
        RegistrationOtp otp = new RegistrationOtp();
        otp.setUserId(user.getId());
        otp.setOtpHash(HashUtil.sha256Hex(rawOtp));
        otp.setExpiresAt(Instant.now().plus(Duration.ofMinutes(otpExpiryMinutes)));
        otp.setUsed(false);
        otp.setAttempts(0);
        otpRepository.save(otp);

        if (demoOtpVisible) {
            log.info("[DEMO] Simulated registration OTP for {}: {}", normalized, rawOtp);
        }

        return new AuthDtos.RequestOtpResponse(
                "OTP generated for first-time registration.",
                otpExpiryMinutes,
                demoOtpVisible ? rawOtp : null
        );
    }

    @Transactional(noRollbackFor = ApiException.class)
    public User completeRegistration(String govtIdCode, String rawOtp, String newPassword) {
        String normalized = govtIdCode.trim().toUpperCase();
        User user = userRepository.findByGovtIdCodeIgnoreCase(normalized)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "ID_NOT_APPROVED",
                        "This Government ID code is not on the approved beneficiary list."));

        if (user.isRegistered()) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_REGISTERED",
                    "This ID is already registered. Please log in.");
        }

        RegistrationOtp otp = otpRepository.findTopByUserIdAndUsedFalseOrderByCreatedAtDesc(user.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "OTP_NOT_FOUND",
                        "No active OTP found. Please request a new OTP."));

        if (otp.getExpiresAt().isBefore(Instant.now())) {
            otp.setUsed(true);
            otpRepository.save(otp);
            throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_EXPIRED",
                    "OTP has expired. Please request a new one.");
        }

        if (otp.getAttempts() >= otpMaxAttempts) {
            otp.setUsed(true);
            otpRepository.save(otp);
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "OTP_LOCKED",
                    "Too many wrong OTP attempts. Request a new OTP.");
        }

        String submittedHash = HashUtil.sha256Hex(rawOtp.trim());
        if (!submittedHash.equals(otp.getOtpHash())) {
            otp.setAttempts(otp.getAttempts() + 1);
            otpRepository.save(otp);
            throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_INVALID",
                    "Incorrect OTP. Please try again.");
        }

        otp.setUsed(true);
        otpRepository.save(otp);

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setRegistered(true);
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public User getById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
                        "Please log in."));
    }
}
