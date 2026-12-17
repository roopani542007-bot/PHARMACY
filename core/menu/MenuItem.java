package com.pharmacy.core.menu;

/**
 * One sidebar link. If url is null the page is not built yet,
 * so the sidebar shows it greyed out with a "Soon" badge.
 */
public class MenuItem {

    private final String label;
    private final String url;
    private final String icon;

    public MenuItem(String label, String url, String icon) {
        this.label = label;
        this.url = url;
        this.icon = icon;
    }

    public String getLabel() { return label; }
    public String getUrl() { return url; }
    public String getIcon() { return icon; }
}
