package dev.nexus.setting;

import com.google.gson.JsonElement;
import dev.nexus.Config;

import java.util.function.BooleanSupplier;

public abstract class Setting<T> {
    public final String name;
    protected T value;
    protected final T defaultValue;
    private BooleanSupplier visible = () -> true;

    protected Setting(String name, T def) {
        this.name = name;
        this.value = def;
        this.defaultValue = def;
    }

    public T get() {
        return value;
    }

    public void set(T v) {
        this.value = v;
        Config.markDirty();
    }

    public void showIf(BooleanSupplier supplier) {
        this.visible = supplier;
    }

    public boolean isVisible() {
        return visible.getAsBoolean();
    }

    /** Text shown as the value of this setting in the GUI. */
    public abstract String display();

    /** Generic click action (button 0 = left/next, 1 = right/previous). */
    public abstract void click(int button);

    public abstract JsonElement toJson();

    public abstract void fromJson(JsonElement e);
}
