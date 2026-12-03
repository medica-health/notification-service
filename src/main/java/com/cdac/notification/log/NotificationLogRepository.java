package com.cdac.notification.log;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

    List<NotificationLog> findByAppointmentIdOrderByCreatedAtDesc(UUID appointmentId);
}
