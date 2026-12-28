package com.canteen.card;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CanteenCardRepository extends JpaRepository<CanteenCard, Long> {
    Optional<CanteenCard> findByCardTokenHash(String cardTokenHash);
    boolean existsByUserId(Long userId);
}
