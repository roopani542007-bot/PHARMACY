package com.pharmacy.pos.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.billing.repository.SaleRepository;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.pos.entity.WalkInCustomer;
import com.pharmacy.pos.service.WalkInCustomerService;

/** Walk-in customer management. Pharmacist only (see SecurityConfig). */
@Controller
public class WalkInCustomerController {

    private final CurrentUserService currentUserService;
    private final WalkInCustomerService customerService;
    private final SaleRepository saleRepository;

    public WalkInCustomerController(CurrentUserService currentUserService, WalkInCustomerService customerService,
                                    SaleRepository saleRepository) {
        this.currentUserService = currentUserService;
        this.customerService = customerService;
        this.saleRepository = saleRepository;
    }

    @GetMapping("/pharmacist/walk-in-customers")
    public String list(Principal principal, @RequestParam(name = "q", required = false) String q, Model model) {
        User user = currentUserService.requirePharmacyUser(principal);
        model.addAttribute("customers", customerService.list(user.getPharmacy().getId(), q));
        model.addAttribute("q", q);
        return "pos/customers";
    }

    @GetMapping("/pharmacist/walk-in-customers/new")
    public String newForm(Principal principal, Model model) {
        currentUserService.requirePharmacyUser(principal);
        model.addAttribute("customer", new WalkInCustomer());
        return "pos/customer-form";
    }

    @GetMapping("/pharmacist/walk-in-customers/{id}")
    public String detail(Principal principal, @PathVariable("id") Long id, Model model,
                         RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        try {
            WalkInCustomer c = customerService.get(user.getPharmacy().getId(), id);
            model.addAttribute("customer", c);
            model.addAttribute("sales", saleRepository.findByWalkInCustomerIdOrderByIdDesc(c.getId()));
            return "pos/customer-detail";
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("flashError", e.getMessage());
            return "redirect:/pharmacist/walk-in-customers";
        }
    }

    @GetMapping("/pharmacist/walk-in-customers/{id}/edit")
    public String editForm(Principal principal, @PathVariable("id") Long id, Model model,
                           RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        try {
            model.addAttribute("customer", customerService.get(user.getPharmacy().getId(), id));
            return "pos/customer-form";
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("flashError", e.getMessage());
            return "redirect:/pharmacist/walk-in-customers";
        }
    }

    @PostMapping("/pharmacist/walk-in-customers/save")
    public String save(Principal principal,
                       @RequestParam(name = "id", required = false) Long id,
                       @RequestParam("name") String name,
                       @RequestParam(name = "phone", required = false) String phone,
                       @RequestParam(name = "age", required = false) Integer age,
                       @RequestParam(name = "notes", required = false) String notes,
                       RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        try {
            WalkInCustomer c = customerService.save(user, id, name, phone, age, notes);
            redirectAttributes.addFlashAttribute("flashSuccess", "Customer saved.");
            return "redirect:/pharmacist/walk-in-customers/" + c.getId();
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("flashError", e.getMessage());
            return id == null ? "redirect:/pharmacist/walk-in-customers/new"
                              : "redirect:/pharmacist/walk-in-customers/" + id + "/edit";
        }
    }
}
