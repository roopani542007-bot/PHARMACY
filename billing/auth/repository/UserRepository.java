package com.pharmacy.auth.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.pharmacy.auth.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    /** All staff of one pharmacy (everyone except the owner), newest first. */
    @Query("select u from User u where u.pharmacy.id = :pharmacyId and u.role.name <> 'OWNER' order by u.id desc")
    List<User> findStaffByPharmacyId(@Param("pharmacyId") Long pharmacyId);
}
