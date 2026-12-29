package com.dodibo.learncore.notification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SentNotificationRepository extends JpaRepository<SentNotification, Long> {
}
