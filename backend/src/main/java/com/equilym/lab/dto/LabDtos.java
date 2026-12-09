package com.equilym.lab.dto;

import com.equilym.lab.entity.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;

public final class LabDtos {
    private LabDtos() {}

    public record TestInput(@NotBlank @Size(max=100) String name,
                            @NotBlank @Size(max=30) @Pattern(regexp="[A-Za-z0-9_-]+", message="use letters, numbers, hyphens or underscores") String code,
                            @NotBlank @Size(max=60) String sampleType,
                            @NotBlank @Size(max=120) String normalRange,
                            @NotNull @DecimalMin("0.00") @Digits(integer=8, fraction=2) BigDecimal price) {}
    public record OrderInput(@NotBlank @Size(max=100) String patientName,
                             @NotBlank @Pattern(regexp="[+]?[0-9]{7,15}", message="enter 7–15 digits with an optional leading +") String phone,
                             @NotNull @Positive Long testId, @NotNull LocalDate orderDate) {}
    public record ResultInput(@NotBlank @Size(max=120) String resultValue,
                              @Size(max=1000) String technicianNotes) {}

    public record TestView(Long id, String name, String code, String sampleType, String normalRange, BigDecimal price) {
        public static TestView from(PathologyTest t) {
            return new TestView(t.getId(), t.getName(), t.getCode(), t.getSampleType(), t.getNormalRange(), t.getPrice());
        }
    }
    public record OrderView(Long id, String orderNumber, String patientName, String phone, TestView test,
                            LocalDate orderDate, OrderStatus status) {
        public static OrderView from(TestOrder o) {
            return new OrderView(o.getId(), o.getOrderNumber(), o.getPatientName(), o.getPhone(),
                    TestView.from(o.getTest()), o.getOrderDate(), o.getStatus());
        }
    }
    public record ResultView(String resultValue, String technicianNotes, Instant completedAt) {
        public static ResultView from(TestResult r) {
            return new ResultView(r.getResultValue(), r.getTechnicianNotes(), r.getCompletedAt());
        }
    }
}
