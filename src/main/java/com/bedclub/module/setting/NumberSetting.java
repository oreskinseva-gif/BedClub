package com.bedclub.module.setting;

import java.util.Locale;

public class NumberSetting extends Setting {
    private final double min;
    private final double max;
    private final double step;
    private final String suffix;
    private final int decimals;
    private double value;

    public NumberSetting(String name, double defaultValue, double min, double max, double step) {
        this(name, defaultValue, min, max, step, "", 0);
    }

    public NumberSetting(String name, double defaultValue, double min, double max, double step,
                         String suffix, int decimals) {
        super(name);
        this.min = min;
        this.max = max;
        this.step = step;
        this.suffix = suffix == null ? "" : suffix;
        this.decimals = Math.max(0, decimals);
        setRaw(defaultValue);
    }

    private double normalize(double newValue) {
        double clamped = Math.max(min, Math.min(max, newValue));
        if (step > 0.0D) {
            double steps = Math.round((clamped - min) / step);
            clamped = min + steps * step;
            clamped = Math.max(min, Math.min(max, clamped));
        }
        return clamped;
    }

    private void setRaw(double newValue) {
        this.value = normalize(newValue);
    }

    public double getValue() {
        return value;
    }

    public int getIntValue() {
        return (int) Math.round(value);
    }

    public double getMin() {
        return min;
    }

    public double getMax() {
        return max;
    }

    public double getStep() {
        return step;
    }

    public void setValue(double newValue) {
        double normalized = normalize(newValue);
        if (Math.abs(normalized - value) > 0.0000001D) {
            value = normalized;
            changed();
        }
    }

    @Override
    public String displayValue() {
        if (decimals <= 0) {
            return Math.round(value) + suffix;
        }
        return String.format(Locale.ROOT, "%." + decimals + "f", value) + suffix;
    }

    @Override
    public void next() {
        setValue(value + step);
    }

    @Override
    public void previous() {
        setValue(value - step);
    }
}
