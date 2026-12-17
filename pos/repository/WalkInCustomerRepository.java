package com.pharmacy.pos.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.pharmacy.pos.entity.WalkInCustomer;

public interface WalkInCustomerRepository extends JpaRepository<WalkInCustomer, Long> {

    Optional<WalkInCustomer> findByIdAndPharmacyId(Long id, Long pharmacyId);

    Optional<WalkInCustomer> findByPharmacyIdAndPhone(Long pharmacyId, String phone);

    List<WalkInCustomer> findTop200ByPharmacyIdOrderByNameAsc(Long pharmacyId);

    @Query("select c from WalkInCustomer c where c.pharmacy.id = :pid and "
         + "(lower(c.name) like lower(concat('%', :q, '%')) or c.phone like concat('%', :q, '%')) "
         + "order by c.name asc")
    List<WalkInCustomer> search(@Param("pid") Long pharmacyId, @Param("q") String q);
}
