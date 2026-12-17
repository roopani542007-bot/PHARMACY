package com.pharmacy.cart.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.pharmacy.auth.entity.User;
import com.pharmacy.cart.dto.CartLine;
import com.pharmacy.cart.dto.CartView;
import com.pharmacy.cart.entity.Cart;
import com.pharmacy.cart.entity.CartItem;
import com.pharmacy.cart.repository.CartItemRepository;
import com.pharmacy.cart.repository.CartRepository;
import com.pharmacy.catalogue.dto.StockInfo;
import com.pharmacy.catalogue.service.CatalogueService;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.medicine.entity.Medicine;
import com.pharmacy.pharmacy.repository.PharmacyRepository;

/** Shopping cart rules: one pharmacy per cart, never more than the available stock. */
@Service
public class CartService {

    private static final int MAX_PER_LINE = 100;

    private final CartRepository cartRepository;
    private final CartItemRepository itemRepository;
    private final CatalogueService catalogueService;
    private final PharmacyRepository pharmacyRepository;

    public CartService(CartRepository cartRepository,
                       CartItemRepository itemRepository,
                       CatalogueService catalogueService,
                       PharmacyRepository pharmacyRepository) {
        this.cartRepository = cartRepository;
        this.itemRepository = itemRepository;
        this.catalogueService = catalogueService;
        this.pharmacyRepository = pharmacyRepository;
    }

    @Transactional
    public void addItem(User customer, Long pharmacyId, Long medicineId, int quantity) {
        if (quantity < 1 || quantity > MAX_PER_LINE) {
            throw new BusinessException("Quantity must be between 1 and " + MAX_PER_LINE + ".");
        }
        Medicine medicine = catalogueService.getActiveMedicine(pharmacyId, medicineId);
        StockInfo stock = catalogueService.stockInfo(pharmacyId, medicineId);
        if (!stock.isAvailable()) {
            throw new BusinessException(medicine.getDisplayName() + " is currently out of stock.");
        }

        Cart cart = getOrCreate(customer);
        long existingCount = itemRepository.countByCartId(cart.getId());
        if (cart.getPharmacy() != null && existingCount > 0 && !cart.getPharmacy().getId().equals(pharmacyId)) {
            throw new BusinessException("Your cart already has medicines from " + cart.getPharmacy().getName()
                    + ". Please place that order or clear your cart before shopping at another pharmacy.");
        }
        if (existingCount == 0) {
            cart.setPharmacy(pharmacyRepository.getReferenceById(pharmacyId));
            cartRepository.save(cart);
        }

        CartItem item = itemRepository.findByCartIdAndMedicineId(cart.getId(), medicineId).orElseGet(() -> {
            CartItem i = new CartItem();
            i.setCart(cart);
            i.setMedicine(medicine);
            i.setQuantity(0);
            return i;
        });
        long newQuantity = (long) item.getQuantity() + quantity;
        if (newQuantity > stock.getUnits()) {
            throw new BusinessException("Only " + stock.getUnits() + " units of " + medicine.getDisplayName()
                    + " are available (you already have " + item.getQuantity() + " in your cart).");
        }
        item.setQuantity((int) newQuantity);
        itemRepository.save(item);
    }

    @Transactional
    public void updateQuantity(User customer, Long itemId, int quantity) {
        CartItem item = ownedItem(customer, itemId);
        if (quantity < 1 || quantity > MAX_PER_LINE) {
            throw new BusinessException("Quantity must be between 1 and " + MAX_PER_LINE + ".");
        }
        StockInfo stock = catalogueService.stockInfo(item.getCart().getPharmacy().getId(), item.getMedicine().getId());
        if (quantity > stock.getUnits()) {
            throw new BusinessException("Only " + stock.getUnits() + " units of "
                    + item.getMedicine().getDisplayName() + " are available.");
        }
        item.setQuantity(quantity);
        itemRepository.save(item);
    }

    @Transactional
    public void removeItem(User customer, Long itemId) {
        CartItem item = ownedItem(customer, itemId);
        Cart cart = item.getCart();
        itemRepository.delete(item);
        if (itemRepository.countByCartId(cart.getId()) == 0) {
            cart.setPharmacy(null);
            cartRepository.save(cart);
        }
    }

    @Transactional
    public void clear(User customer) {
        cartRepository.findByCustomerId(customer.getId()).ifPresent(cart -> {
            itemRepository.deleteByCartId(cart.getId());
            cart.setPharmacy(null);
            cartRepository.save(cart);
        });
    }

    @Transactional(readOnly = true)
    public CartView view(User customer) {
        Cart cart = cartRepository.findByCustomerId(customer.getId()).orElse(null);
        if (cart == null || cart.getPharmacy() == null) {
            return new CartView(null, new ArrayList<>(), BigDecimal.ZERO, false, false);
        }
        Long pharmacyId = cart.getPharmacy().getId();
        List<CartLine> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        boolean problems = false;
        boolean needsRx = false;

        for (CartItem item : itemRepository.findByCartIdOrderByIdAsc(cart.getId())) {
            Medicine medicine = item.getMedicine();
            StockInfo stock = catalogueService.stockInfo(pharmacyId, medicine.getId());
            String problem = null;
            BigDecimal lineTotal = null;
            if (!medicine.isActive()) {
                problem = "No longer sold";
            } else if (!stock.isAvailable()) {
                problem = "Out of stock";
            } else if (item.getQuantity() > stock.getUnits()) {
                problem = "Only " + stock.getUnits() + " available";
            }
            if (stock.getUnitPrice() != null) {
                lineTotal = stock.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
                if (problem == null) {
                    total = total.add(lineTotal);
                }
            }
            if (problem != null) {
                problems = true;
            }
            if (medicine.isRequiresPrescription()) {
                needsRx = true;
            }
            lines.add(new CartLine(item.getId(), medicine, item.getQuantity(), stock.getUnitPrice(),
                    lineTotal, stock.getUnits(), problem));
        }
        return new CartView(cart.getPharmacy(), lines, total, problems, needsRx);
    }

    // ------------------------------------------------------------------

    private Cart getOrCreate(User customer) {
        return cartRepository.findByCustomerId(customer.getId()).orElseGet(() -> {
            Cart c = new Cart();
            c.setCustomer(customer);
            return cartRepository.save(c);
        });
    }

    /** Makes sure the cart line belongs to THIS customer. */
    private CartItem ownedItem(User customer, Long itemId) {
        CartItem item = itemRepository.findById(itemId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found"));
        if (!item.getCart().getCustomer().getId().equals(customer.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return item;
    }
}
