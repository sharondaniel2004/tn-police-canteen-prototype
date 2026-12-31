package com.canteen.order;

import com.canteen.auth.User;
import com.canteen.auth.UserRepository;
import com.canteen.cart.Cart;
import com.canteen.cart.CartItem;
import com.canteen.cart.CartItemRepository;
import com.canteen.cart.CartRepository;
import com.canteen.catalog.Product;
import com.canteen.catalog.ProductRepository;
import com.canteen.common.ApiException;
import com.canteen.common.AppSettingService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Verifies the last-stock concurrency contract:
 * when 3 users attempt to checkout the final 1 available unit simultaneously,
 * exactly 1 request succeeds, 2 receive 409 OUT_OF_STOCK, and stock never goes negative.
 */
class LastStockConcurrencyTest {

    @Test
    void threeUsersOrderingFinalUnitAllowExactlyOneSuccess() throws Exception {
        CartRepository cartRepo = mock(CartRepository.class);
        CartItemRepository cartItemRepo = mock(CartItemRepository.class);
        ProductRepository productRepo = mock(ProductRepository.class);
        OrderRepository orderRepo = mock(OrderRepository.class);
        OrderItemRepository orderItemRepo = mock(OrderItemRepository.class);
        StockHoldRepository stockHoldRepo = mock(StockHoldRepository.class);
        OrderEventRepository orderEventRepo = mock(OrderEventRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        AppSettingService settings = mock(AppSettingService.class);

        Product lastItem = new Product();
        lastItem.setNameEn("Demo Last Item");
        lastItem.setNameTa("கடைசி பொருள்");
        lastItem.setPrice(new BigDecimal("100.00"));
        lastItem.setStockQty(1);
        lastItem.setUnitType("UNIT");
        lastItem.setMinQty(1);
        lastItem.setStepQty(1);
        lastItem.setMaxQty(10);
        lastItem.setBaseUnitQty(1);
        lastItem.setAvailable(true);

        // Simulates MySQL SELECT ... FOR UPDATE row-level serialization across concurrent threads
        ReentrantLock dbRowLock = new ReentrantLock();
        when(productRepo.findByIdForUpdate(1L)).thenAnswer(inv -> {
            dbRowLock.lock();
            return Optional.of(lastItem);
        });
        when(productRepo.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        User user = new User();
        user.setRankCategory("CONSTABLE");
        when(userRepo.findById(anyLong())).thenReturn(Optional.of(user));

        Cart cart = new Cart();
        when(cartRepo.findByUserId(anyLong())).thenReturn(Optional.of(cart));

        CartItem ci = new CartItem();
        ci.setProductId(1L);
        ci.setQty(1);
        when(cartItemRepo.findByCartIdOrderByIdAsc(any())).thenReturn(List.of(ci));

        when(orderRepo.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(orderRepo.findTopByUserIdAndStatusOrderByCreatedAtDesc(anyLong(), any())).thenReturn(Optional.empty());
        when(orderRepo.sumMonthlySpend(anyLong(), any(), anyList())).thenReturn(BigDecimal.ZERO);
        when(orderRepo.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepo.findByOrderId(any())).thenReturn(List.of());
        when(stockHoldRepo.findByReleasedFalseAndExpiresAtBefore(any())).thenReturn(List.of());

        when(settings.getString("canteen_status", "OPEN")).thenReturn("OPEN");
        when(settings.getMonthlyLimit("CONSTABLE")).thenReturn(new BigDecimal("6000.00"));
        when(settings.getInt("stock_hold_minutes", 5)).thenReturn(5);

        StockHoldService service = new StockHoldService(
                cartRepo, cartItemRepo, productRepo, orderRepo, orderItemRepo,
                stockHoldRepo, orderEventRepo, userRepo, settings
        );

        ExecutorService pool = Executors.newFixedThreadPool(3);
        CountDownLatch ready = new CountDownLatch(3);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger outOfStock = new AtomicInteger();

        for (long uid = 1; uid <= 3; uid++) {
            final long userId = uid;
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    service.createHoldFromCart(userId, "idem-user-" + userId);
                    succeeded.incrementAndGet();
                } catch (ApiException ex) {
                    if ("OUT_OF_STOCK".equals(ex.getCode())) {
                        outOfStock.incrementAndGet();
                    }
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                } finally {
                    if (dbRowLock.isHeldByCurrentThread()) {
                        dbRowLock.unlock();
                    }
                }
            });
        }

        ready.await(5, TimeUnit.SECONDS);
        start.countDown();
        pool.shutdown();
        pool.awaitTermination(10, TimeUnit.SECONDS);

        assertEquals(1, succeeded.get(), "Exactly one user must win the final unit");
        assertEquals(2, outOfStock.get(), "The other two users must receive OUT_OF_STOCK");
        assertEquals(0, lastItem.getStockQty(), "Stock must never become negative");
    }
}
