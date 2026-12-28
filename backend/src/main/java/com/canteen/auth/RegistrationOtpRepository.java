package com.canteen.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RegistrationOtpRepository extends JpaRepository<RegistrationOtp, Long> {
    Optional<RegistrationOtp> findTopByUserIdAndUsedFalseOrderByCreatedAtDesc(Long userId);
}
