package com.pharmacy.delivery.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.core.exception.ProfileSetupRequiredException;
import com.pharmacy.delivery.dto.DeliveryPartnerForm;
import com.pharmacy.delivery.entity.DeliveryPartner;
import com.pharmacy.delivery.repository.DeliveryPartnerRepository;

@Service
public class DeliveryPartnerService {

    public static final List<String> VEHICLE_TYPES = List.of("Bicycle", "Motorbike", "Scooter", "Car", "Van");

    private final DeliveryPartnerRepository partnerRepository;
    private final UserRepository userRepository;

    public DeliveryPartnerService(DeliveryPartnerRepository partnerRepository, UserRepository userRepository) {
        this.partnerRepository = partnerRepository;
        this.userRepository = userRepository;
    }

    /** Returns the partner profile of this user, or sends the user to the profile page. */
    @Transactional(readOnly = true)
    public DeliveryPartner requireProfile(User user) {
        return partnerRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ProfileSetupRequiredException("/delivery/profile?setup=true"));
    }

    @Transactional(readOnly = true)
    public DeliveryPartnerForm load(User user) {
        return partnerRepository.findByUserId(user.getId())
                .map(DeliveryPartnerForm::from)
                .orElseGet(DeliveryPartnerForm::new);
    }

    @Transactional
    public void save(Long userId, DeliveryPartnerForm form) {
        User user = userRepository.findById(userId).orElseThrow();
        DeliveryPartner partner = partnerRepository.findByUserId(userId).orElseGet(() -> {
            DeliveryPartner p = new DeliveryPartner();
            p.setUser(user);
            return p;
        });
        partner.setVehicleType(form.getVehicleType());
        partner.setVehicleNumber(form.getVehicleNumber().trim().toUpperCase());
        partner.setServiceArea(form.getServiceArea().trim());
        partner.setAvailable(form.isAvailable());
        partnerRepository.save(partner);
    }

    @Transactional(readOnly = true)
    public List<DeliveryPartner> availablePartners() {
        return partnerRepository.findByAvailableTrueOrderByIdAsc();
    }
}
