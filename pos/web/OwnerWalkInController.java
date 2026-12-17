package com.pharmacy.pos.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.pharmacy.auth.entity.User;
import com.pharmacy.billing.entity.SaleType;
import com.pharmacy.billing.repository.SaleRepository;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.pos.service.WalkInReportService;

/** Owner view of the counter sales. Owner only (/owner/** in SecurityConfig). */
@Controller
public class OwnerWalkInController {

    private final CurrentUserService currentUserService;
    private final WalkInReportService reportService;
    private final SaleRepository saleRepository;

    public OwnerWalkInController(CurrentUserService currentUserService, WalkInReportService reportService,
                                 SaleRepository saleRepository) {
        this.currentUserService = currentUserService;
        this.reportService = reportService;
        this.saleRepository = saleRepository;
    }

    @GetMapping("/owner/walk-in-sales")
    public String page(Principal principal, @RequestParam(name = "days", defaultValue = "30") int days, Model model) {
        User owner = currentUserService.requirePharmacyUser(principal);
        int d = (days == 7 || days == 30 || days == 90 || days == 365) ? days : 30;
        Long pharmacyId = owner.getPharmacy().getId();
        model.addAttribute("days", d);
        model.addAttribute("today", reportService.today(pharmacyId));
        model.addAttribute("report", reportService.lastDays(pharmacyId, d));
        model.addAttribute("recent", saleRepository.findByPharmacyIdAndSaleTypeOrderByIdDesc(pharmacyId, SaleType.WALK_IN)
                .stream().limit(15).toList());
        return "pos/owner-walk-in";
    }
}
