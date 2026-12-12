package com.careconnect.domain;

import jakarta.persistence.*;
import lombok.*;
import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "supervisor_departments")
@IdClass(SupervisorDepartment.Pk.class)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class SupervisorDepartment {
    @Id
    @Column(name = "supervisor_id")
    private UUID supervisorId;

    @Id
    @Column(name = "department_id")
    private UUID departmentId;

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class Pk implements Serializable {
        private UUID supervisorId;
        private UUID departmentId;
    }
}
