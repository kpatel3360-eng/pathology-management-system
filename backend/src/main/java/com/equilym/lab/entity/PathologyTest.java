package com.equilym.lab.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "pathology_tests")
public class PathologyTest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 100)
    private String name;
    @Column(nullable = false, unique = true, length = 30)
    private String code;
    @Column(nullable = false, length = 60)
    private String sampleType;
    @Column(nullable = false, length = 120)
    private String normalRange;
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    public void revise(String name, String code, String sampleType, String normalRange, BigDecimal price) {
        this.name = name;
        this.code = code;
        this.sampleType = sampleType;
        this.normalRange = normalRange;
        this.price = price;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCode() { return code; }
    public String getSampleType() { return sampleType; }
    public String getNormalRange() { return normalRange; }
    public BigDecimal getPrice() { return price; }
}
