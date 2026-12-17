package com.pharmacy.cart.dto;

import java.math.BigDecimal;
import java.util.List;

import com.pharmacy.pharmacy.entity.Pharmacy;

/** Everything the cart and checkout pages need. */
public class CartView {

    private final Pharmacy pharmacy;
    private final List<CartLine> lines;
    private final BigDecimal total;
    private final boolean hasProblems;
    private final boolean needsPrescription;

    public CartView(Pharmacy pharmacy, List<CartLine> lines, BigDecimal total,
                    boolean hasProblems, boolean needsPrescription) {
        this.pharmacy = pharmacy;
        this.lines = lines;
        this.total = total;
        this.hasProblems = hasProblems;
        this.needsPrescription = needsPrescription;
    }

    public Pharmacy getPharmacy() { return pharmacy; }
    public List<CartLine> getLines() { return lines; }
    public BigDecimal getTotal() { return total; }
    public boolean isHasProblems() { return hasProblems; }
    public boolean isNeedsPrescription() { return needsPrescription; }
    public boolean isEmpty() { return lines.isEmpty(); }
}
