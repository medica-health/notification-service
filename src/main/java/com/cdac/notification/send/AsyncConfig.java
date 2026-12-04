package com.cdac.notification.send;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * The pool that delivers notifications in the background, so {@code POST /api/internal/notifications}
 * answers 202 without waiting on Resend or Twilio.
 *
 * <p>Bounded on purpose: Resend's default limit is a few requests per second, and a burst (say, a clinic
 * cancelling a day of appointments) should queue rather than open hundreds of connections. When the queue
 * is full the endpoint answers 503 and the caller's own failure handling applies.
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    public static final String EXECUTOR = "notificationExecutor";

    @Bean(name = EXECUTOR)
    public ThreadPoolTaskExecutor notificationExecutor(@Value("${app.notifications.threads:4}") int threads,
                                                       @Value("${app.notifications.queue-capacity:1000}") int queue) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(threads);
        executor.setMaxPoolSize(threads);
        executor.setQueueCapacity(queue);
        executor.setThreadNamePrefix("notify-");
        // Let queued messages go out on a normal shutdown (rolling deploys).
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(20);
        return executor;
    }
}
