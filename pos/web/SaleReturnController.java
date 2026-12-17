package com.pharmacy.pos.web;

import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.billing.entity.Sale;
import com.pharmacy.billing.entity.SaleItem;
import com.pharmacy.billing.repository.SaleItemRepository;
import com.pharmacy.billing.repository.SaleRepository;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.pos.service.SaleReturnService;

/** Return screen for a walk-in bill. Pharmacist only (/pharmacist/sales/** in SecurityConfig). */
@Controller
public class SaleReturnController {

    private final CurrentUserService currentUserService;
    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final SaleReturnService returnService;

    public SaleReturnController(CurrentUserService currentUserService, SaleRepository saleRepository,
                                SaleItemRepository saleItemRepository, SaleReturnService returnService) {
        this.currentUserService = currentUserService;
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.returnService = returnService;
    }

    @GetMapping("/pharmacist/sales/{id}/return")
    public String form(Principal principal, @PathVariable("id") Long id, Model model,
                       RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        Sale sale = saleRepository.findByIdAndPharmacyId(id, user.getPharmacy().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Bill not found"));
        List<SaleItem> lines = saleItemRepository.findBySaleIdOrderByIdAsc(sale.getId());
        if (!returnService.canReturn(sale, lines)) {
            redirectAttributes.addFlashAttribute("flashError", "This bill cannot take returns (counter bills only, within "
                    + SaleReturnService.RETURN_WINDOW_DAYS + " days, and only while items are left to return).");
            return "redirect:/pharmacist/sales/" + id;
        }
        model.addAttribute("sale", sale);
        model.addAttribute("lines", lines);
        model.addAttribute("windowDays", SaleReturnService.RETURN_WINDOW_DAYS);
        return "pos/return";
    }

    @PostMapping("/pharmacist/sales/{id}/return")
    public String submit(Principal principal, @PathVariable("id") Long id,
                         @RequestParam Map<String, String> params,
                         @RequestParam(name = "reason", required = false) String reason,
                         @RequestParam(name = "condition", required = false) String condition,
                         @RequestParam(name = "note", required = false) String note,
                         RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        Map<Long, Integer> quantities = new HashMap<>();
        for (Map.Entry<String, String> e : params.entrySet()) {
            if (e.getKey().startsWith("qty_") && e.getValue() != null && !e.getValue().isBlank()) {
                try {
                    quantities.put(Long.valueOf(e.getKey().substring(4)), Integer.parseInt(e.getValue().trim()));
                } catch (NumberFormatException ex) {
                    redirectAttributes.addFlashAttribute("flashError", "Quantities must be whole numbers.");
                    return "redirect:/pharmacist/sales/" + id + "/return";
                }
            }
        }
        try {
            var ret = returnService.processReturn(user, id, quantities, reason, condition, note);
            redirectAttributes.addFlashAttribute("flashSuccess",
                    "Return saved. Refund to the customer: Rs. " + ret.getRefundAmount() + ".");
            return "redirect:/pharmacist/sales/" + id;
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("flashError", e.getMessage());
            return "redirect:/pharmacist/sales/" + id + "/return";
        }
    }
}
