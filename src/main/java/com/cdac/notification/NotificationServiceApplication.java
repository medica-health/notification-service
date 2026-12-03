package com.cdac.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * notification-service (port 8085), internal only: sends email through Resend and SMS through Twilio,
 * logs every attempt in the {@code notifications} schema, and runs the 24-hour reminder job.
 * Design document 9.7; SRS 4.8. The gateway routes nothing here; other services call
 * {@code POST /api/internal/notifications}.
 */
@SpringBootApplication
@EnableScheduling
public class NotificationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotificationServiceApplication.class, args);
    }
}
