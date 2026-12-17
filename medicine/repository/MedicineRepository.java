package com.pharmacy.medicine.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.pharmacy.medicine.entity.Medicine;

public interface MedicineRepository extends JpaRepository<Medicine, Long> {

    List<Medicine> findByPharmacyIdOrderByNameAsc(Long pharmacyId);

    List<Medicine> findByPharmacyIdAndActiveTrueOrderByNameAsc(Long pharmacyId);

    /** Always filtered by pharmacy, so one pharmacy can never open another's medicine. */
    Optional<Medicine> findByIdAndPharmacyId(Long id, Long pharmacyId);

    List<Medicine> findByPharmacyIdAndNameIgnoreCaseAndStrengthIgnoreCaseAndDosageForm(
            Long pharmacyId, String name, String strength, String dosageForm);

    @Query("select m from Medicine m where m.pharmacy.id = :pid and "
         + "(lower(m.name) like lower(concat('%', :q, '%')) "
         + " or lower(m.genericName) like lower(concat('%', :q, '%'))) "
         + "order by m.name")
    List<Medicine> search(@Param("pid") Long pharmacyId, @Param("q") String q);
}
