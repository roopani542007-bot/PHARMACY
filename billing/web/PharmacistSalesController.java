package com.pharmacy.billing.web;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import com.pharmacy.auth.entity.User;
import com.pharmacy.billing.entity.Sale;
import com.pharmacy.billing.entity.SaleItem;
import com.pharmacy.billing.entity.SaleType;
import com.pharmacy.pos.service.SaleReturnService;
import com.pharmacy.pos.service.WalkInReportService;
import com.pharmacy.billing.repository.SaleItemRepository;
import com.pharmacy.billing.repository.SaleRepository;
import com.pharmacy.core.security.CurrentUserService;

/** "Sales and Billing": the bills of this pharmacy. */
@Controller
public class PharmacistSalesController {

    private final CurrentUserService currentUserService;
    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final SaleReturnService returnService;
    private final WalkInReportService reportService;

    public PharmacistSalesController(CurrentUserService currentUserService,
                                     SaleRepository saleRepository,
                                     SaleItemRepository saleItemRepository,
                                     SaleReturnService returnService,
                                     WalkInReportService reportService) {
        this.currentUserService = currentUserService;
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.returnService = returnService;
        this.reportService = reportService;
    }

    @GetMapping("/pharmacist/sales")
    public String sales(Principal principal,
                        @RequestParam(name = "type", defaultValue = "ALL") String type, Model model) {
        User user = currentUserService.requirePharmacyUser(principal);
        Long pharmacyId = user.getPharmacy().getId();
        SaleType filter = "WALK_IN".equals(type) ? SaleType.WALK_IN : ("ONLINE".equals(type) ? SaleType.ONLINE : null);
        model.addAttribute("sales", filter == null
                ? saleRepository.findByPharmacyIdOrderByIdDesc(pharmacyId)
                : saleRepository.findByPharmacyIdAndSaleTypeOrderByIdDesc(pharmacyId, filter));
        model.addAttribute("type", filter == null ? "ALL" : filter.name());
        model.addAttribute("today", reportService.today(pharmacyId));
        return "pharmacist/sales";
    }

    @GetMapping("/pharmacist/sales/{id}")
    public String sale(Principal principal, @PathVariable("id") Long id, Model model) {
        User user = currentUserService.requirePharmacyUser(principal);
        Sale sale = saleRepository.findByIdAndPharmacyId(id, user.getPharmacy().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Bill not found"));
        model.addAttribute("sale", sale);
        List<SaleItem> lines = saleItemRepository.findBySaleIdOrderByIdAsc(sale.getId());
        model.addAttribute("lines", lines);
        model.addAttribute("canReturn", returnService.canReturn(sale, lines));
        model.addAttribute("returnItems", returnService.returnItemsOf(sale.getId()));
        model.addAttribute("returnsList", returnService.returnsOf(sale.getId()));
        model.addAttribute("showReturnLink", true);
        model.addAttribute("backUrl", "/pharmacist/sales");
        return "billing/bill";
    }
}
