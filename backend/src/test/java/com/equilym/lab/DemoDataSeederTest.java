package com.equilym.lab;

import com.equilym.lab.dto.LabDtos.*;
import com.equilym.lab.entity.OrderStatus;
import com.equilym.lab.entity.PathologyTest;
import com.equilym.lab.entity.TestOrder;
import com.equilym.lab.repository.OrderRepository;
import com.equilym.lab.repository.TestRepository;
import com.equilym.lab.service.DemoDataSeeder;
import com.equilym.lab.service.LabService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DemoDataSeederTest {

    @Mock
    private LabService lab;
    @Mock
    private TestRepository tests;
    @Mock
    private OrderRepository orders;

    @Test
    void seedIsIdempotentAcrossRepeatedExecutions() {
        LocalDate today = LocalDate.of(2026, 12, 9);
        when(lab.today()).thenReturn(today);

        Map<String, PathologyTest> savedTests = new HashMap<>();
        AtomicLong testSeq = new AtomicLong(1);
        when(tests.findByCodeIgnoreCase(any())).thenAnswer(inv ->
                Optional.ofNullable(savedTests.get(((String) inv.getArgument(0)).toUpperCase())));
        when(lab.saveTest(isNull(), any(TestInput.class))).thenAnswer(inv -> {
            TestInput in = inv.getArgument(1);
            long id = testSeq.getAndIncrement();
            PathologyTest entity = new PathologyTest();
            entity.revise(in.name(), in.code().toUpperCase(), in.sampleType(), in.normalRange(), in.price());
            ReflectionTestUtils.setField(entity, "id", id);
            savedTests.put(entity.getCode(), entity);
            return TestView.from(entity);
        });

        Map<String, TestOrder> savedOrders = new HashMap<>();
        AtomicLong orderSeq = new AtomicLong(1);
        when(orders.findFirstByPatientNameAndPhoneAndTestIdAndOrderDate(any(), any(), any(), any())).thenAnswer(inv -> {
            String key = inv.getArgument(0) + "|" + inv.getArgument(1) + "|" + inv.getArgument(2) + "|" + inv.getArgument(3);
            return Optional.ofNullable(savedOrders.get(key));
        });
        when(lab.createOrder(any(OrderInput.class))).thenAnswer(inv -> {
            OrderInput in = inv.getArgument(0);
            PathologyTest test = savedTests.values().stream()
                    .filter(t -> t.getId().equals(in.testId())).findFirst().orElseThrow();
            TestOrder o = new TestOrder(in.patientName(), in.phone(), test, in.orderDate());
            long id = orderSeq.getAndIncrement();
            ReflectionTestUtils.setField(o, "id", id);
            savedOrders.put(in.patientName() + "|" + in.phone() + "|" + in.testId() + "|" + in.orderDate(), o);
            return OrderView.from(o);
        });
        when(lab.complete(any(), any(ResultInput.class))).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            ResultInput in = inv.getArgument(1);
            savedOrders.values().stream().filter(o -> o.getId().equals(id)).findFirst().ifPresent(TestOrder::complete);
            return new ResultView(in.resultValue(), in.technicianNotes(), java.time.Instant.now());
        });

        DemoDataSeeder seeder = new DemoDataSeeder(lab, tests, orders);
        seeder.seed();
        seeder.seed();

        verify(lab, times(10)).saveTest(isNull(), any(TestInput.class));
        verify(lab, times(11)).createOrder(any(OrderInput.class));
        verify(lab, times(3)).complete(any(), any(ResultInput.class));
    }
}
