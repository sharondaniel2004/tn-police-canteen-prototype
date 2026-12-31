package com.canteen.cart;

import com.canteen.auth.User;
import com.canteen.auth.UserRepository;
import com.canteen.catalog.Product;
import com.canteen.catalog.ProductRepository;
import com.canteen.catalog.ProductUnitType;
import com.canteen.common.ApiException;
import com.canteen.common.AppSettingService;
import com.canteen.order.OrderRepository;
import com.canteen.order.OrderStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Service
public class CartService {

    private static final List<OrderStatus> LIMIT_STATUSES = List.of(
            OrderStatus.PENDING_PAYMENT,
            OrderStatus.RECEIVED,
            OrderStatus.PACKING,
            OrderStatus.READY,
            OrderStatus.COLLECTED
    );

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final AppSettingService settingService;

    public CartService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            OrderRepository orderRepository,
            AppSettingService settingService
    ) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.settingService = settingService;
    }

    @Transactional(readOnly = true)
    public CartDtos.CartView getCart(Long userId) {
        User user = getUser(userId);
        Cart cart = cartRepository.findByUserId(userId).orElse(null);
        List<CartItem> rawItems = (cart == null) ? List.of() : cartItemRepository.findByCartIdOrderByIdAsc(cart.getId());

        List<CartDtos.CartItemView> views = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        int totalQty = 0;
        boolean stockOk = true;

        for (CartItem ci : rawItems) {
            Product p = productRepository.findById(ci.getProductId()).orElse(null);
            if (p == null) continue;
            ProductUnitType unit = p.getUnitTypeEnum();
            BigDecimal lineTotal = ProductUnitType.calculateLineTotal(p.getPrice(), ci.getQty(), p.getBaseUnitQty());
            subtotal = subtotal.add(lineTotal);
            totalQty += (unit == ProductUnitType.UNIT ? ci.getQty() : 1);
            if (!p.isAvailable() || p.getStockQty() < ci.getQty()) {
                stockOk = false;
            }
            boolean lowStock = p.getStockQty() > 0 && p.getStockQty() <= ProductUnitType.lowStockThreshold(unit);
            views.add(new CartDtos.CartItemView(
                    p.getId(), p.getNameEn(), p.getNameTa(), p.getImageUrl(),
                    p.getPrice(), ci.getQty(), unit.name(),
                    p.getMinQty(), p.getStepQty(), p.getMaxQty(), p.getBaseUnitQty(),
                    lineTotal, p.getStockQty(), lowStock, p.isAvailable()
            ));
        }

        BigDecimal monthlyLimit = settingService.getMonthlyLimit(user.getRankCategory());
        Instant monthStart = LocalDate.now(INDIA).withDayOfMonth(1).atStartOfDay(INDIA).toInstant();
        BigDecimal monthlySpent = orderRepository.sumMonthlySpend(userId, monthStart, LIMIT_STATUSES);
        BigDecimal remaining = monthlyLimit.subtract(monthlySpent);
        if (remaining.compareTo(BigDecimal.ZERO) < 0) {
            remaining = BigDecimal.ZERO;
        }
        boolean withinLimit = subtotal.compareTo(remaining) <= 0;

        return new CartDtos.CartView(views, totalQty, subtotal, monthlyLimit, monthlySpent, remaining, withinLimit, stockOk);
    }

    @Transactional
    public CartDtos.CartView addItem(Long userId, Long productId, int qtyToAdd) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Product not found."));
        ProductUnitType unit = product.getUnitTypeEnum();
        if (!product.isAvailable() || product.getStockQty() <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "OUT_OF_STOCK", "This product is currently out of stock.");
        }

        Cart cart = getOrCreateCart(userId);
        CartItem item = cartItemRepository.findByCartIdAndProductId(cart.getId(), productId).orElse(null);
        int newQty = (item == null ? 0 : item.getQty()) + qtyToAdd;

        ProductUnitType.validateOrderQty(unit, qtyToAdd, product.getMinQty(), product.getStepQty(), product.getMaxQty());
        ProductUnitType.validateOrderQty(unit, newQty, product.getMinQty(), product.getStepQty(), product.getMaxQty());

        if (newQty > product.getStockQty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INSUFFICIENT_STOCK",
                    "Only " + ProductUnitType.formatQty(unit, product.getStockQty()) + " available in stock.");
        }

        if (item == null) {
            item = new CartItem();
            item.setCartId(cart.getId());
            item.setProductId(productId);
        }
        item.setQty(newQty);
        cartItemRepository.save(item);
        cart.setUpdatedAt(Instant.now());
        cartRepository.save(cart);

        return getCart(userId);
    }

    @Transactional
    public CartDtos.CartView updateItem(Long userId, Long productId, int qty) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Product not found."));
        ProductUnitType unit = product.getUnitTypeEnum();
        ProductUnitType.validateOrderQty(unit, qty, product.getMinQty(), product.getStepQty(), product.getMaxQty());

        if (qty > product.getStockQty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INSUFFICIENT_STOCK",
                    "Only " + ProductUnitType.formatQty(unit, product.getStockQty()) + " available in stock.");
        }

        Cart cart = getOrCreateCart(userId);
        CartItem item = cartItemRepository.findByCartIdAndProductId(cart.getId(), productId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ITEM_NOT_IN_CART", "Item is not in your cart."));
        item.setQty(qty);
        cartItemRepository.save(item);
        cart.setUpdatedAt(Instant.now());
        cartRepository.save(cart);

        return getCart(userId);
    }

    @Transactional
    public CartDtos.CartView removeItem(Long userId, Long productId) {
        Cart cart = cartRepository.findByUserId(userId).orElse(null);
        if (cart != null) {
            cartItemRepository.findByCartIdAndProductId(cart.getId(), productId)
                    .ifPresent(cartItemRepository::delete);
        }
        return getCart(userId);
    }

    @Transactional
    public void clearCart(Long userId) {
        cartRepository.findByUserId(userId).ifPresent(c -> cartItemRepository.deleteByCartId(c.getId()));
    }

    private Cart getOrCreateCart(Long userId) {
        return cartRepository.findByUserId(userId).orElseGet(() -> {
            Cart c = new Cart();
            c.setUserId(userId);
            c.setUpdatedAt(Instant.now());
            return cartRepository.save(c);
        });
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Please log in."));
    }
}
