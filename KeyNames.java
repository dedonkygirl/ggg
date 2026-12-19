package dev.nexus.gui;

import net.minecraft.client.util.InputUtil;

final class KeyNames {
    private KeyNames() {
    }

    static String name(int key) {
        if (key < 0) return "None";
        try {
            return InputUtil.fromKeyCode(key, -1).getLocalizedText().getString();
        } catch (Throwable t) {
            return "Key " + key;
        }
    }
}
