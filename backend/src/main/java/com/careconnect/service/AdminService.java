package com.careconnect.service;

import com.careconnect.common.ApiException;
import com.careconnect.config.DataSeeder;
import com.careconnect.domain.Department;
import com.careconnect.domain.Role;
import com.careconnect.domain.User;
import com.careconnect.dto.Dtos.*;
import com.careconnect.repo.DepartmentRepository;
import com.careconnect.repo.UserRepository;
import com.careconnect.security.AuthUser;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** User & department administration only. Never accesses cases, tasks, or snapshots. */
@Service
public class AdminService {
    private final UserRepository users;
    private final DepartmentRepository departments;
    private final PasswordEncoder encoder;
    private final AuditService audit;

    public AdminService(UserRepository users, DepartmentRepository departments,
                        PasswordEncoder encoder, AuditService audit) {
        this.users = users;
        this.departments = departments;
        this.encoder = encoder;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<AdminUserDto> listUsers() {
        return users.findAll(Sort.by(Sort.Direction.ASC, "email")).stream()
                .map(AdminService::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DepartmentDto> listDepartments() {
        return departments.findByActiveTrueOrderByName().stream()
                .map(d -> new DepartmentDto(d.getId(), d.getCode(), d.getName()))
                .toList();
    }

    @Transactional
    public AdminUserDto setActive(AuthUser me, UUID userId, UpdateUserActiveRequest req) {
        if (me.id().equals(userId) && !req.active()) {
            throw ApiException.badRequest("You cannot deactivate your own account");
        }
        User u = users.findById(userId).orElseThrow(() -> ApiException.notFound("User not found"));
        u.setActive(req.active());
        users.saveAndFlush(u);
        audit.log(me.id(), "USER_STATUS_CHANGED", "USER", u.getId(), Map.of("active", req.active()));
        return toDto(u);
    }

    @Transactional
    public AdminUserDto createStaffUser(AuthUser me, CreateStaffUserRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.findByEmailIgnoreCase(email).isPresent()) {
            throw ApiException.conflict("A user with this email already exists");
        }
        Department dept = departments.findByCodeAndActiveTrue(req.departmentCode().trim().toUpperCase())
                .orElseThrow(() -> ApiException.badRequest("Unknown department: " + req.departmentCode()));

        User u = new User();
        u.setEmail(email);
        u.setFullName(req.fullName().trim());
        u.setRole(Role.STAFF);
        u.setDepartment(dept);
        String rawPwd = (req.password() == null || req.password().isBlank())
                ? DataSeeder.DEMO_PASSWORD : req.password();
        u.setPasswordHash(encoder.encode(rawPwd));
        u.setActive(true);
        users.saveAndFlush(u);

        audit.log(me.id(), "STAFF_USER_CREATED", "USER", u.getId(), Map.of("department", dept.getCode()));
        return toDto(u);
    }

    private static AdminUserDto toDto(User u) {
        Department d = u.getDepartment();
        return new AdminUserDto(u.getId(), u.getEmail(), u.getFullName(), u.getRole().name(),
                d == null ? null : d.getId(), d == null ? null : d.getName(), u.isActive(), u.getCreatedAt());
    }
}
