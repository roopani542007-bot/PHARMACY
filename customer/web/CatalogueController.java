package com.pharmacy.customer.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import com.pharmacy.catalogue.dto.StockInfo;
import com.pharmacy.catalogue.service.CatalogueService;
import com.pharmacy.medicine.entity.Medicine;

/** Customer pages: choose a pharmacy, browse and search its catalogue, medicine details. */
@Controller
public class CatalogueController {

    private final CatalogueService catalogueService;

    public CatalogueController(CatalogueService catalogueService) {
        this.catalogueService = catalogueService;
    }

    @GetMapping("/customer/pharmacies")
    public String pharmacies(@RequestParam(name = "q", required = false) String q, Model model) {
        model.addAttribute("pharmacies", catalogueService.searchPharmacies(q));
        model.addAttribute("q", q == null ? "" : q);
        return "customer/pharmacies";
    }

    @GetMapping("/customer/pharmacies/{pid}/catalogue")
    public String catalogue(@PathVariable("pid") Long pharmacyId,
                            @RequestParam(name = "q", required = false) String q,
                            @RequestParam(name = "categoryId", required = false) Long categoryId,
                            Model model) {
        model.addAttribute("pharmacy", catalogueService.getPharmacy(pharmacyId));
        model.addAttribute("items", catalogueService.catalogue(pharmacyId, q, categoryId));
        model.addAttribute("categories", catalogueService.categories());
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("categoryId", categoryId);
        return "customer/catalogue";
    }

    @GetMapping("/customer/pharmacies/{pid}/medicines/{mid}")
    public String medicine(@PathVariable("pid") Long pharmacyId,
                           @PathVariable("mid") Long medicineId,
                           Model model) {
        Medicine medicine = catalogueService.getActiveMedicine(pharmacyId, medicineId);
        StockInfo stock = catalogueService.stockInfo(pharmacyId, medicineId);
        model.addAttribute("pharmacy", catalogueService.getPharmacy(pharmacyId));
        model.addAttribute("medicine", medicine);
        model.addAttribute("stock", stock);
        model.addAttribute("batches", catalogueService.customerBatches(pharmacyId, medicineId));
        model.addAttribute("maxQuantity", Math.min(stock.getUnits(), 100));
        return "customer/medicine";
    }
}
