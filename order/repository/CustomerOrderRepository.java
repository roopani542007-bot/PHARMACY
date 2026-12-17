package com.pharmacy.order.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.pharmacy.order.entity.CustomerOrder;
import com.pharmacy.order.entity.OrderStatus;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {

    List<CustomerOrder> findByCustomerIdOrderByIdDesc(Long customerUserId);

    List<CustomerOrder> findTop3ByCustomerIdOrderByIdDesc(Long customerUserId);

    Optional<CustomerOrder> findByIdAndCustomerId(Long id, Long customerUserId);

    Optional<CustomerOrder> findByIdAndPharmacyId(Long id, Long pharmacyId);

    List<CustomerOrder> findByPharmacyIdOrderByIdDesc(Long pharmacyId);

    List<CustomerOrder> findByPharmacyIdAndStatusOrderByIdDesc(Long pharmacyId, OrderStatus status);

    Optional<CustomerOrder> findByPrescriptionId(Long prescriptionId);
}
