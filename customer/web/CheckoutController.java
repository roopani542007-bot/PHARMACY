package com.pharmacy.customer.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.cart.dto.CartView;
import com.pharmacy.cart.service.CartService;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.customer.service.CustomerProfileService;
import com.pharmacy.order.entity.CustomerOrder;
import com.pharmacy.order.service.OrderService;

/** Checkout: delivery address, prescription (if needed), Cash on Delivery, place order. */
@Controller
public class CheckoutController {

    private final CurrentUserService currentUserService;
    private final CartService cartService;
    private final OrderService orderService;
    private final CustomerProfileService profileService;

    public CheckoutController(CurrentUserService currentUserService,
                              CartService cartService,
                              OrderService orderService,
                              CustomerProfileService profileService) {
        this.currentUserService = currentUserService;
        this.cartService = cartService;
        this.orderService = orderService;
        this.profileService = profileService;
    }

    @GetMapping("/customer/checkout")
    public String checkout(Principal principal, Model model) {
        User user = currentUserService.getUser(principal);
        CartView cart = cartService.view(user);
        if (cart.isEmpty()) {
            return "redirect:/customer/cart";
        }
        model.addAttribute("cart", cart);
        model.addAttribute("profile", profileService.load(user));
        model.addAttribute("hasAddress", profileService.hasAddress(user.getId()));
        model.addAttribute("prescriptions",
                cart.isNeedsPrescription()
                        ? orderService.usablePrescriptions(user.getId(), cart.getPharmacy().getId())
                        : java.util.List.of());
        return "customer/checkout";
    }

    @PostMapping("/customer/checkout")
    public String place(Principal principal,
                        @RequestParam(name = "prescriptionId", required = false) Long prescriptionId,
                        RedirectAttributes redirectAttributes) {
        User user = currentUserService.getUser(principal);
        try {
            CustomerOrder order = orderService.placeOrder(user, prescriptionId);
            redirectAttributes.addFlashAttribute("flashSuccess",
                    "Order " + order.getOrderNumber() + " was placed successfully.");
            return "redirect:/customer/orders/" + order.getId();
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("flashError", e.getMessage());
            return "redirect:/customer/checkout";
        }
    }
}
