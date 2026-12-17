package com.pharmacy.core.web;

import java.security.Principal;
import java.util.List;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.core.menu.MenuItem;
import com.pharmacy.core.menu.MenuService;
import com.pharmacy.pharmacy.entity.PharmacyType;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Runs before every page in our application and adds a "layout" object to the
 * page, so every dashboard gets the correct sidebar and header automatically.
 */
@ControllerAdvice(basePackages = "com.pharmacy")
public class LayoutModelAdvice {

    private final UserRepository userRepository;
    private final MenuService menuService;

    public LayoutModelAdvice(UserRepository userRepository, MenuService menuService) {
        this.userRepository = userRepository;
        this.menuService = menuService;
    }

    @ModelAttribute
    public void addLayoutData(Principal principal, HttpServletRequest request, Model model) {
        if (principal == null) {
            return; // not logged in (login and register pages)
        }
        userRepository.findByEmail(principal.getName()).ifPresent(user -> {
            String role = user.getRole().getName();
            PharmacyType type = (user.getPharmacy() != null) ? user.getPharmacy().getPharmacyType() : null;
            String modeLabel = (type != null) ? type.getLabel() : null;
            List<MenuItem> menu = menuService.menuFor(role, type);
            String uri = request.getRequestURI();

            model.addAttribute("layout", new LayoutData(
                    user,
                    user.getPharmacy(),
                    menu,
                    menuService.portalTitle(role),
                    menuService.portalClass(role),
                    uri,
                    findActiveUrl(menu, uri),
                    modeLabel));
        });
    }

    /** Picks the menu link with the longest URL that is the page's URL or its parent. */
    private String findActiveUrl(List<MenuItem> menu, String uri) {
        String best = null;
        for (MenuItem item : menu) {
            String url = item.getUrl();
            if (url != null && (uri.equals(url) || uri.startsWith(url + "/"))) {
                if (best == null || url.length() > best.length()) {
                    best = url;
                }
            }
        }
        return best;
    }
}
