package com.pharmacy.owner.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.pharmacy.auth.entity.Role;
import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.RoleRepository;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.owner.dto.StaffForm;
import com.pharmacy.pharmacy.entity.PharmacyType;
import com.pharmacy.pharmacy.repository.PharmacyRepository;

/** Business logic for the owner to manage the staff of ONE pharmacy. */
@Service
public class StaffService {

    @org.springframework.beans.factory.annotation.Autowired
    private com.pharmacy.audit.service.AuditService auditService;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PharmacyRepository pharmacyRepository;
    private final PasswordEncoder passwordEncoder;

    public StaffService(UserRepository userRepository,
                        RoleRepository roleRepository,
                        PharmacyRepository pharmacyRepository,
                        PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.pharmacyRepository = pharmacyRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /** Small pharmacies can add pharmacists. Large ones can also add the extra roles. */
    public Map<String, String> allowedRoles(PharmacyType type) {
        Map<String, String> roles = new LinkedHashMap<>();
        roles.put("PHARMACIST", "Pharmacist");
        if (type == PharmacyType.LARGE) {
            roles.put("INVENTORY_MANAGER", "Inventory Manager");
            roles.put("PROCUREMENT_OFFICER", "Procurement Officer");
            roles.put("AUDITOR", "Auditor");
        }
        return roles;
    }

    public boolean isRoleAllowed(PharmacyType type, String roleName) {
        return allowedRoles(type).containsKey(roleName);
    }

    public boolean emailExists(String email) {
        return userRepository.existsByEmail(email.trim().toLowerCase());
    }

    public List<User> listStaff(Long pharmacyId) {
        return userRepository.findStaffByPharmacyId(pharmacyId);
    }

    @Transactional
    public User createStaff(User owner, StaffForm form) {
        Role role = roleRepository.findByName(form.getRole()).orElseThrow();

        User staff = new User();
        staff.setFullName(form.getFullName().trim());
        staff.setEmail(form.getEmail().trim().toLowerCase());
        staff.setPhone(form.getPhone().trim());
        staff.setPasswordHash(passwordEncoder.encode(form.getPassword()));
        staff.setRole(role);
        // The staff member always belongs to the OWNER's pharmacy, never one chosen by the browser.
        staff.setPharmacy(pharmacyRepository.getReferenceById(owner.getPharmacy().getId()));
        staff.setEnabled(true);
        User saved = userRepository.save(staff);
        auditService.log(owner, owner.getPharmacy().getId(), "STAFF_CREATED", "User", saved.getId(),
                "Staff account created for " + saved.getFullName() + " with role " + role.getName() + ".");
        return saved;
    }

    /** Enables or disables a staff account, but only inside the owner's own pharmacy. */
    @Transactional
    public User toggleStaff(User owner, Long staffId) {
        User target = userRepository.findById(staffId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        boolean samePharmacy = target.getPharmacy() != null
                && owner.getPharmacy() != null
                && target.getPharmacy().getId().equals(owner.getPharmacy().getId());
        boolean isOwnerAccount = "OWNER".equals(target.getRole().getName());

        if (!samePharmacy || isOwnerAccount) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        target.setEnabled(!target.isEnabled());
        User saved = userRepository.save(target);
        auditService.log(owner, owner.getPharmacy().getId(), "STAFF_STATUS_CHANGED", "User", saved.getId(),
                saved.getFullName() + " was " + (saved.isEnabled() ? "enabled." : "disabled."));
        return saved;
    }

    /** Changes the role of a staff member (User Permissions page), only inside the owner's own pharmacy. */
    @Transactional
    public User changeRole(User owner, Long staffId, String newRole) {
        User target = userRepository.findById(staffId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        boolean samePharmacy = target.getPharmacy() != null
                && owner.getPharmacy() != null
                && target.getPharmacy().getId().equals(owner.getPharmacy().getId());
        if (!samePharmacy || "OWNER".equals(target.getRole().getName())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        if (newRole == null || !isRoleAllowed(owner.getPharmacy().getPharmacyType(), newRole)) {
            throw new com.pharmacy.core.exception.BusinessException("That role is not available for your pharmacy type.");
        }
        String oldRole = target.getRole().getName();
        if (oldRole.equals(newRole)) {
            return target;
        }
        target.setRole(roleRepository.findByName(newRole).orElseThrow());
        User saved = userRepository.save(target);
        auditService.log(owner, owner.getPharmacy().getId(), "ROLE_CHANGED", "User", saved.getId(),
                saved.getFullName() + " changed from " + oldRole + " to " + newRole + ".");
        return saved;
    }
}
