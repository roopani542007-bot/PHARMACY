package com.pharmacy.purchase.web;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.pharmacy.entity.PharmacyBranch;
import com.pharmacy.pharmacy.repository.PharmacyBranchRepository;
import com.pharmacy.purchase.dto.ReceiveCheck;
import com.pharmacy.purchase.dto.ReceiveLine;
import com.pharmacy.purchase.entity.PurchaseOrder;
import com.pharmacy.purchase.entity.PurchaseOrderItem;
import com.pharmacy.purchase.entity.PurchaseStatus;
import com.pharmacy.purchase.service.PurchaseService;
import com.pharmacy.purchase.service.ReceivingService;

/** "Pharmacy verifies received stock": the receiving page of a purchase order. */
@Controller
public class ReceivingController {

    private final CurrentUserService currentUserService;
    private final PurchaseService purchaseService;
    private final ReceivingService receivingService;
    private final PharmacyBranchRepository branchRepository;

    public ReceivingController(CurrentUserService currentUserService,
                               PurchaseService purchaseService,
                               ReceivingService receivingService,
                               PharmacyBranchRepository branchRepository) {
        this.currentUserService = currentUserService;
        this.purchaseService = purchaseService;
        this.receivingService = receivingService;
        this.branchRepository = branchRepository;
    }

    @GetMapping("/pharmacist/receiving/{id}")
    public String page(Principal principal,
                       @PathVariable("id") Long id,
                       Model model,
                       RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        PurchaseOrder po = purchaseService.get(user.getPharmacy().getId(), id);
        if (po.getStatus() != PurchaseStatus.CONFIRMED && po.getStatus() != PurchaseStatus.DISPATCHED) {
            redirectAttributes.addFlashAttribute("flashError",
                    "Stock can be received only after the supplier confirms the order.");
            return "redirect:/pharmacist/purchases/" + id;
        }
        List<PharmacyBranch> branches = branchRepository.findByPharmacyIdOrderByMainDescNameAsc(user.getPharmacy().getId());
        Map<String, String> vals = new java.util.HashMap<>();
        for (PurchaseOrderItem item : purchaseService.items(po.getId())) {
            if (item.getManufactureDate() != null) {
                vals.put("mfg_" + item.getId(), item.getManufactureDate().toString());
            }
            if (item.getExpiryDate() != null) {
                vals.put("exp_" + item.getId(), item.getExpiryDate().toString());
            }
        }
        fill(model, po, branches, vals);
        model.addAttribute("branchId", branches.isEmpty() ? null : branches.get(0).getId());
        return "purchase/receive";
    }

    @PostMapping("/pharmacist/receiving/{id}")
    public String submit(Principal principal,
                         @PathVariable("id") Long id,
                         @RequestParam Map<String, String> params,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        PurchaseOrder po = purchaseService.get(user.getPharmacy().getId(), id);
        List<PharmacyBranch> branches = branchRepository.findByPharmacyIdOrderByMainDescNameAsc(user.getPharmacy().getId());

        Long branchId = parseLong(params.get("branchId"));
        List<ReceiveLine> lines = new ArrayList<>();
        for (PurchaseOrderItem item : purchaseService.items(po.getId())) {
            String k = String.valueOf(item.getId());
            lines.add(new ReceiveLine(item.getId(), params.get("received_" + k), params.get("damaged_" + k),
                    params.get("batch_" + k), params.get("mfg_" + k), params.get("exp_" + k), params.get("sell_" + k)));
        }

        ReceiveCheck check = receivingService.check(user, id, branchId, lines);
        boolean showAgain = false;
        if (check.hasErrors()) {
            model.addAttribute("errors", check.getErrors());
            showAgain = true;
        } else if (check.hasWarnings()) {
            boolean accepted = "on".equals(params.get("confirm"))
                    && check.getWarningKey().equals(params.get("warningKey"));
            if (!accepted) {
                model.addAttribute("warnings", check.getWarnings());
                model.addAttribute("warningKey", check.getWarningKey());
                showAgain = true;
            }
        }
        if (showAgain) {
            fill(model, po, branches, params);
            model.addAttribute("branchId", branchId);
            return "purchase/receive";
        }

        try {
            receivingService.receive(user, id, branchId, lines);
            redirectAttributes.addFlashAttribute("flashSuccess",
                    "Stock received. The inventory and the stock history were updated.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/pharmacist/purchases/" + id;
    }

    private void fill(Model model, PurchaseOrder po, List<PharmacyBranch> branches, Map<String, String> vals) {
        model.addAttribute("po", po);
        model.addAttribute("items", purchaseService.items(po.getId()));
        model.addAttribute("branches", branches);
        model.addAttribute("vals", vals);
    }

    private Long parseLong(String text) {
        try {
            return (text == null || text.isBlank()) ? null : Long.valueOf(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
