package dev.nexus.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public class ColorSetting extends Setting<Integer> {
    public static final int[] PALETTE = {
            0xFF3B30, 0xFF9500, 0xFFD60A, 0x7CFC00, 0x34C759, 0x00E5FF,
            0x0A84FF, 0xBF5AF2, 0xFF2D95, 0xFFFFFF, 0x8E8E93, 0xA2845E
    };
    public static final String[] NAMES = {
            "Red", "Orange", "Yellow", "Lime", "Green", "Cyan",
            "Blue", "Purple", "Pink", "White", "Gray", "Brown"
    };

    public ColorSetting(String name, int rgb) {
        super(name, rgb & 0xFFFFFF);
    }

    public int rgb() {
        return value;
    }

    public int argb(int alpha) {
        return ((alpha & 0xFF) << 24) | value;
    }

    private int index() {
        for (int i = 0; i < PALETTE.length; i++) {
            if (PALETTE[i] == value) return i;
        }
        return -1;
    }

    @Override
    public String display() {
        int i = index();
        return i >= 0 ? NAMES[i] : String.format("#%06X", value);
    }

    @Override
    public void click(int button) {
        int n = PALETTE.length;
        int i = index();
        int dir = button == 1 ? -1 : 1;
        int next = i < 0 ? 0 : ((i + dir) % n + n) % n;
        set(PALETTE[next]);
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(value);
    }

    @Override
    public void fromJson(JsonElement e) {
        if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
            value = e.getAsInt() & 0xFFFFFF;
        }
    }
}
