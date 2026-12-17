package com.pharmacy.inventory.dto;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Result of the Feature 14 checks on a stock entry.
 * Errors BLOCK saving. Warnings need the user to confirm.
 */
public class StockEntryCheck {

    private final Map<String, String> errors = new LinkedHashMap<>();
    private final List<String> warnings = new ArrayList<>();

    public void addError(String field, String message) {
        errors.putIfAbsent(field, message);
    }

    public void addWarning(String message) {
        warnings.add(message);
    }

    public Map<String, String> getErrors() { return errors; }
    public List<String> getWarnings() { return warnings; }
    public boolean hasErrors() { return !errors.isEmpty(); }
    public boolean hasWarnings() { return !warnings.isEmpty(); }

    /** A short code that changes whenever the list of warnings changes. */
    public String getWarningKey() {
        return String.valueOf(String.join("|", warnings).hashCode());
    }
}
