package com.pharmacy.audit.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.audit.entity.AuditLog;
import com.pharmacy.audit.repository.AuditLogRepository;
import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.pharmacy.repository.PharmacyRepository;

/**
 * Writes the audit trail. It runs inside the caller's transaction, so an action and its audit
 * line are saved together: you can never have a stock change without its log line.
 */
@Service
public class AuditService {

    private static final int PAGE_SIZE = 25;

    private final AuditLogRepository repository;
    private final PharmacyRepository pharmacyRepository;
    private final UserRepository userRepository;

    public AuditService(AuditLogRepository repository,
                        PharmacyRepository pharmacyRepository,
                        UserRepository userRepository) {
        this.repository = repository;
        this.pharmacyRepository = pharmacyRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void log(User actor, Long pharmacyId, String action, String entityType, Long entityId, String details) {
        AuditLog line = new AuditLog();
        line.setPharmacy(pharmacyRepository.getReferenceById(pharmacyId));
        if (actor != null) {
            line.setUser(userRepository.getReferenceById(actor.getId()));
        }
        line.setAction(action);
        line.setEntityType(entityType);
        line.setEntityId(entityId);
        line.setDetails(details == null ? null : (details.length() > 500 ? details.substring(0, 500) : details));
        repository.save(line);
    }

    @Transactional(readOnly = true)
    public Page<AuditLog> page(Long pharmacyId, String action, int page) {
        PageRequest request = PageRequest.of(Math.max(page, 0), PAGE_SIZE);
        return (action == null || action.isBlank())
                ? repository.findByPharmacyIdOrderByIdDesc(pharmacyId, request)
                : repository.findByPharmacyIdAndActionOrderByIdDesc(pharmacyId, action, request);
    }

    @Transactional(readOnly = true)
    public List<String> actions(Long pharmacyId) {
        return repository.findActions(pharmacyId);
    }
}
