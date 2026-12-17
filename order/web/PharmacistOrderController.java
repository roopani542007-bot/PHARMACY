package com.pharmacy.order.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.billing.entity.Sale;
import com.pharmacy.billing.repository.SaleRepository;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.delivery.service.DeliveryPartnerService;
import com.pharmacy.delivery.service.DeliveryService;
import com.pharmacy.order.entity.CustomerOrder;
import com.pharmacy.order.entity.OrderStatus;
import com.pharmacy.order.service.OrderFulfillmentService;
import com.pharmacy.order.service.OrderService;

/** "Customer Orders": the pharmacist processes orders, from confirmation to assigning delivery. */
@Controller
public class PharmacistOrderController {

    private final CurrentUserService currentUserService;
    private final OrderService orderService;
    private final OrderFulfillmentService fulfillmentService;
    private final SaleRepository saleRepository;
    private final DeliveryService deliveryService;
    private final DeliveryPartnerService partnerService;

    public PharmacistOrderController(CurrentUserService currentUserService,
                                     OrderService orderService,
                                     OrderFulfillmentService fulfillmentService,
                                     SaleRepository saleRepository,
                                     DeliveryService deliveryService,
                                     DeliveryPartnerService partnerService) {
        this.currentUserService = currentUserService;
        this.orderService = orderService;
        this.fulfillmentService = fulfillmentService;
        this.saleRepository = saleRepository;
        this.deliveryService = deliveryService;
        this.partnerService = partnerService;
    }

    @GetMapping("/pharmacist/orders")
    public String list(Principal principal,
                       @RequestParam(name = "status", defaultValue = "ALL") String status,
                       Model model) {
        User user = currentUserService.requirePharmacyUser(principal);
        OrderStatus filter = null;
        if (!"ALL".equals(status)) {
            try {
                filter = OrderStatus.valueOf(status);
            } catch (IllegalArgumentException e) {
                status = "ALL";
            }
        }
        model.addAttribute("orders", orderService.ordersOfPharmacy(user.getPharmacy().getId(), filter));
        model.addAttribute("statuses", OrderStatus.values());
        model.addAttribute("status", status);
        return "pharmacist/orders";
    }

    @GetMapping("/pharmacist/orders/{id}")
    public String detail(Principal principal, @PathVariable("id") Long id, Model model) {
        User user = currentUserService.requirePharmacyUser(principal);
        CustomerOrder order = orderService.getForPharmacy(user.getPharmacy().getId(), id);
        model.addAttribute("order", order);
        model.addAttribute("items", orderService.items(order.getId()));
        model.addAttribute("history", orderService.history(order.getId()));
        model.addAttribute("payment", orderService.payment(order.getId()));
        model.addAttribute("sale", saleRepository.findByOrderId(order.getId()).orElse(null));
        model.addAttribute("delivery", deliveryService.latestForOrder(order.getId()).orElse(null));
        model.addAttribute("partners", partnerService.availablePartners());
        return "pharmacist/order-detail";
    }

    @PostMapping("/pharmacist/orders/{id}/confirm")
    public String confirm(Principal principal, @PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        try {
            Sale sale = fulfillmentService.confirm(user, id);
            redirectAttributes.addFlashAttribute("flashSuccess",
                    "Order confirmed. Bill " + sale.getBillNumber() + " was created and the stock was updated.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/pharmacist/orders/" + id;
    }

    @PostMapping("/pharmacist/orders/{id}/pack")
    public String pack(Principal principal, @PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        try {
            fulfillmentService.markPacked(user, id);
            redirectAttributes.addFlashAttribute("flashSuccess", "The order is marked as packed.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/pharmacist/orders/" + id;
    }

    @PostMapping("/pharmacist/orders/{id}/reject")
    public String reject(Principal principal,
                         @PathVariable("id") Long id,
                         @RequestParam("reason") String reason,
                         RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        try {
            fulfillmentService.reject(user, id, reason);
            redirectAttributes.addFlashAttribute("flashSuccess", "The order was rejected and the customer was told.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/pharmacist/orders/" + id;
    }

    /** Stage 6: give a packed order to a delivery partner. */
    @PostMapping("/pharmacist/orders/{id}/assign")
    public String assign(Principal principal,
                         @PathVariable("id") Long id,
                         @RequestParam(name = "partnerId", required = false) Long partnerId,
                         RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        try {
            deliveryService.assign(user, id, partnerId);
            redirectAttributes.addFlashAttribute("flashSuccess", "The order was assigned to the delivery partner.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/pharmacist/orders/" + id;
    }
}
