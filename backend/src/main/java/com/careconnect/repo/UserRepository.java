package com.careconnect.repo;

import com.careconnect.domain.Role;
import com.careconnect.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmailIgnoreCase(String email);
    List<User> findByRoleAndDepartmentIdAndActiveTrue(Role role, UUID departmentId);
}
