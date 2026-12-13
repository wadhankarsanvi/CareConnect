package com.careconnect;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import java.util.TimeZone;

@SpringBootApplication
@EnableScheduling
public class CareConnectApplication {
    public static void main(String[] args) {
        // Avoids "invalid value for parameter TimeZone" on machines using legacy zone names (e.g. Asia/Calcutta)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(CareConnectApplication.class, args);
    }
}