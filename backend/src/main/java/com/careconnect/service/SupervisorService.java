package com.careconnect.service;

import com.careconnect.domain.*;
import com.careconnect.dto.Dtos.*;
import com.careconnect.repo.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** Metadata-only oversight. Never exposes snapshot field values. */
@Service
public class SupervisorService {
    private static final EnumSet<TaskStatus> ACTIVE =
            EnumSet.of(TaskStatus.AWAITING_CONSENT, TaskStatus.OPEN, TaskStatus.IN_PROGRESS);

    private final TaskRepository tasks;
    private final SupportCaseRepository cases;

    public SupervisorService(TaskRepository tasks, SupportCaseRepository cases) { this.tasks = tasks; this.cases = cases; }

    // TODO(remaining): scope to the supervisor's assigned departments instead of all departments.
    @Transactional(readOnly = true)
    public SupervisorOverviewDto overview() {
        List<Task> all = tasks.findAll();
        Map<String, Long> byStatus = new TreeMap<>();
        Map<String, Map<String, Long>> byDept = new TreeMap<>();
        for (Task t : all) {
            byStatus.merge(t.getStatus().name(), 1L, Long::sum);
            byDept.computeIfAbsent(t.getDepartment().getName(), k -> new TreeMap<>())
                  .merge(t.getStatus().name(), 1L, Long::sum);
        }
        Instant now = Instant.now();
        List<OverdueTaskDto> overdue = tasks.findByDueAtBeforeAndStatusIn(now, ACTIVE).stream()
                .sorted(Comparator.comparing(Task::getDueAt))
                .map(t -> new OverdueTaskDto(t.getId(), t.getDepartment().getName(), t.getTaskType(),
                        t.getStatus().name(), t.getDueAt(), Duration.between(t.getDueAt(), now).toDays()))
                .toList();
        return new SupervisorOverviewDto(byStatus, byDept, overdue, cases.count());
    }
}
