package com.ecommerce.engine.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "orders")
public class OrderEntity {
    @Id
    private String orderId;
    private String customerName;
    @Column(length = 1000)
    private String itemsSummary;
    private double totalAmount;
    private String paymentGateway;
    private String status;
    private LocalDateTime createdAt = LocalDateTime.now();

    public OrderEntity() {}

    public OrderEntity(String orderId, String customerName, String itemsSummary,
                       double totalAmount, String paymentGateway, String status) {
        this.orderId = orderId;
        this.customerName = customerName;
        this.itemsSummary = itemsSummary;
        this.totalAmount = totalAmount;
        this.paymentGateway = paymentGateway;
        this.status = status;
    }

    public String getOrderId() { return orderId; }
    public String getCustomerName() { return customerName; }
    public String getItemsSummary() { return itemsSummary; }
    public double getTotalAmount() { return totalAmount; }
    public String getPaymentGateway() { return paymentGateway; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
