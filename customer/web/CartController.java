package com.pharmacy.customer.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.cart.service.CartService;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.core.security.CurrentUserService;

/** Shopping Cart page. */
@Controller
public class CartController {

    private final CurrentUserService currentUserService;
    private final CartService cartService;

    public CartController(CurrentUserService currentUserService, CartService cartService) {
        this.currentUserService = currentUserService;
        this.cartService = cartService;
    }

    @GetMapping("/customer/cart")
    public String cart(Principal principal, Model model) {
        User user = currentUserService.getUser(principal);
        model.addAttribute("cart", cartService.view(user));
        return "customer/cart";
    }

    @PostMapping("/customer/cart/add")
    public String add(Principal principal,
                      @RequestParam("pharmacyId") Long pharmacyId,
                      @RequestParam("medicineId") Long medicineId,
                      @RequestParam(name = "quantity", defaultValue = "1") int quantity,
                      RedirectAttributes redirectAttributes) {
        User user = currentUserService.getUser(principal);
        try {
            cartService.addItem(user, pharmacyId, medicineId, quantity);
            redirectAttributes.addFlashAttribute("flashSuccess", "Added to your cart.");
            return "redirect:/customer/cart";
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("flashError", e.getMessage());
            return "redirect:/customer/pharmacies/" + pharmacyId + "/medicines/" + medicineId;
        }
    }

    @PostMapping("/customer/cart/items/{id}/update")
    public String update(Principal principal,
                         @PathVariable("id") Long itemId,
                         @RequestParam("quantity") int quantity,
                         RedirectAttributes redirectAttributes) {
        User user = currentUserService.getUser(principal);
        try {
            cartService.updateQuantity(user, itemId, quantity);
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/customer/cart";
    }

    @PostMapping("/customer/cart/items/{id}/remove")
    public String remove(Principal principal, @PathVariable("id") Long itemId) {
        cartService.removeItem(currentUserService.getUser(principal), itemId);
        return "redirect:/customer/cart";
    }

    @PostMapping("/customer/cart/clear")
    public String clear(Principal principal) {
        cartService.clear(currentUserService.getUser(principal));
        return "redirect:/customer/cart";
    }
}
