package com.equilym.lab.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "test_results")
public class TestResult {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private TestOrder order;
    @Column(nullable = false, length = 120)
    private String resultValue;
    @Column(nullable = false, length = 1000)
    private String technicianNotes;
    @Column(nullable = false)
    private Instant completedAt;

    protected TestResult() {}
    public TestResult(TestOrder order, String value, String notes) {
        this.order = order;
        this.resultValue = value;
        this.technicianNotes = notes;
        this.completedAt = Instant.now();
    }

    public String getResultValue() { return resultValue; }
    public String getTechnicianNotes() { return technicianNotes; }
    public Instant getCompletedAt() { return completedAt; }
}
