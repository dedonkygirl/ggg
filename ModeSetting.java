package dev.nexus.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.List;

public class ModeSetting extends Setting<String> {
    public final List<String> modes;

    public ModeSetting(String name, String def, String... modes) {
        super(name, def);
        this.modes = List.of(modes);
    }

    public boolean is(String mode) {
        return value.equals(mode);
    }

    public int index() {
        int i = modes.indexOf(value);
        return Math.max(i, 0);
    }

    public void cycle(int dir) {
        int n = modes.size();
        set(modes.get(((index() + dir) % n + n) % n));
    }

    @Override
    public String display() {
        return value;
    }

    @Override
    public void click(int button) {
        cycle(button == 1 ? -1 : 1);
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(value);
    }

    @Override
    public void fromJson(JsonElement e) {
        if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
            String s = e.getAsString();
            if (modes.contains(s)) value = s;
        }
    }
}
