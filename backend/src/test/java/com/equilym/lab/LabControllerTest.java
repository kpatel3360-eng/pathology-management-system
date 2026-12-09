package com.equilym.lab;

import com.equilym.lab.controller.LabController;
import com.equilym.lab.dto.LabDtos.*;
import com.equilym.lab.entity.OrderStatus;
import com.equilym.lab.exception.ApiErrors;
import com.equilym.lab.exception.LabException;
import com.equilym.lab.service.LabService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(LabController.class)
@Import(ApiErrors.class)
class LabControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private LabService lab;

    @Test
    void testMasterEndpointsValidateAndReturnExpectedStatus() throws Exception {
        TestView test = new TestView(1L, "Complete Blood Count", "CBC01", "Blood", "13-17 g/dL", new BigDecimal("450.00"));
        when(lab.saveTest(isNull(), any(TestInput.class))).thenReturn(test);
        when(lab.tests("Blood")).thenReturn(List.of(test));

        mvc.perform(post("/api/tests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Complete Blood Count\",\"code\":\"cbc01\",\"sampleType\":\"Blood\",\"normalRange\":\"13-17 g/dL\",\"price\":450.00}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("CBC01"));

        mvc.perform(post("/api/tests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" \",\"code\":\"BAD CODE\",\"sampleType\":\"Blood\",\"normalRange\":\"13-17\",\"price\":-5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());

        mvc.perform(get("/api/tests").param("name", "Blood"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Complete Blood Count"));
    }

    @Test
    void orderAndResultWorkflowEndpointsWorkEndToEnd() throws Exception {
        TestView test = new TestView(1L, "Blood Glucose", "GLU01", "Blood", "70-140 mg/dL", new BigDecimal("150.00"));
        LocalDate today = LocalDate.of(2026, 12, 9);
        OrderView pending = new OrderView(12L, "LAB-000012", "Rohan Mehta", "+12025550102", test, today, OrderStatus.PENDING);
        ResultView completed = new ResultView("96 mg/dL", "", Instant.parse("2026-12-09T09:00:00Z"));

        when(lab.createOrder(any(OrderInput.class))).thenReturn(pending);
        when(lab.todayOrders()).thenReturn(List.of(pending));
        when(lab.orders(null)).thenReturn(List.of(pending));
        when(lab.complete(eq(12L), any(ResultInput.class))).thenReturn(completed);
        when(lab.result(12L)).thenReturn(completed);
        when(lab.result(999L)).thenThrow(new LabException(HttpStatus.NOT_FOUND, "Order not found."));
        when(lab.reportPdf(12L)).thenReturn(new LabService.ReportDownload("pathology-report-LAB-000012.pdf", "%PDF-1.5\n".getBytes()));
        when(lab.reportPdf(15L)).thenThrow(new LabException(HttpStatus.CONFLICT, "PDF report is only available after the order is marked Completed."));

        mvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientName\":\"Rohan Mehta\",\"phone\":\"+12025550102\",\"testId\":1,\"orderDate\":\"2026-12-09\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderNumber").value("LAB-000012"));

        mvc.perform(get("/api/orders/today"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PENDING"));

        mvc.perform(get("/api/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(12));

        mvc.perform(post("/api/orders/12/result")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resultValue\":\"96 mg/dL\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.resultValue").value("96 mg/dL"));

        mvc.perform(get("/api/orders/12/result"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultValue").value("96 mg/dL"));

        mvc.perform(get("/api/orders/999/result"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Order not found."));

        mvc.perform(get("/api/orders/12/report"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("pathology-report-LAB-000012.pdf")));

        mvc.perform(get("/api/orders/15/report"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("PDF report is only available after the order is marked Completed."));
    }
}
