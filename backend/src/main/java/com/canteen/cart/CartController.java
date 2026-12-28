package com.canteen.cart;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public CartDtos.CartView getCart(Authentication auth) {
        return cartService.getCart((Long) auth.getPrincipal());
    }

    @PostMapping("/items")
    public CartDtos.CartView addItem(Authentication auth, @Valid @RequestBody CartDtos.CartItemRequest req) {
        return cartService.addItem((Long) auth.getPrincipal(), req.productId(), req.qty());
    }

    @PutMapping("/items/{productId}")
    public CartDtos.CartView updateItem(
            Authentication auth,
            @PathVariable Long productId,
            @Valid @RequestBody CartDtos.CartItemRequest req
    ) {
        return cartService.updateItem((Long) auth.getPrincipal(), productId, req.qty());
    }

    @DeleteMapping("/items/{productId}")
    public CartDtos.CartView removeItem(Authentication auth, @PathVariable Long productId) {
        return cartService.removeItem((Long) auth.getPrincipal(), productId);
    }

    @DeleteMapping
    public CartDtos.CartView clearCart(Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        cartService.clearCart(userId);
        return cartService.getCart(userId);
    }
}
