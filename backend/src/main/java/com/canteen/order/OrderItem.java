package com.canteen.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "product_name_en", nullable = false, length = 120)
    private String productNameEn;

    @Column(name = "product_name_ta", nullable = false, length = 180)
    private String productNameTa;

    @Column(nullable = false)
    private int qty;

    @Column(name = "unit_type", nullable = false, length = 10)
    private String unitType = "UNIT";

    @Column(name = "base_unit_qty", nullable = false)
    private int baseUnitQty = 1;

    @Column(name = "unit_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "removed_qty", nullable = false)
    private int removedQty = 0;

    @Column(name = "refunded_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal refundedAmount = BigDecimal.ZERO;

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getProductNameEn() { return productNameEn; }
    public void setProductNameEn(String productNameEn) { this.productNameEn = productNameEn; }
    public String getProductNameTa() { return productNameTa; }
    public void setProductNameTa(String productNameTa) { this.productNameTa = productNameTa; }
    public int getQty() { return qty; }
    public void setQty(int qty) { this.qty = qty; }
    public String getUnitType() { return unitType; }
    public void setUnitType(String unitType) { this.unitType = unitType; }
    public int getBaseUnitQty() { return baseUnitQty; }
    public void setBaseUnitQty(int baseUnitQty) { this.baseUnitQty = baseUnitQty; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public int getRemovedQty() { return removedQty; }
    public void setRemovedQty(int removedQty) { this.removedQty = removedQty; }
    public BigDecimal getRefundedAmount() { return refundedAmount; }
    public void setRefundedAmount(BigDecimal refundedAmount) { this.refundedAmount = refundedAmount; }
}
