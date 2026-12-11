package com.careconnect.config;

import com.careconnect.domain.*;
import com.careconnect.repo.DepartmentRepository;
import com.careconnect.repo.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.util.HashMap;
import java.util.Map;

/** Synthetic demo data only. Disable with SEED_DEMO_DATA=false. */
@Component
public class DataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    public static final String DEMO_PASSWORD = "Password123!";

    private final UserRepository users;
    private final DepartmentRepository departments;
    private final PasswordEncoder encoder;
    private final boolean enabled;

    public DataSeeder(UserRepository users, DepartmentRepository departments, PasswordEncoder encoder,
                      @Value("${app.seed-demo-data}") boolean enabled) {
        this.users = users; this.departments = departments; this.encoder = encoder; this.enabled = enabled;
    }

    @Override @Transactional
    public void run(String... args) {
        if (!enabled || users.count() > 0) return;
        Map<String, Department> d = new HashMap<>();
        for (String[] row : new String[][]{
                {"FEES", "Fees & Finance Office"}, {"ACADEMIC", "Academic Office"},
                {"ACCOMMODATION", "Accommodation Services"}, {"WELLBEING", "Wellbeing Service"},
                {"DISABILITY", "Disability Support"}}) {
            d.put(row[0], departments.save(new Department(row[1], row[0])));
        }
        user("student@uni.edu", "Asha Student", Role.STUDENT, null);
        user("student2@uni.edu", "Ben Student", Role.STUDENT, null);
        user("coordinator@uni.edu", "Chris Coordinator", Role.COORDINATOR, null);
        user("fees@uni.edu", "Farah Fees", Role.STAFF, d.get("FEES"));
        user("academic@uni.edu", "Arjun Academic", Role.STAFF, d.get("ACADEMIC"));
        user("accommodation@uni.edu", "Maya Housing", Role.STAFF, d.get("ACCOMMODATION"));
        user("supervisor@uni.edu", "Sam Supervisor", Role.SUPERVISOR, null);
        user("identity@uni.edu", "Ira Identity", Role.IDENTITY_OFFICER, null);
        user("admin@uni.edu", "Ada Admin", Role.ADMIN, null);
        log.info("Seeded demo departments and users (password: {})", DEMO_PASSWORD);
    }

    private void user(String email, String name, Role role, Department dept) {
        User u = new User();
        u.setEmail(email);
        u.setFullName(name);
        u.setRole(role);
        u.setDepartment(dept);
        u.setPasswordHash(encoder.encode(DEMO_PASSWORD));
        users.save(u);
    }
}
