package com.canteen.card;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CardApprovalRepository extends JpaRepository<CardApproval, Long> {
    Optional<CardApproval> findByTokenHash(String tokenHash);
    Optional<CardApproval> findTopByUserIdAndOrderIdAndUsedAtIsNullOrderByCreatedAtDesc(Long userId, Long orderId);
}
