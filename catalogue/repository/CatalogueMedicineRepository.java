package com.pharmacy.catalogue.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.pharmacy.medicine.entity.Medicine;

/** Medicine queries used by the customer catalogue. Only ACTIVE medicines are visible. */
public interface CatalogueMedicineRepository extends JpaRepository<Medicine, Long> {

    /** q = "" means no text filter, cat = 0 means all categories. */
    @Query("select m from Medicine m where m.pharmacy.id = :pid and m.active = true "
         + "and (:q = '' or lower(m.name) like lower(concat('%', :q, '%')) "
         + "     or lower(m.genericName) like lower(concat('%', :q, '%'))) "
         + "and (:cat = 0 or m.category.id = :cat) "
         + "order by m.name")
    List<Medicine> findCatalogue(@Param("pid") Long pharmacyId, @Param("q") String q, @Param("cat") Long categoryId);

    Optional<Medicine> findByIdAndPharmacyIdAndActiveTrue(Long id, Long pharmacyId);
}
