package com.pharmacy.notification.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.notification.entity.Notification;
import com.pharmacy.notification.repository.NotificationRecipientRepository;
import com.pharmacy.notification.repository.NotificationRepository;

/** Creates and reads notifications. Other modules call this; it calls no other module. */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationRecipientRepository recipientRepository;
    private final UserRepository userRepository;

    public NotificationService(NotificationRepository notificationRepository,
                               NotificationRecipientRepository recipientRepository,
                               UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.recipientRepository = recipientRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void notifyUser(Long userId, String title, String message, String link) {
        Notification n = new Notification();
        n.setUser(userRepository.getReferenceById(userId));
        n.setTitle(cut(title, 150));
        n.setMessage(cut(message, 500));
        n.setLink(link);
        notificationRepository.save(n);
    }

    /** Tells every active PHARMACIST of the pharmacy (they handle orders and prescriptions). */
    @Transactional
    public void notifyPharmacists(Long pharmacyId, String title, String message, String link) {
        List<User> pharmacists = recipientRepository.findActiveByPharmacyAndRole(pharmacyId, "PHARMACIST");
        for (User u : pharmacists) {
            notifyUser(u.getId(), title, message, link);
        }
    }

    /** Tells every active user with the given role (for example OWNER) of the pharmacy. */
    @Transactional
    public void notifyRole(Long pharmacyId, String roleName, String title, String message, String link) {
        for (User u : recipientRepository.findActiveByPharmacyAndRole(pharmacyId, roleName)) {
            notifyUser(u.getId(), title, message, link);
        }
    }

    @Transactional(readOnly = true)
    public List<Notification> latest(Long userId) {
        return notificationRepository.findTop50ByUserIdOrderByIdDesc(userId);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public void markAllRead(Long userId) {
        notificationRepository.markAllRead(userId);
    }

    private String cut(String text, int max) {
        return (text == null || text.length() <= max) ? text : text.substring(0, max);
    }
}
