package com.pharmacy.insight.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.insight.service.BusinessReportService;
import com.pharmacy.insight.service.StockReportService;
import com.pharmacy.pharmacy.entity.PharmacyType;

/** Owner reports. /owner/** is already restricted to the OWNER role in SecurityConfig. */
@Controller
public class OwnerInsightController {

    private static final String SETUP = "redirect:/owner/setup";
    private static final String DASHBOARD = "redirect:/owner/dashboard";

    private final UserRepository userRepository;
    private final BusinessReportService reportService;
    private final StockReportService stockReportService;

    public OwnerInsightController(UserRepository userRepository,
                                  BusinessReportService reportService,
                                  StockReportService stockReportService) {
        this.userRepository = userRepository;
        this.reportService = reportService;
        this.stockReportService = stockReportService;
    }

    @GetMapping("/owner/sales-analytics")
    public String sales(Principal principal, @RequestParam(name = "days", required = false) Integer days, Model model) {
        User owner = owner(principal);
        if (owner.getPharmacy() == null) {
            return SETUP;
        }
        int period = BusinessReportService.safeDays(days);
        model.addAttribute("report", reportService.sales(owner.getPharmacy().getId(), period));
        model.addAttribute("days", period);
        return "insight/owner-sales";
    }

    @GetMapping("/owner/purchase-reports")
    public String purchases(Principal principal, @RequestParam(name = "days", required = false) Integer days, Model model) {
        User owner = owner(principal);
        if (owner.getPharmacy() == null) {
            return SETUP;
        }
        int period = BusinessReportService.safeDays(days);
        model.addAttribute("report", reportService.purchases(owner.getPharmacy().getId(), period));
        model.addAttribute("days", period);
        return "insight/owner-purchases";
    }

    @GetMapping("/owner/inventory-reports")
    public String inventory(Principal principal, Model model) {
        User owner = owner(principal);
        if (owner.getPharmacy() == null) {
            return SETUP;
        }
        model.addAttribute("report", reportService.inventory(owner.getPharmacy().getId()));
        return "insight/owner-inventory";
    }

    @GetMapping("/owner/customers")
    public String customers(Principal principal, @RequestParam(name = "q", required = false) String q, Model model) {
        User owner = owner(principal);
        if (owner.getPharmacy() == null) {
            return SETUP;
        }
        model.addAttribute("report", reportService.customers(owner.getPharmacy().getId(), q));
        model.addAttribute("q", q);
        return "insight/owner-customers";
    }

    @GetMapping("/owner/stock-monitoring")
    public String monitoring(Principal principal, Model model) {
        User owner = owner(principal);
        if (owner.getPharmacy() == null) {
            return SETUP;
        }
        if (owner.getPharmacy().getPharmacyType() != PharmacyType.LARGE) {
            return DASHBOARD;
        }
        model.addAttribute("monitor", stockReportService.monitoring(owner.getPharmacy().getId()));
        return "insight/owner-monitoring";
    }

    @GetMapping("/owner/financial-summary")
    public String finance(Principal principal, @RequestParam(name = "days", required = false) Integer days, Model model) {
        User owner = owner(principal);
        if (owner.getPharmacy() == null) {
            return SETUP;
        }
        if (owner.getPharmacy().getPharmacyType() != PharmacyType.LARGE) {
            return DASHBOARD;
        }
        int period = BusinessReportService.safeDays(days);
        model.addAttribute("report", reportService.finance(owner.getPharmacy().getId(), period));
        model.addAttribute("days", period);
        return "insight/owner-finance";
    }

    private User owner(Principal principal) {
        return userRepository.findByEmail(principal.getName()).orElseThrow();
    }
}
