package com.pharmacy.owner.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.audit.service.AuditService;
import com.pharmacy.auth.entity.User;
import com.pharmacy.pharmacy.entity.Pharmacy;
import com.pharmacy.pharmacy.repository.PharmacyRepository;

/** Pharmacy settings the owner can change. */
@Service
public class PharmacySettingsService {

    private final PharmacyRepository pharmacyRepository;
    private final AuditService auditService;

    public PharmacySettingsService(PharmacyRepository pharmacyRepository, AuditService auditService) {
        this.pharmacyRepository = pharmacyRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Pharmacy get(Long pharmacyId) {
        return pharmacyRepository.findById(pharmacyId).orElseThrow();
    }

    @Transactional
    public void setSharing(User owner, boolean enabled) {
        Pharmacy p = pharmacyRepository.findById(owner.getPharmacy().getId()).orElseThrow();
        if (p.isSharingEnabled() == enabled) {
            return;
        }
        p.setSharingEnabled(enabled);
        pharmacyRepository.save(p);
        auditService.log(owner, p.getId(), enabled ? "SHARING_ENABLED" : "SHARING_DISABLED", "Pharmacy", p.getId(),
                enabled ? "The pharmacy joined stock sharing." : "The pharmacy left stock sharing.");
    }
}
