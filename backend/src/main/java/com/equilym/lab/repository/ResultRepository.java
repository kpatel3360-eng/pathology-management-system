package com.equilym.lab.repository;

import com.equilym.lab.entity.TestResult;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ResultRepository extends JpaRepository<TestResult, Long> {
    Optional<TestResult> findByOrderId(Long orderId);
}
