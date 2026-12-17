package com.pharmacy.core.web;

import java.util.List;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.menu.MenuItem;
import com.pharmacy.pharmacy.entity.Pharmacy;

/** Everything the common page layout needs: user, pharmacy, sidebar items, colours. */
public class LayoutData {

    private final User user;
    private final Pharmacy pharmacy;
    private final List<MenuItem> menu;
    private final String portalTitle;
    private final String portalClass;
    private final String currentUri;
    private final String activeUrl;
    private final String modeLabel;

    public LayoutData(User user, Pharmacy pharmacy, List<MenuItem> menu,
                      String portalTitle, String portalClass,
                      String currentUri, String activeUrl, String modeLabel) {
        this.user = user;
        this.pharmacy = pharmacy;
        this.menu = menu;
        this.portalTitle = portalTitle;
        this.portalClass = portalClass;
        this.currentUri = currentUri;
        this.activeUrl = activeUrl;
        this.modeLabel = modeLabel;
    }

    public User getUser() { return user; }
    public Pharmacy getPharmacy() { return pharmacy; }
    public List<MenuItem> getMenu() { return menu; }
    public String getPortalTitle() { return portalTitle; }
    public String getPortalClass() { return portalClass; }
    public String getCurrentUri() { return currentUri; }
    /** The sidebar link that should be highlighted (the longest link that matches the page). */
    public String getActiveUrl() { return activeUrl; }
    public String getModeLabel() { return modeLabel; }
}
