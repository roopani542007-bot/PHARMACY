package com.pharmacy.audit.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.pharmacy.audit.entity.AuditLog;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    Page<AuditLog> findByPharmacyIdOrderByIdDesc(Long pharmacyId, Pageable pageable);

    Page<AuditLog> findByPharmacyIdAndActionOrderByIdDesc(Long pharmacyId, String action, Pageable pageable);

    @Query("select distinct a.action from AuditLog a where a.pharmacy.id = :pid order by a.action")
    List<String> findActions(@Param("pid") Long pharmacyId);
}
