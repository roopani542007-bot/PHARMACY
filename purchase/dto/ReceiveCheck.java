package com.pharmacy.purchase.dto;

import java.util.ArrayList;
import java.util.List;

/** Result of checking a delivery before saving: errors block, warnings need confirmation. */
public class ReceiveCheck {

    private final List<String> errors = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();

    public void error(String message) { errors.add(message); }
    public void warning(String message) { warnings.add(message); }

    public List<String> getErrors() { return errors; }
    public List<String> getWarnings() { return warnings; }
    public boolean hasErrors() { return !errors.isEmpty(); }
    public boolean hasWarnings() { return !warnings.isEmpty(); }

    public String getWarningKey() {
        return String.valueOf(String.join("|", warnings).hashCode());
    }
}
