package com.pharmacy.notification.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.pharmacy.auth.entity.User;

/** Finds the staff members who should receive a pharmacy notification. */
public interface NotificationRecipientRepository extends JpaRepository<User, Long> {

    @Query("select u from User u where u.pharmacy.id = :pid and u.role.name = :role and u.enabled = true")
    List<User> findActiveByPharmacyAndRole(@Param("pid") Long pharmacyId, @Param("role") String roleName);
}
