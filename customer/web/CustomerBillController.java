package com.pharmacy.customer.web;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import com.pharmacy.auth.entity.User;
import com.pharmacy.billing.entity.Sale;
import com.pharmacy.billing.repository.SaleItemRepository;
import com.pharmacy.billing.repository.SaleRepository;
import com.pharmacy.core.security.CurrentUserService;

/** Digital Bills of the customer. */
@Controller
public class CustomerBillController {

    private final CurrentUserService currentUserService;
    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;

    public CustomerBillController(CurrentUserService currentUserService,
                                  SaleRepository saleRepository,
                                  SaleItemRepository saleItemRepository) {
        this.currentUserService = currentUserService;
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
    }

    @GetMapping("/customer/bills")
    public String bills(Principal principal, Model model) {
        User user = currentUserService.getUser(principal);
        model.addAttribute("sales", saleRepository.findByCustomerIdOrderByIdDesc(user.getId()));
        return "customer/bills";
    }

    @GetMapping("/customer/bills/{id}")
    public String bill(Principal principal, @PathVariable("id") Long id, Model model) {
        User user = currentUserService.getUser(principal);
        Sale sale = saleRepository.findByIdAndCustomerId(id, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Bill not found"));
        model.addAttribute("sale", sale);
        model.addAttribute("lines", saleItemRepository.findBySaleIdOrderByIdAsc(sale.getId()));
        model.addAttribute("backUrl", "/customer/bills");
        return "billing/bill";
    }
}
