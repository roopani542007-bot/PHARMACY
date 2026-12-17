package com.pharmacy.pharmacy.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.pharmacy.pharmacy.entity.PharmacyBranch;

public interface PharmacyBranchRepository extends JpaRepository<PharmacyBranch, Long> {

    /** Branches of one pharmacy, main branch first. */
    List<PharmacyBranch> findByPharmacyIdOrderByMainDescNameAsc(Long pharmacyId);

    /** Used to make sure a branch id sent by the browser really belongs to this pharmacy. */
    Optional<PharmacyBranch> findByIdAndPharmacyId(Long id, Long pharmacyId);
}
