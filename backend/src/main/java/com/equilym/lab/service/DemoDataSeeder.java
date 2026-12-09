package com.equilym.lab.service;

import com.equilym.lab.dto.LabDtos.*;
import com.equilym.lab.entity.OrderStatus;
import com.equilym.lab.entity.PathologyTest;
import com.equilym.lab.entity.TestOrder;
import com.equilym.lab.repository.OrderRepository;
import com.equilym.lab.repository.TestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Component
@ConditionalOnProperty(name = "lab.seed-demo", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private record DemoTestSpec(String name, String code, String sampleType, String normalRange, BigDecimal price) {}
    private record DemoOrderSpec(String patientName, String phone, String testCode,
                                 String resultValue, String technicianNotes) {}

    private static final List<DemoTestSpec> DEMO_TESTS = List.of(
            new DemoTestSpec("Complete Blood Count (CBC)", "CBC001", "Whole Blood", "Hb: 13–17 g/dL", new BigDecimal("450.00")),
            new DemoTestSpec("Blood Glucose", "GLU001", "Blood", "70–140 mg/dL", new BigDecimal("150.00")),
            new DemoTestSpec("Lipid Profile", "LIP001", "Serum", "Total Cholesterol: Below 200 mg/dL", new BigDecimal("600.00")),
            new DemoTestSpec("Thyroid Profile (TSH)", "THY001", "Serum", "0.4–4.0 mIU/L", new BigDecimal("550.00")),
            new DemoTestSpec("Liver Function Test", "LFT001", "Serum", "SGPT: 7–56 U/L", new BigDecimal("500.00")),
            new DemoTestSpec("Kidney Function Test", "KFT001", "Serum", "Creatinine: 0.7–1.3 mg/dL", new BigDecimal("650.00")),
            new DemoTestSpec("Vitamin D", "VIT001", "Serum", "30–100 ng/mL", new BigDecimal("800.00")),
            new DemoTestSpec("Vitamin B12", "B12001", "Serum", "200–900 pg/mL", new BigDecimal("700.00")),
            new DemoTestSpec("HbA1c", "HBA001", "Whole Blood", "Below 5.7%", new BigDecimal("400.00")),
            new DemoTestSpec("Urine Routine", "UR001", "Urine", "As per laboratory reference", new BigDecimal("200.00"))
    );

    // Fictional patients and synthetic NANP 555-01xx demonstration phone numbers.
    private static final List<DemoOrderSpec> DEMO_ORDERS = List.of(
            new DemoOrderSpec("Rohan Mehta", "+12025550111", "GLU001",
                    "96 mg/dL", "Fasting sample received on time. Internal QC within control limits."),
            new DemoOrderSpec("Diya Shah", "+12025550112", "THY001",
                    "2.1 mIU/L", "Serum specimen processed on immunoassay analyzer. Values verified before release."),
            new DemoOrderSpec("Mira Joshi", "+12025550113", "VIT001",
                    "38 ng/mL", "Clear serum sample analyzed without hemolysis. Result reviewed against reference range."),
            new DemoOrderSpec("Anaya Desai", "+12025550114", "CBC001", null, null),
            new DemoOrderSpec("Kabir Rao", "+12025550115", "LIP001", null, null),
            new DemoOrderSpec("Isha Kulkarni", "+12025550116", "LFT001", null, null),
            new DemoOrderSpec("Arjun Nair", "+12025550117", "KFT001", null, null),
            new DemoOrderSpec("Dev Malhotra", "+12025550118", "B12001", null, null),
            new DemoOrderSpec("Neha Verma", "+12025550119", "HBA001", null, null),
            new DemoOrderSpec("Vikram Iyer", "+12025550120", "UR001", null, null),
            new DemoOrderSpec("Sanya Kapoor", "+12025550121", "CBC001", null, null)
    );

    private final LabService lab;
    private final TestRepository tests;
    private final OrderRepository orders;

    public DemoDataSeeder(LabService lab, TestRepository tests, OrderRepository orders) {
        this.lab = lab;
        this.tests = tests;
        this.orders = orders;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed();
    }

    public void seed() {
        LocalDate today = lab.today();
        int createdTests = 0;
        int createdOrders = 0;
        int completedResults = 0;

        for (DemoTestSpec spec : DEMO_TESTS) {
            if (tests.findByCodeIgnoreCase(spec.code()).isEmpty()) {
                lab.saveTest(null, new TestInput(
                        spec.name(), spec.code(), spec.sampleType(), spec.normalRange(), spec.price()));
                createdTests++;
            }
        }

        for (DemoOrderSpec spec : DEMO_ORDERS) {
            PathologyTest test = tests.findByCodeIgnoreCase(spec.testCode()).orElse(null);
            if (test == null) continue;

            Optional<TestOrder> existing = orders.findFirstByPatientNameAndPhoneAndTestIdAndOrderDate(
                    spec.patientName(), spec.phone(), test.getId(), today);

            Long orderId;
            OrderStatus status;
            if (existing.isPresent()) {
                orderId = existing.get().getId();
                status = existing.get().getStatus();
            } else {
                OrderView created = lab.createOrder(new OrderInput(
                        spec.patientName(), spec.phone(), test.getId(), today));
                orderId = created.id();
                status = created.status();
                createdOrders++;
            }

            if (spec.resultValue() != null && status == OrderStatus.PENDING) {
                lab.complete(orderId, new ResultInput(spec.resultValue(), spec.technicianNotes()));
                completedResults++;
            }
        }

        log.info("Demo seed check for {}: created {} tests, {} orders, {} results.",
                today, createdTests, createdOrders, completedResults);
    }
}
