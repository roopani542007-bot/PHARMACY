package com.pharmacy.pos.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.pharmacy.pos.entity.SaleReturnItem;

public interface SaleReturnItemRepository extends JpaRepository<SaleReturnItem, Long> {

    List<SaleReturnItem> findBySaleReturnSaleIdOrderByIdAsc(Long saleId);
}
