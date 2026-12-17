package com.pharmacy.pharmacy.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.pharmacy.pharmacy.entity.Pharmacy;

public interface PharmacyRepository extends JpaRepository<Pharmacy, Long> {

    boolean existsByLicenseNumber(String licenseNumber);
}
