package com.pharmacy.pharmacy.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.pharmacy.dto.PharmacySetupForm;
import com.pharmacy.pharmacy.entity.Pharmacy;
import com.pharmacy.pharmacy.entity.PharmacyBranch;
import com.pharmacy.pharmacy.entity.PharmacyType;
import com.pharmacy.pharmacy.repository.PharmacyBranchRepository;
import com.pharmacy.pharmacy.repository.PharmacyRepository;

/** Business logic for creating a pharmacy. */
@Service
public class PharmacyService {

    private final PharmacyRepository pharmacyRepository;
    private final PharmacyBranchRepository branchRepository;
    private final UserRepository userRepository;

    public PharmacyService(PharmacyRepository pharmacyRepository,
                           PharmacyBranchRepository branchRepository,
                           UserRepository userRepository) {
        this.pharmacyRepository = pharmacyRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
    }

    public boolean licenseExists(String licenseNumber) {
        return pharmacyRepository.existsByLicenseNumber(licenseNumber.trim());
    }

    /**
     * Creates the pharmacy, its main branch, and links the owner to it.
     * All three steps succeed together or none are saved (@Transactional).
     */
    @Transactional
    public Pharmacy createPharmacy(Long ownerId, PharmacySetupForm form) {
        User owner = userRepository.findById(ownerId).orElseThrow();
        if (owner.getPharmacy() != null) {
            throw new IllegalStateException("This owner already has a pharmacy.");
        }

        Pharmacy pharmacy = new Pharmacy();
        pharmacy.setName(form.getName().trim());
        pharmacy.setPharmacyType(PharmacyType.valueOf(form.getPharmacyType()));
        pharmacy.setLicenseNumber(form.getLicenseNumber().trim());
        pharmacy.setAddress(form.getAddress().trim());
        pharmacy.setCity(form.getCity().trim());
        pharmacy.setPhone(form.getPhone().trim());
        pharmacy = pharmacyRepository.save(pharmacy);

        PharmacyBranch branch = new PharmacyBranch();
        branch.setPharmacy(pharmacy);
        branch.setName("Main Branch");
        branch.setAddress(pharmacy.getAddress());
        branch.setMain(true);
        branchRepository.save(branch);

        owner.setPharmacy(pharmacy);
        userRepository.save(owner);
        return pharmacy;
    }
}
