package com.careconnect.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TaskRequestExpiryJob {
    private final TaskRequestService requests;

    public TaskRequestExpiryJob(TaskRequestService requests) {
        this.requests = requests;
    }

    @Scheduled(cron = "0 0 * * * *")
    public void expireRequests() {
        requests.expireOverdue();
    }
}
