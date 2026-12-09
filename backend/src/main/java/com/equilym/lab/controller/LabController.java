package com.equilym.lab.controller;

import com.equilym.lab.dto.LabDtos.*;
import com.equilym.lab.entity.OrderStatus;
import com.equilym.lab.service.LabService;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api")
public class LabController {
    private final LabService lab;
    public LabController(LabService lab) { this.lab = lab; }

    @GetMapping("/lab-date")
    public Map<String, LocalDate> date() { return Map.of("today", lab.today()); }

    @GetMapping("/tests")
    public List<TestView> tests(@RequestParam(defaultValue = "") String name) { return lab.tests(name); }

    @PostMapping("/tests") @ResponseStatus(HttpStatus.CREATED)
    public TestView add(@Valid @RequestBody TestInput input) { return lab.saveTest(null, input); }

    @PutMapping("/tests/{id}")
    public TestView edit(@PathVariable Long id, @Valid @RequestBody TestInput input) { return lab.saveTest(id, input); }

    @DeleteMapping("/tests/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { lab.deleteTest(id); }

    @PostMapping("/orders") @ResponseStatus(HttpStatus.CREATED)
    public OrderView create(@Valid @RequestBody OrderInput input) { return lab.createOrder(input); }

    @GetMapping("/orders/today")
    public List<OrderView> today() { return lab.todayOrders(); }

    @GetMapping("/orders")
    public List<OrderView> orders(@RequestParam(required = false) OrderStatus status) { return lab.orders(status); }

    @GetMapping("/orders/{id}")
    public OrderView detail(@PathVariable Long id) { return lab.order(id); }

    @PostMapping("/orders/{id}/result") @ResponseStatus(HttpStatus.CREATED)
    public ResultView complete(@PathVariable Long id, @Valid @RequestBody ResultInput input) { return lab.complete(id, input); }

    @GetMapping("/orders/{id}/result")
    public ResultView result(@PathVariable Long id) { return lab.result(id); }

    @GetMapping("/orders/{id}/report")
    public ResponseEntity<byte[]> report(@PathVariable Long id) {
        LabService.ReportDownload download = lab.reportPdf(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(download.filename()).build().toString())
                .body(download.content());
    }
}
