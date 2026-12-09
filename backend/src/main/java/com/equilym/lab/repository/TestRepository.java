package com.equilym.lab.repository;

import com.equilym.lab.entity.PathologyTest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TestRepository extends JpaRepository<PathologyTest, Long> {
    List<PathologyTest> findByNameContainingIgnoreCaseOrderByNameAscIdAsc(String name);
    Optional<PathologyTest> findByCodeIgnoreCase(String code);
}
