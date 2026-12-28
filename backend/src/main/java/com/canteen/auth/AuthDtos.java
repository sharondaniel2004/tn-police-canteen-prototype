package com.canteen.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "Government ID code is required.")
            String govtIdCode,
            @NotBlank(message = "Password is required.")
            String password
    ) {}

    public record RequestOtpRequest(
            @NotBlank(message = "Government ID code is required.")
            String govtIdCode,
            @NotBlank(message = "Registered mobile number is required.")
            @Pattern(regexp = "^[0-9]{10}$", message = "Enter a valid 10-digit mobile number.")
            String mobile
    ) {}

    public record RequestOtpResponse(
            String message,
            int expiresInMinutes,
            String simulatedOtp
    ) {}

    public record CompleteRegistrationRequest(
            @NotBlank(message = "Government ID code is required.")
            String govtIdCode,
            @NotBlank(message = "OTP is required.")
            @Pattern(regexp = "^[0-9]{6}$", message = "Enter the 6-digit OTP.")
            String otp,
            @NotBlank(message = "Password is required.")
            @Size(min = 8, max = 72, message = "Password must be at least 8 characters.")
            String password
    ) {}

    public record UserResponse(
            Long id,
            String govtIdCode,
            String name,
            String role,
            String rankCategory
    ) {
        public static UserResponse from(User user) {
            return new UserResponse(
                    user.getId(),
                    user.getGovtIdCode(),
                    user.getName(),
                    user.getRole().name(),
                    user.getRankCategory()
            );
        }
    }
}
