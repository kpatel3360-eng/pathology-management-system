package com.equilym.lab;

import com.equilym.lab.dto.LabDtos.*;
import com.equilym.lab.entity.*;
import com.equilym.lab.exception.LabException;
import com.equilym.lab.repository.*;
import com.equilym.lab.service.LabService;
import com.equilym.lab.service.ReportPdfService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LabServiceTest {

    @Mock
    private TestRepository tests;
    @Mock
    private OrderRepository orders;
    @Mock
    private ResultRepository results;

    private LabService service;

    @BeforeEach
    void setUp() {
        service = new LabService(tests, orders, results,
                new ReportPdfService("Equilym Pathology Laboratory", "Asia/Kolkata"), "Asia/Kolkata");
    }

    private PathologyTest makeTest(Long id, String name, String code) {
        PathologyTest t = new PathologyTest();
        t.revise(name, code, "Blood", "13-17 g/dL", new BigDecimal("450.00"));
        ReflectionTestUtils.setField(t, "id", id);
        return t;
    }

    @Test
    void saveTestTrimsAndUppercasesCode() {
        when(tests.saveAndFlush(any(PathologyTest.class))).thenAnswer(inv -> {
            PathologyTest saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        TestView view = service.saveTest(null, new TestInput(" Hemoglobin ", " hgb_1 ", " Whole Blood ", " 13-17 g/dL ", new BigDecimal("250.00")));
        assertEquals(1L, view.id());
        assertEquals("Hemoglobin", view.name());
        assertEquals("HGB_1", view.code());
        assertEquals("Whole Blood", view.sampleType());
        assertEquals("13-17 g/dL", view.normalRange());
    }

    @Test
    void saveTestDuplicateCodeThrowsConflict() {
        when(tests.saveAndFlush(any(PathologyTest.class))).thenThrow(new DataIntegrityViolationException("duplicate"));
        LabException ex = assertThrows(LabException.class, () ->
                service.saveTest(null, new TestInput("CBC", "CBC01", "Blood", "Normal", new BigDecimal("300.00"))));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    @Test
    void deleteTestReferencedByOrderThrowsConflict() {
        PathologyTest t = makeTest(5L, "CBC", "CBC01");
        when(tests.findById(5L)).thenReturn(Optional.of(t));
        when(orders.existsByTestId(5L)).thenReturn(true);

        LabException ex = assertThrows(LabException.class, () -> service.deleteTest(5L));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(tests, never()).delete(any());
    }

    @Test
    void createOrderGeneratesFormattedUniqueOrderNumber() {
        PathologyTest t = makeTest(2L, "Glucose", "GLU01");
        when(tests.findById(2L)).thenReturn(Optional.of(t));
        when(orders.saveAndFlush(any(TestOrder.class))).thenAnswer(inv -> {
            TestOrder o = inv.getArgument(0);
            ReflectionTestUtils.setField(o, "id", 42L);
            return o;
        });

        LocalDate today = service.today();
        OrderView created = service.createOrder(new OrderInput("  Anaya Desai ", "+12025550101", 2L, today));
        assertEquals(42L, created.id());
        assertEquals("LAB-000042", created.orderNumber());
        assertEquals("Anaya Desai", created.patientName());
        assertEquals(OrderStatus.PENDING, created.status());
        assertEquals(today, created.orderDate());
    }

    @Test
    void ordersReturnsAllWhenStatusIsNull() {
        PathologyTest t = makeTest(2L, "Glucose", "GLU01");
        TestOrder o = new TestOrder("Rohan", "9876543210", t, LocalDate.of(2026, 12, 9));
        ReflectionTestUtils.setField(o, "id", 7L);
        when(orders.findAllByOrderByIdDesc()).thenReturn(List.of(o));

        List<OrderView> all = service.orders(null);
        assertEquals(1, all.size());
        assertEquals("LAB-000007", all.get(0).orderNumber());
    }

    @Test
    void completeOrderAllowsOptionalNullNotesAndBlocksSecondCompletion() {
        PathologyTest t = makeTest(3L, "TSH", "THY01");
        TestOrder order = new TestOrder("Diya Shah", "9876501234", t, LocalDate.of(2026, 12, 9));
        ReflectionTestUtils.setField(order, "id", 10L);

        when(orders.lockById(10L)).thenReturn(Optional.of(order));
        when(results.saveAndFlush(any(TestResult.class))).thenAnswer(inv -> inv.getArgument(0));

        ResultView saved = service.complete(10L, new ResultInput(" 2.4 mIU/L ", null));
        assertEquals("2.4 mIU/L", saved.resultValue());
        assertEquals("", saved.technicianNotes());
        assertEquals(OrderStatus.COMPLETED, order.getStatus());

        LabException secondAttempt = assertThrows(LabException.class, () ->
                service.complete(10L, new ResultInput("3.0 mIU/L", "Repeat")));
        assertEquals(HttpStatus.CONFLICT, secondAttempt.getStatus());
    }

    @Test
    void reportPdfRejectsPendingOrdersAndGeneratesPdfForCompletedOrders() {
        PathologyTest t = makeTest(3L, "Complete Blood Count", "CBC01");
        TestOrder pending = new TestOrder("Kabir Rao", "+12025550104", t, LocalDate.of(2026, 12, 9));
        ReflectionTestUtils.setField(pending, "id", 15L);
        when(orders.findWithTestById(15L)).thenReturn(Optional.of(pending));

        LabException pendingEx = assertThrows(LabException.class, () -> service.reportPdf(15L));
        assertEquals(HttpStatus.CONFLICT, pendingEx.getStatus());

        pending.complete();
        TestResult result = new TestResult(pending, "14.2 g/dL", "Sample verified.");
        when(results.findByOrderId(15L)).thenReturn(Optional.of(result));

        LabService.ReportDownload download = service.reportPdf(15L);
        assertEquals("pathology-report-LAB-000015.pdf", download.filename());
        assertTrue(download.content().length > 100);
        assertEquals("%PDF-", new String(download.content(), 0, 5));
    }
}
