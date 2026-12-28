package com.canteen.order;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface StockHoldRepository extends JpaRepository<StockHold, Long> {
    List<StockHold> findByReleasedFalseAndExpiresAtBefore(Instant now);
    List<StockHold> findByOrderIdAndReleasedFalse(Long orderId);
}
