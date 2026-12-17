package com.pharmacy.pos.service;

import java.util.List;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.audit.service.AuditService;
import com.pharmacy.auth.entity.User;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.pharmacy.repository.PharmacyRepository;
import com.pharmacy.pos.entity.WalkInCustomer;
import com.pharmacy.pos.repository.WalkInCustomerRepository;

/** Walk-in customer management: add, find, edit. */
@Service
public class WalkInCustomerService {

    private static final Pattern PHONE = Pattern.compile("^[0-9]{10,15}$");

    private final WalkInCustomerRepository repository;
    private final PharmacyRepository pharmacyRepository;
    private final AuditService auditService;

    public WalkInCustomerService(WalkInCustomerRepository repository, PharmacyRepository pharmacyRepository,
                                 AuditService auditService) {
        this.repository = repository;
        this.pharmacyRepository = pharmacyRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<WalkInCustomer> list(Long pharmacyId, String q) {
        return (q == null || q.isBlank())
                ? repository.findTop200ByPharmacyIdOrderByNameAsc(pharmacyId)
                : repository.search(pharmacyId, q.trim());
    }

    @Transactional(readOnly = true)
    public WalkInCustomer get(Long pharmacyId, Long id) {
        return repository.findByIdAndPharmacyId(id, pharmacyId)
                .orElseThrow(() -> new BusinessException("Customer not found."));
    }

    @Transactional(readOnly = true)
    public WalkInCustomer findByPhone(Long pharmacyId, String phone) {
        if (phone == null) {
            return null;
        }
        return repository.findByPharmacyIdAndPhone(pharmacyId, phone.replaceAll("[\\s-]", "")).orElse(null);
    }

    @Transactional
    public WalkInCustomer save(User actor, Long id, String name, String phone, Integer age, String notes) {
        Long pharmacyId = actor.getPharmacy().getId();
        String n = PosService.clean(name, 120);
        if (n == null) {
            throw new BusinessException("Name is required.");
        }
        if (age != null && (age < 0 || age > 120)) {
            throw new BusinessException("Enter a valid age.");
        }
        String p = PosService.clean(phone, 15);
        if (p != null) {
            p = p.replaceAll("[\\s-]", "");
            if (!PHONE.matcher(p).matches()) {
                throw new BusinessException("Enter a valid phone number (digits only, 10 to 15).");
            }
            WalkInCustomer other = repository.findByPharmacyIdAndPhone(pharmacyId, p).orElse(null);
            if (other != null && !other.getId().equals(id)) {
                throw new BusinessException("Another customer already uses this phone number: " + other.getName() + ".");
            }
        }
        WalkInCustomer c = (id == null) ? new WalkInCustomer() : get(pharmacyId, id);
        if (id == null) {
            c.setPharmacy(pharmacyRepository.getReferenceById(pharmacyId));
        }
        c.setName(n);
        c.setPhone(p);
        c.setAge(age);
        c.setNotes(PosService.clean(notes, 500));
        c = repository.save(c);
        auditService.log(actor, pharmacyId, id == null ? "WALKIN_CUSTOMER_ADDED" : "WALKIN_CUSTOMER_EDITED",
                "WalkInCustomer", c.getId(), n);
        return c;
    }
}
