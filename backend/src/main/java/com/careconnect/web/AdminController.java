package com.careconnect.web;

import com.careconnect.dto.Dtos.*;
import com.careconnect.security.AuthUser;
import com.careconnect.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {
    private final AdminService admin;

    public AdminController(AdminService admin) {
        this.admin = admin;
    }

    @GetMapping("/users")
    public List<AdminUserDto> users() {
        return admin.listUsers();
    }

    @GetMapping("/departments")
    public List<DepartmentDto> departments() {
        return admin.listDepartments();
    }

    @PatchMapping("/users/{id}/active")
    public AdminUserDto setActive(@AuthenticationPrincipal AuthUser me, @PathVariable UUID id,
                                  @Valid @RequestBody UpdateUserActiveRequest req) {
        return admin.setActive(me, id, req);
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminUserDto createStaff(@AuthenticationPrincipal AuthUser me,
                                    @Valid @RequestBody CreateStaffUserRequest req) {
        return admin.createStaffUser(me, req);
    }
}
