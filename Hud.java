package dev.nexus.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.List;

/** Stacks HUD text blocks in the four screen corners so modules never overlap. */
public final class Hud {
    public static final String[] ANCHORS = {"Top Left", "Top Right", "Bottom Left", "Bottom Right"};
    private static final int[] cursor = new int[4];

    private Hud() {
    }

    public static void begin() {
        for (int i = 0; i < 4; i++) cursor[i] = 4;
    }

    public static void draw(DrawContext ctx, String anchor, String title, List<String> lines, int rgb) {
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        int a = 0;
        for (int i = 0; i < ANCHORS.length; i++) {
            if (ANCHORS[i].equals(anchor)) a = i;
        }
        int w = title == null ? 0 : tr.getWidth(title);
        for (String s : lines) w = Math.max(w, tr.getWidth(s));
        w += 8;
        int rows = lines.size() + (title == null ? 0 : 1);
        int h = rows * 10 + 4;
        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();
        boolean left = a == 0 || a == 2;
        boolean top = a < 2;
        int x = left ? 4 : sw - w - 4;
        int y = top ? cursor[a] : sh - cursor[a] - h;
        ctx.fill(x, y, x + w, y + h, 0x78000000);
        int ty = y + 3;
        if (title != null) {
            ctx.drawTextWithShadow(tr, title, x + 4, ty, 0xFF000000 | rgb);
            ty += 10;
        }
        for (String s : lines) {
            ctx.drawTextWithShadow(tr, s, x + 4, ty, 0xFFFFFFFF);
            ty += 10;
        }
        cursor[a] += h + 3;
    }
}
