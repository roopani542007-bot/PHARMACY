package com.pharmacy.reconciliation.dto;

import java.math.BigDecimal;
import java.util.List;

import com.pharmacy.reconciliation.entity.StockCount;
import com.pharmacy.reconciliation.entity.StockCountItem;
import com.pharmacy.reconciliation.entity.StockDiscrepancy;

/** The reconciliation report of one stock count (Feature 17). */
public class CountReport {

    private final StockCount count;
    private final List<StockCountItem> items;
    private final List<StockDiscrepancy> discrepancies;
    private final int matchedRows;
    private final long shortageUnits;
    private final long surplusUnits;
    private final BigDecimal valueImpact;

    public CountReport(StockCount count, List<StockCountItem> items, List<StockDiscrepancy> discrepancies,
                       int matchedRows, long shortageUnits, long surplusUnits, BigDecimal valueImpact) {
        this.count = count;
        this.items = items;
        this.discrepancies = discrepancies;
        this.matchedRows = matchedRows;
        this.shortageUnits = shortageUnits;
        this.surplusUnits = surplusUnits;
        this.valueImpact = valueImpact;
    }

    public StockCount getCount() { return count; }
    public List<StockCountItem> getItems() { return items; }
    public List<StockDiscrepancy> getDiscrepancies() { return discrepancies; }
    public int getMatchedRows() { return matchedRows; }
    public long getShortageUnits() { return shortageUnits; }
    public long getSurplusUnits() { return surplusUnits; }
    public BigDecimal getValueImpact() { return valueImpact; }
    public int getTotalRows() { return items.size(); }
}
