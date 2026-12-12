package com.careconnect;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import java.util.TimeZone;

@SpringBootApplication
public class CareConnectApplication {
    public static void main(String[] args) {
        // Avoids "invalid value for parameter TimeZone" on machines using legacy zone names (e.g. Asia/Calcutta)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(CareConnectApplication.class, args);
    }
}