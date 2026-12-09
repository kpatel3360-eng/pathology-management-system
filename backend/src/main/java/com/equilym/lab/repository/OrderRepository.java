package com.equilym.lab.repository;

import com.equilym.lab.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.util.*;

public interface OrderRepository extends JpaRepository<TestOrder, Long> {
    @EntityGraph(attributePaths = "test")
    List<TestOrder> findByOrderDateOrderByIdDesc(LocalDate date);
    @EntityGraph(attributePaths = "test")
    List<TestOrder> findByStatusOrderByIdDesc(OrderStatus status);
    @EntityGraph(attributePaths = "test")
    List<TestOrder> findAllByOrderByIdDesc();
    @EntityGraph(attributePaths = "test")
    Optional<TestOrder> findWithTestById(Long id);
    Optional<TestOrder> findFirstByPatientNameAndPhoneAndTestIdAndOrderDate(
            String patientName, String phone, Long testId, LocalDate orderDate);
    boolean existsByTestId(Long testId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from TestOrder o where o.id = :id")
    Optional<TestOrder> lockById(@Param("id") Long id);
}
