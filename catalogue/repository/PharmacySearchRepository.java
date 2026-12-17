package com.pharmacy.catalogue.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.pharmacy.pharmacy.entity.Pharmacy;

public interface PharmacySearchRepository extends JpaRepository<Pharmacy, Long> {

    /** q = "" lists all pharmacies. Searches name and city. */
    @Query("select p from Pharmacy p where :q = '' or lower(p.name) like lower(concat('%', :q, '%')) "
         + "or lower(p.city) like lower(concat('%', :q, '%')) order by p.name")
    List<Pharmacy> search(@Param("q") String q);
}
