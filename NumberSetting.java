package dev.nexus.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.Locale;

public class NumberSetting extends Setting<Double> {
    public final double min;
    public final double max;
    public final double step;

    public NumberSetting(String name, double def, double min, double max, double step) {
        super(name, def);
        this.min = min;
        this.max = max;
        this.step = step;
        this.value = snap(def);
    }

    public double d() {
        return value;
    }

    public int i() {
        return (int) Math.round(value);
    }

    public float f() {
        return value.floatValue();
    }

    private double snap(double v) {
        double c = Math.max(min, Math.min(max, v));
        c = min + Math.round((c - min) / step) * step;
        c = Math.max(min, Math.min(max, c));
        return Math.round(c * 10000.0) / 10000.0;
    }

    @Override
    public void set(Double v) {
        super.set(snap(v));
    }

    public double fraction() {
        return max == min ? 0 : (value - min) / (max - min);
    }

    public void setFraction(double f) {
        double c = Math.max(0.0, Math.min(1.0, f));
        set(min + c * (max - min));
    }

    public void nudge(int dir) {
        set(value + dir * step);
    }

    @Override
    public String display() {
        if (step >= 1.0) return String.valueOf((int) Math.round(value));
        if (step >= 0.1) return String.format(Locale.ROOT, "%.1f", value);
        return String.format(Locale.ROOT, "%.2f", value);
    }

    @Override
    public void click(int button) {
        nudge(button == 1 ? -1 : 1);
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(value);
    }

    @Override
    public void fromJson(JsonElement e) {
        if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
            value = snap(e.getAsDouble());
        }
    }
}
