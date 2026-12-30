package com.bedclub.module.setting;

public class ModeSetting extends Setting {
    private final String[] modes;
    private int index;

    public ModeSetting(String name, String defaultValue, String... modes) {
        super(name);
        if (modes == null || modes.length == 0) {
            this.modes = new String[]{"Default"};
        } else {
            this.modes = modes.clone();
        }
        this.index = 0;
        for (int i = 0; i < this.modes.length; i++) {
            if (this.modes[i].equalsIgnoreCase(defaultValue)) {
                this.index = i;
                break;
            }
        }
    }

    public String getValue() {
        return modes[index];
    }

    public String[] getModes() {
        return modes.clone();
    }

    public boolean is(String mode) {
        return modes[index].equalsIgnoreCase(mode);
    }

    public void setValue(String value) {
        if (value == null) {
            return;
        }
        for (int i = 0; i < modes.length; i++) {
            if (modes[i].equalsIgnoreCase(value)) {
                if (index != i) {
                    index = i;
                    changed();
                }
                return;
            }
        }
    }

    @Override
    public String displayValue() {
        return modes[index];
    }

    @Override
    public void next() {
        if (modes.length > 1) {
            index = (index + 1) % modes.length;
            changed();
        }
    }

    @Override
    public void previous() {
        if (modes.length > 1) {
            index = (index - 1 + modes.length) % modes.length;
            changed();
        }
    }
}
