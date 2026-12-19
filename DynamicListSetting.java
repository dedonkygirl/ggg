package dev.nexus.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.List;
import java.util.function.Supplier;

/** A string setting that cycles through options computed at click time (e.g. online players). */
public class DynamicListSetting extends Setting<String> {
    private final Supplier<List<String>> options;

    public DynamicListSetting(String name, String def, Supplier<List<String>> options) {
        super(name, def);
        this.options = options;
    }

    @Override
    public String display() {
        return value;
    }

    @Override
    public void click(int button) {
        List<String> list = options.get();
        if (list.isEmpty()) return;
        int idx = list.indexOf(value);
        int dir = button == 1 ? -1 : 1;
        int n = list.size();
        int next = idx < 0 ? 0 : ((idx + dir) % n + n) % n;
        set(list.get(next));
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(value);
    }

    @Override
    public void fromJson(JsonElement e) {
        if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
            value = e.getAsString();
        }
    }
}
