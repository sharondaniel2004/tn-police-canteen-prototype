package com.canteen.card;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user/card")
public class CardController {

    private final CardService cardService;

    public CardController(CardService cardService) {
        this.cardService = cardService;
    }

    public record VerifyCardRequest(
            @NotNull(message = "Order ID is required.")
            Long orderId,
            @NotBlank(message = "Card QR token is required.")
            String cardToken
    ) {}

    @PostMapping("/verify")
    public CardService.VerifyResult verify(Authentication auth, @Valid @RequestBody VerifyCardRequest req) {
        return cardService.verifyAndIssueApproval((Long) auth.getPrincipal(), req.orderId(), req.cardToken());
    }
}
