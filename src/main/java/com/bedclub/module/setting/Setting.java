package com.bedclub.module.setting;

import com.bedclub.util.ConfigManager;

/**
 * Base class for a module setting shown in the ClickGUI.
 * Left click = next(), right click = previous().
 */
public abstract class Setting {
    private final String name;

    protected Setting(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    /** Called after any value change to schedule a config autosave. */
    protected void changed() {
        ConfigManager.smartSave();
    }

    /** Text shown on the right side of the setting row. */
    public abstract String displayValue();

    /** Left click: increase / enable / next mode. */
    public abstract void next();

    /** Right click: decrease / disable / previous mode. */
    public abstract void previous();
}
