package com.equilym.lab.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.Locale;

@Entity
@Table(name = "test_orders", indexes = {@Index(columnList = "order_date"), @Index(columnList = "status")})
public class TestOrder {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 100)
    private String patientName;
    @Column(nullable = false, length = 16)
    private String phone;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_id", nullable = false)
    private PathologyTest test;
    @Column(name = "order_date", nullable = false)
    private LocalDate orderDate;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12)
    private OrderStatus status = OrderStatus.PENDING;

    protected TestOrder() {}
    public TestOrder(String patientName, String phone, PathologyTest test, LocalDate orderDate) {
        this.patientName = patientName;
        this.phone = phone;
        this.test = test;
        this.orderDate = orderDate;
    }

    public Long getId() { return id; }
    public String getOrderNumber() { return String.format(Locale.ROOT, "LAB-%06d", id); }
    public String getPatientName() { return patientName; }
    public String getPhone() { return phone; }
    public PathologyTest getTest() { return test; }
    public LocalDate getOrderDate() { return orderDate; }
    public OrderStatus getStatus() { return status; }
    public void complete() { status = OrderStatus.COMPLETED; }
}
