package com.careconnect.service;

import com.careconnect.domain.Task;
import com.careconnect.domain.User;
import com.careconnect.dto.Dtos.*;

final class Mapper {
    private Mapper() {}

    static UserDto user(User u) {
        var d = u.getDepartment();
        return new UserDto(u.getId(), u.getEmail(), u.getFullName(), u.getRole().name(),
                d == null ? null : d.getId(), d == null ? null : d.getCode(), d == null ? null : d.getName());
    }

    static TaskSummaryDto taskSummary(Task t) {
        return new TaskSummaryDto(t.getId(), t.getDepartment().getCode(), t.getDepartment().getName(),
                t.getTaskType(), t.getPurpose(), t.getStatus().name(), t.getDueAt(),
                t.getApprovedSnapshotVersion() != null);
    }
}
