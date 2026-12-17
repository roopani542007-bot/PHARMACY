package com.pharmacy.purchase.web;

import java.security.Principal;
import java.util.Set;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.core.storage.SecureFileStorage;
import com.pharmacy.purchase.entity.PurchaseOrder;
import com.pharmacy.purchase.repository.PurchaseOrderRepository;
import com.pharmacy.purchase.service.SupplierOrderService;

/**
 * Sends a supplier invoice to the browser, but ONLY to the supplier who uploaded it
 * or to staff / owner of the pharmacy that placed the purchase order.
 */
@Controller
public class InvoiceFileController {

    private static final Set<String> PHARMACY_ROLES =
            Set.of("OWNER", "PHARMACIST", "PROCUREMENT_OFFICER", "INVENTORY_MANAGER", "AUDITOR");

    private final CurrentUserService currentUserService;
    private final PurchaseOrderRepository orderRepository;
    private final SecureFileStorage storage;

    public InvoiceFileController(CurrentUserService currentUserService,
                                 PurchaseOrderRepository orderRepository,
                                 SecureFileStorage storage) {
        this.currentUserService = currentUserService;
        this.orderRepository = orderRepository;
        this.storage = storage;
    }

    @GetMapping("/files/invoices/{poId}")
    public ResponseEntity<Resource> invoice(Principal principal, @PathVariable("poId") Long poId) {
        User user = currentUserService.getUser(principal);
        PurchaseOrder po = orderRepository.findById(poId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found"));
        if (po.getInvoiceFile() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No invoice uploaded");
        }

        boolean isSupplier = po.getSupplier().getUser().getId().equals(user.getId());
        boolean isPharmacySide = PHARMACY_ROLES.contains(user.getRole().getName())
                && user.getPharmacy() != null
                && user.getPharmacy().getId().equals(po.getPharmacy().getId());
        if (!isSupplier && !isPharmacySide) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        Resource file = storage.load(SupplierOrderService.INVOICE_FOLDER, po.getInvoiceFile());
        String type = po.getInvoiceContentType();
        String extension = "application/pdf".equals(type) ? "pdf" : ("image/png".equals(type) ? "png" : "jpg");
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(type))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"invoice-" + po.getPoNumber() + "." + extension + "\"")
                .cacheControl(CacheControl.noStore())
                .body(file);
    }
}
