package com.pharmacy.delivery.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.pharmacy.delivery.entity.Delivery;
import com.pharmacy.delivery.entity.DeliveryStatus;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {

    Optional<Delivery> findTopByOrderIdOrderByIdDesc(Long orderId);

    List<Delivery> findByPartnerIdAndStatusInOrderByIdDesc(Long partnerId, Collection<DeliveryStatus> statuses);

    Optional<Delivery> findByIdAndPartnerId(Long id, Long partnerId);

    long countByPartnerIdAndStatus(Long partnerId, DeliveryStatus status);
}
