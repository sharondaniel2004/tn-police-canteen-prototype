package com.canteen.order;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    Optional<Order> findByIdempotencyKey(String idempotencyKey);
    Optional<Order> findByIdAndUserId(Long id, Long userId);
    Optional<Order> findByOrderNumberIgnoreCase(String orderNumber);
    Optional<Order> findTopByUserIdAndStatusOrderByCreatedAtDesc(Long userId, OrderStatus status);
    List<Order> findByUserIdAndStatusNotOrderByCreatedAtDesc(Long userId, OrderStatus excluded);
    List<Order> findByStatusInOrderByCreatedAtAsc(List<OrderStatus> statuses);
    List<Order> findByStatusAndExpiresAtBefore(OrderStatus status, Instant cutoff);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT COALESCE(SUM(o.total - o.refundedAmount), 0)
            FROM Order o
            WHERE o.userId = :userId
              AND o.createdAt >= :since
              AND o.status IN (:statuses)
            """)
    BigDecimal sumMonthlySpend(
            @Param("userId") Long userId,
            @Param("since") Instant since,
            @Param("statuses") List<OrderStatus> statuses
    );
}
