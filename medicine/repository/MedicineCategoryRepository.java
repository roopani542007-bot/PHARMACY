package com.pharmacy.medicine.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.pharmacy.medicine.entity.MedicineCategory;

public interface MedicineCategoryRepository extends JpaRepository<MedicineCategory, Long> {

    List<MedicineCategory> findAllByOrderByNameAsc();
}
