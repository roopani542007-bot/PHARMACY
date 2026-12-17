package com.pharmacy.pos.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.pharmacy.pos.entity.SaleReturn;

public interface SaleReturnRepository extends JpaRepository<SaleReturn, Long> {

    List<SaleReturn> findBySaleIdOrderByIdDesc(Long saleId);
}
