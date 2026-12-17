package com.pharmacy.owner.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;

/** Owner dashboard. If the owner has no pharmacy yet, go to the setup page first. */
@Controller
public class OwnerDashboardController {

    private final UserRepository userRepository;
    private final com.pharmacy.insight.service.BusinessReportService reportService;
    private final com.pharmacy.pos.service.WalkInReportService walkInReportService;

    public OwnerDashboardController(UserRepository userRepository,
                                    com.pharmacy.insight.service.BusinessReportService reportService,
                                    com.pharmacy.pos.service.WalkInReportService walkInReportService) {
        this.userRepository = userRepository;
        this.reportService = reportService;
        this.walkInReportService = walkInReportService;
    }

    @GetMapping("/owner/dashboard")
    public String dashboard(Principal principal, org.springframework.ui.Model model) {
        User owner = userRepository.findByEmail(principal.getName()).orElseThrow();
        if (owner.getPharmacy() == null) {
            return "redirect:/owner/setup";
        }
        model.addAttribute("summary", reportService.summary(owner.getPharmacy().getId()));
        model.addAttribute("posToday", walkInReportService.today(owner.getPharmacy().getId()));
        return "owner/dashboard";
    }
}
