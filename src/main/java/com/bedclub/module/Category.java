package com.bedclub.module;

/**
 * Module categories shown in the BedClub ClickGUI sidebar.
 */
public enum Category {
    COMBAT("Combat"),
    RENDER("Render");

    private final String displayName;

    Category(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
