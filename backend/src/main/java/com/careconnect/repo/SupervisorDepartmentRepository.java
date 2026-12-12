package com.careconnect.repo;

import com.careconnect.domain.SupervisorDepartment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface SupervisorDepartmentRepository extends JpaRepository<SupervisorDepartment, SupervisorDepartment.Pk> {
    List<SupervisorDepartment> findBySupervisorId(UUID supervisorId);
}
