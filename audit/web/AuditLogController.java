package com.pharmacy.audit.web;

import java.security.Principal;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.pharmacy.audit.entity.AuditLog;
import com.pharmacy.audit.service.AuditService;
import com.pharmacy.auth.entity.User;
import com.pharmacy.core.security.CurrentUserService;

/** The audit trail page. The owner and the auditor can read it. Nobody can change it. */
@Controller
public class AuditLogController {

    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    public AuditLogController(CurrentUserService currentUserService, AuditService auditService) {
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    @GetMapping("/owner/audit-logs")
    public String ownerLogs(Principal principal,
                            @RequestParam(name = "action", required = false) String action,
                            @RequestParam(name = "page", defaultValue = "0") int page,
                            Model model) {
        return show(principal, action, page, model, "/owner/audit-logs");
    }

    @GetMapping("/pharmacist/audit-logs")
    public String auditorLogs(Principal principal,
                              @RequestParam(name = "action", required = false) String action,
                              @RequestParam(name = "page", defaultValue = "0") int page,
                              Model model) {
        return show(principal, action, page, model, "/pharmacist/audit-logs");
    }

    private String show(Principal principal, String action, int page, Model model, String baseUrl) {
        User user = currentUserService.requirePharmacyUser(principal);
        Long pharmacyId = user.getPharmacy().getId();
        Page<AuditLog> logs = auditService.page(pharmacyId, action, page);
        model.addAttribute("logs", logs);
        model.addAttribute("actions", auditService.actions(pharmacyId));
        model.addAttribute("action", action == null ? "" : action);
        model.addAttribute("baseUrl", baseUrl);
        return "audit/list";
    }
}
