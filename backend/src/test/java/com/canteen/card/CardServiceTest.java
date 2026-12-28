package com.canteen.card;

import com.canteen.common.ApiException;
import com.canteen.common.AppSettingService;
import com.canteen.common.HashUtil;
import com.canteen.order.Order;
import com.canteen.order.OrderRepository;
import com.canteen.order.OrderStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CardServiceTest {

    @Mock
    private CanteenCardRepository cardRepository;
    @Mock
    private CardApprovalRepository approvalRepository;
    @Mock
    private OrderRepository orderRepository;
    @Mock
    private AppSettingService settingService;

    @Test
    void anotherUsersCardIsBlocked() {
        Order order = new Order();
        order.setUserId(10L);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setExpiresAt(Instant.now().plusSeconds(300));

        CanteenCard otherCard = new CanteenCard();
        otherCard.setUserId(20L);
        otherCard.setActive(true);
        otherCard.setValidUntil(LocalDate.now().plusYears(1));
        otherCard.setCardTokenHash(HashUtil.sha256Hex("TNP-DEMO-CARD-1002"));

        when(orderRepository.findByIdAndUserId(1L, 10L)).thenReturn(Optional.of(order));
        when(cardRepository.findByCardTokenHash(HashUtil.sha256Hex("TNP-DEMO-CARD-1002")))
                .thenReturn(Optional.of(otherCard));

        CardService service = new CardService(cardRepository, approvalRepository, orderRepository, settingService);
        ApiException ex = assertThrows(ApiException.class,
                () -> service.verifyAndIssueApproval(10L, 1L, "TNP-DEMO-CARD-1002"));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("CARD_USER_MISMATCH", ex.getCode());
    }

    @Test
    void matchingActiveCardIssuesApprovalToken() {
        Order order = new Order();
        order.setUserId(10L);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setExpiresAt(Instant.now().plusSeconds(300));

        CanteenCard myCard = new CanteenCard();
        myCard.setUserId(10L);
        myCard.setActive(true);
        myCard.setValidUntil(LocalDate.now().plusYears(1));
        myCard.setCardTokenHash(HashUtil.sha256Hex("TNP-DEMO-CARD-1001"));

        when(orderRepository.findByIdAndUserId(1L, 10L)).thenReturn(Optional.of(order));
        when(cardRepository.findByCardTokenHash(HashUtil.sha256Hex("TNP-DEMO-CARD-1001")))
                .thenReturn(Optional.of(myCard));
        when(settingService.getInt("card_approval_minutes", 5)).thenReturn(5);
        when(approvalRepository.save(any(CardApproval.class))).thenAnswer(inv -> inv.getArgument(0));

        CardService service = new CardService(cardRepository, approvalRepository, orderRepository, settingService);
        CardService.VerifyResult result = service.verifyAndIssueApproval(10L, 1L, "TNP-DEMO-CARD-1001");

        assertNotNull(result.approvalToken());
        assertNotNull(result.expiresAt());
    }
}
