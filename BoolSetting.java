package dev.nexus.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public class BoolSetting extends Setting<Boolean> {
    public BoolSetting(String name, boolean def) {
        super(name, def);
    }

    public boolean on() {
        return value;
    }

    @Override
    public String display() {
        return value ? "ON" : "OFF";
    }

    @Override
    public void click(int button) {
        set(!value);
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(value);
    }

    @Override
    public void fromJson(JsonElement e) {
        if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean()) {
            value = e.getAsBoolean();
        }
    }
}
