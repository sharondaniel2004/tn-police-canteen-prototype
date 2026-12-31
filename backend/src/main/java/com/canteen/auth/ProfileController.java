package com.canteen.auth;

import com.canteen.common.ApiException;
import com.canteen.common.AppSettingService;
import com.canteen.order.Order;
import com.canteen.order.OrderRepository;
import com.canteen.order.OrderStatus;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@RestController
@RequestMapping("/api/user/profile")
public class ProfileController {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final List<OrderStatus> LIMIT_STATUSES = List.of(
            OrderStatus.PENDING_PAYMENT,
            OrderStatus.RECEIVED,
            OrderStatus.PACKING,
            OrderStatus.READY,
            OrderStatus.COLLECTED
    );

    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final AppSettingService settingService;

    public ProfileController(
            UserRepository userRepository,
            OrderRepository orderRepository,
            AppSettingService settingService
    ) {
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.settingService = settingService;
    }

    public record UserProfileView(
            String govtIdCode,
            String name,
            String mobile,
            String rankCategory,
            boolean active,
            Instant createdAt,
            BigDecimal monthlyLimit,
            BigDecimal monthlySpent,
            BigDecimal remainingLimit,
            long totalOrders,
            long activeOrders,
            long collectedOrders
    ) {}

    @GetMapping
    @Transactional(readOnly = true)
    public UserProfileView getOwnProfile(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof Long userId)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Please log in.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Please log in."));

        BigDecimal monthlyLimit = settingService.getMonthlyLimit(user.getRankCategory());
        Instant monthStart = LocalDate.now(INDIA).withDayOfMonth(1).atStartOfDay(INDIA).toInstant();
        BigDecimal monthlySpent = orderRepository.sumMonthlySpend(userId, monthStart, LIMIT_STATUSES);
        BigDecimal remaining = monthlyLimit.subtract(monthlySpent).max(BigDecimal.ZERO);

        List<Order> orders = orderRepository.findByUserIdAndStatusNotOrderByCreatedAtDesc(
                userId, OrderStatus.PENDING_PAYMENT);
        long activeCount = orders.stream()
                .filter(o -> o.getStatus() == OrderStatus.RECEIVED
                        || o.getStatus() == OrderStatus.PACKING
                        || o.getStatus() == OrderStatus.READY)
                .count();
        long collectedCount = orders.stream()
                .filter(o -> o.getStatus() == OrderStatus.COLLECTED)
                .count();

        return new UserProfileView(
                user.getGovtIdCode(),
                user.getName(),
                user.getMobile(),
                user.getRankCategory(),
                user.isActive(),
                user.getCreatedAt(),
                monthlyLimit,
                monthlySpent,
                remaining,
                orders.size(),
                activeCount,
                collectedCount
        );
    }
}
