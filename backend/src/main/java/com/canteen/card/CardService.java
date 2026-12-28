package com.canteen.card;

import com.canteen.common.ApiException;
import com.canteen.common.AppSettingService;
import com.canteen.common.HashUtil;
import com.canteen.order.Order;
import com.canteen.order.OrderRepository;
import com.canteen.order.OrderStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Service
public class CardService {

    private final CanteenCardRepository cardRepository;
    private final CardApprovalRepository approvalRepository;
    private final OrderRepository orderRepository;
    private final AppSettingService settingService;

    public CardService(
            CanteenCardRepository cardRepository,
            CardApprovalRepository approvalRepository,
            OrderRepository orderRepository,
            AppSettingService settingService
    ) {
        this.cardRepository = cardRepository;
        this.approvalRepository = approvalRepository;
        this.orderRepository = orderRepository;
        this.settingService = settingService;
    }

    public record VerifyResult(String approvalToken, Instant expiresAt, String message) {}

    @Transactional
    public VerifyResult verifyAndIssueApproval(Long userId, Long orderId, String rawCardToken) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND",
                        "Pending order not found for your account."));

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ORDER_NOT_PENDING",
                    "This order is no longer waiting for payment.");
        }
        if (order.getExpiresAt() != null && order.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "HOLD_EXPIRED",
                    "Your 10-minute stock hold expired. Please start checkout again.");
        }

        String tokenHash = HashUtil.sha256Hex(rawCardToken.trim());
        CanteenCard card = cardRepository.findByCardTokenHash(tokenHash)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "CARD_INVALID",
                        "Canteen card not recognized."));

        if (!card.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CARD_INACTIVE",
                    "This canteen card is inactive.");
        }
        if (card.getValidUntil().isBefore(LocalDate.now())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CARD_EXPIRED",
                    "This canteen card has expired.");
        }
        if (!card.getUserId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CARD_USER_MISMATCH",
                    "This card belongs to another beneficiary. Payment is blocked.");
        }

        int minutes = settingService.getInt("card_approval_minutes", 5);
        Instant expiresAt = Instant.now().plus(Duration.ofMinutes(minutes));
        String rawApprovalToken = UUID.randomUUID().toString();

        CardApproval approval = new CardApproval();
        approval.setUserId(userId);
        approval.setCardId(card.getId());
        approval.setOrderId(orderId);
        approval.setTokenHash(HashUtil.sha256Hex(rawApprovalToken));
        approval.setExpiresAt(expiresAt);
        approvalRepository.save(approval);

        return new VerifyResult(rawApprovalToken, expiresAt, "Canteen card matched and verified.");
    }
}
