package com.equilym.lab.service;

import com.equilym.lab.dto.LabDtos.*;
import com.equilym.lab.entity.*;
import com.equilym.lab.exception.LabException;
import com.equilym.lab.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

@Service
@Transactional(readOnly = true)
public class LabService {
    private final TestRepository tests;
    private final OrderRepository orders;
    private final ResultRepository results;
    private final ReportPdfService pdf;
    private final ZoneId zone;

    public LabService(TestRepository tests, OrderRepository orders, ResultRepository results,
                      ReportPdfService pdf, @Value("${lab.zone}") String zone) {
        this.tests = tests;
        this.orders = orders;
        this.results = results;
        this.pdf = pdf;
        this.zone = ZoneId.of(zone);
    }

    public LocalDate today() { return LocalDate.now(zone); }

    public List<TestView> tests(String search) {
        return tests.findByNameContainingIgnoreCaseOrderByNameAscIdAsc(search.strip()).stream().map(TestView::from).toList();
    }

    private PathologyTest findTest(Long id) {
        return tests.findById(id).orElseThrow(() -> new LabException(NOT_FOUND, "Test not found."));
    }

    @Transactional
    public TestView saveTest(Long id, TestInput input) {
        PathologyTest test = id == null ? new PathologyTest() : findTest(id);
        test.revise(input.name().strip(), input.code().strip().toUpperCase(Locale.ROOT),
                input.sampleType().strip(), input.normalRange().strip(), input.price());
        try {
            return TestView.from(tests.saveAndFlush(test));
        } catch (DataIntegrityViolationException ex) {
            throw new LabException(CONFLICT, "That test code already exists.");
        }
    }

    @Transactional
    public void deleteTest(Long id) {
        PathologyTest test = findTest(id);
        if (orders.existsByTestId(id)) throw new LabException(CONFLICT, "An order uses this test. It cannot be deleted.");
        tests.delete(test);
        tests.flush();
    }

    @Transactional
    public OrderView createOrder(OrderInput input) {
        TestOrder order = new TestOrder(input.patientName().strip(), input.phone(), findTest(input.testId()), input.orderDate());
        return OrderView.from(orders.saveAndFlush(order));
    }

    public List<OrderView> todayOrders() {
        return orders.findByOrderDateOrderByIdDesc(today()).stream().map(OrderView::from).toList();
    }

    public List<OrderView> orders(OrderStatus status) {
        List<TestOrder> list = status == null
                ? orders.findAllByOrderByIdDesc()
                : orders.findByStatusOrderByIdDesc(status);
        return list.stream().map(OrderView::from).toList();
    }

    public List<OrderView> ordersByStatus(OrderStatus status) {
        return orders(status);
    }

    public OrderView order(Long id) {
        return orders.findWithTestById(id).map(OrderView::from).orElseThrow(() -> new LabException(NOT_FOUND, "Order not found."));
    }

    @Transactional
    public ResultView complete(Long id, ResultInput input) {
        // Serialize submissions for the same order; the unique order_id is a second database safeguard.
        TestOrder order = orders.lockById(id).orElseThrow(() -> new LabException(NOT_FOUND, "Order not found."));
        if (order.getStatus() == OrderStatus.COMPLETED) throw new LabException(CONFLICT, "This order already has a completed result.");
        String notes = input.technicianNotes() == null ? "" : input.technicianNotes().strip();
        TestResult result = results.saveAndFlush(new TestResult(order, input.resultValue().strip(), notes));
        order.complete();
        return ResultView.from(result);
    }

    public ResultView result(Long id) {
        if (!orders.existsById(id)) throw new LabException(NOT_FOUND, "Order not found.");
        return results.findByOrderId(id).map(ResultView::from).orElseThrow(() -> new LabException(NOT_FOUND, "No result has been recorded."));
    }

    public record ReportDownload(String filename, byte[] content) {}

    public ReportDownload reportPdf(Long id) {
        TestOrder order = orders.findWithTestById(id).orElseThrow(() -> new LabException(NOT_FOUND, "Order not found."));
        if (order.getStatus() != OrderStatus.COMPLETED) {
            throw new LabException(CONFLICT, "PDF report is only available after the order is marked Completed.");
        }
        TestResult result = results.findByOrderId(id)
                .orElseThrow(() -> new LabException(NOT_FOUND, "No result has been recorded."));
        String filename = "pathology-report-" + order.getOrderNumber() + ".pdf";
        return new ReportDownload(filename, pdf.render(order, result));
    }
}
