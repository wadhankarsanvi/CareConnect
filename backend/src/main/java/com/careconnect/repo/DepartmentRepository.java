package com.careconnect.repo;

import com.careconnect.domain.Department;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DepartmentRepository extends JpaRepository<Department, UUID> {
    Optional<Department> findByCodeAndActiveTrue(String code);
    List<Department> findByActiveTrueOrderByName();
}
