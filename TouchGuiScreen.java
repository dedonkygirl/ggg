package dev.nexus.gui;

import dev.nexus.Config;
import dev.nexus.NexusClient;
import dev.nexus.module.Category;
import dev.nexus.module.Module;
import dev.nexus.module.ModuleManager;
import dev.nexus.setting.BoolSetting;
import dev.nexus.setting.ColorSetting;
import dev.nexus.setting.NumberSetting;
import dev.nexus.setting.Setting;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Touch-first GUI: big hit targets, category tabs, one scrolling column, steppers instead of sliders,
 * and explicit scroll buttons (so it works with PojavLauncher's virtual cursor, a finger drag, or a mouse wheel).
 */
public class TouchGuiScreen extends Screen {
    private static Category tab = Category.RENDER;
    private static int scroll;

    private final List<Hit> hits = new ArrayList<>();
    private double pressX, pressY;
    private boolean pressing, moved;
    private Hit pressHit;
    private Module binding;

    private int rowH, listTop, viewH, contentH;

    public TouchGuiScreen() {
        super(Text.literal("Nexus"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        Config.save();
        super.close();
    }

    @Override
    protected void init() {
        rowH = Math.max(26, Math.min(44, height / 9));
        listTop = rowH * 2;
        viewH = Math.max(10, height - listTop);
    }

    private void button(DrawContext ctx, int x, int y, int w, int h, String label, int bg, IntConsumer click) {
        TextRenderer tr = textRenderer;
        ctx.fill(x, y, x + w, y + h, bg);
        ctx.drawCenteredTextWithShadow(tr, label, x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
        hits.add(new Hit(x, y, w, h, 0, height, click, null));
    }

    private void drawSwitch(DrawContext ctx, int x, int y, int w, int h, boolean on) {
        ctx.fill(x, y, x + w, y + h, on ? 0xFF34C759 : 0xFF555566);
        int k = h - 4;
        int kx = on ? x + w - k - 2 : x + 2;
        ctx.fill(kx, y + 2, kx + k, y + 2 + k, 0xFFFFFFFF);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        hits.clear();
        TextRenderer tr = textRenderer;
        ctx.fill(0, 0, width, height, 0xF0101018);

        // ---- top bar
        ctx.fill(0, 0, width, rowH, 0xFF1B1D2E);
        ctx.drawTextWithShadow(tr, "Nexus", 10, (rowH - 8) / 2, 0xFF4C8DFF);
        button(ctx, width - rowH, 2, rowH - 2, rowH - 4, "X", 0xFFB3261E, b -> close());
        String dt = "Desktop GUI";
        int dw = tr.getWidth(dt) + 16;
        button(ctx, width - rowH - dw - 6, 2, dw, rowH - 4, dt, 0xFF3A3F5C, b -> {
            Config.guiMode = "DESKTOP";
            Config.markDirty();
            client.setScreen(new ClickGuiScreen());
        });

        // ---- tabs
        Category[] cats = Category.values();
        int tw = width / cats.length;
        for (int i = 0; i < cats.length; i++) {
            Category c = cats[i];
            int x = i * tw;
            int w = i == cats.length - 1 ? width - x : tw;
            boolean sel = c == tab;
            ctx.fill(x, rowH, x + w - 1, rowH * 2, sel ? 0xFF2E5AA8 : 0xFF262636);
            ctx.drawCenteredTextWithShadow(tr, c.label, x + w / 2, rowH + (rowH - 8) / 2, 0xFFFFFFFF);
            hits.add(new Hit(x, rowH, w, rowH, 0, height, b -> {
                tab = c;
                scroll = 0;
            }, null));
        }

        // ---- list
        int x0 = 6;
        int x1 = width - rowH - 12;
        int lw = x1 - x0;
        List<Module> mods = ModuleManager.byCategory(tab);
        contentH = 8;
        for (Module m : mods) {
            contentH += rowH;
            if (m.expanded) {
                for (Setting<?> s : m.settings()) {
                    if (s.isVisible()) contentH += rowH;
                }
                contentH += rowH; // keybind row
            }
            contentH += 4;
        }
        int maxScroll = Math.max(0, contentH - viewH);
        scroll = Math.max(0, Math.min(maxScroll, scroll));

        ctx.enableScissor(0, listTop, width, height);
        int y = listTop + 4 - scroll;
        for (Module m : mods) {
            // module header row
            ctx.fill(x0, y, x1, y + rowH - 2, m.isEnabled() ? 0xFF1F3C73 : 0xFF202030);
            ctx.drawTextWithShadow(tr, tr.trimToWidth(m.name, lw - 90), x0 + 8, y + (rowH - 10) / 2, 0xFFFFFFFF);
            ctx.drawTextWithShadow(tr, m.expanded ? "v" : ">", x0 + lw - 82, y + (rowH - 10) / 2, 0xFF9999AA);
            int swW = 44, swH = Math.min(22, rowH - 10);
            int swX = x1 - swW - 8, swY = y + (rowH - 2 - swH) / 2;
            drawSwitch(ctx, swX, swY, swW, swH, m.isEnabled());
            hits.add(new Hit(x0, y, lw - swW - 14, rowH - 2, listTop, height, b -> {
                m.expanded = !m.expanded;
                Config.markDirty();
            }, null));
            hits.add(new Hit(swX - 6, y, swW + 14, rowH - 2, listTop, height, b -> m.toggle(), null));
            y += rowH;
            if (m.expanded) {
                for (Setting<?> s : m.settings()) {
                    if (!s.isVisible()) continue;
                    drawSetting(ctx, s, x0 + 10, y, x1, lw - 10);
                    y += rowH;
                }
                drawBind(ctx, m, x0 + 10, y, x1, lw - 10);
                y += rowH;
            }
            y += 4;
        }
        ctx.disableScissor();

        // ---- scroll buttons (always on top, right edge)
        int sb = rowH;
        int sx = width - sb - 4;
        int step = rowH * 3;
        button(ctx, sx, listTop + 6, sb, sb, "^", 0xCC3A3F5C, b -> scroll -= step);
        button(ctx, sx, height - sb - 6, sb, sb, "v", 0xCC3A3F5C, b -> scroll += step);
        if (maxScroll > 0) {
            int trackTop = listTop + sb + 12;
            int trackBot = height - sb - 12;
            int th = Math.max(20, (int) ((long) (trackBot - trackTop) * viewH / contentH));
            int ty = trackTop + (int) ((long) (trackBot - trackTop - th) * scroll / maxScroll);
            ctx.fill(sx + sb / 2 - 2, trackTop, sx + sb / 2 + 2, trackBot, 0x55FFFFFF);
            ctx.fill(sx + sb / 2 - 3, ty, sx + sb / 2 + 3, ty + th, 0xCC4C8DFF);
        }
    }

    private void drawSetting(DrawContext ctx, Setting<?> s, int x, int y, int xEnd, int w) {
        TextRenderer tr = textRenderer;
        int h = rowH - 2;
        ctx.fill(x, y, xEnd, y + h, 0xFF171722);
        int ty = y + (h - 8) / 2;
        if (s instanceof NumberSetting n) {
            int bw = h;
            // minus
            ctx.fill(x + 4, y + 3, x + 4 + bw - 6, y + h - 3, 0xFF3A3F5C);
            ctx.drawCenteredTextWithShadow(tr, "-", x + 4 + (bw - 6) / 2, ty, 0xFFFFFFFF);
            hits.add(new Hit(x + 4, y + 3, bw - 6, h - 6, listTop, height, b -> n.nudge(-1), null));
            // plus
            int px = xEnd - 4 - (bw - 6);
            ctx.fill(px, y + 3, px + bw - 6, y + h - 3, 0xFF3A3F5C);
            ctx.drawCenteredTextWithShadow(tr, "+", px + (bw - 6) / 2, ty, 0xFFFFFFFF);
            hits.add(new Hit(px, y + 3, bw - 6, h - 6, listTop, height, b -> n.nudge(1), null));
            // progress bar behind the label
            int barX = x + bw, barW = px - 4 - barX;
            ctx.fill(barX, y + h - 5, barX + barW, y + h - 2, 0xFF2A2A3A);
            ctx.fill(barX, y + h - 5, barX + (int) Math.round(barW * n.fraction()), y + h - 2, 0xFF4C8DFF);
            String label = tr.trimToWidth(n.name, Math.max(10, barW - tr.getWidth(n.display()) - 8)) + ": " + n.display();
            ctx.drawCenteredTextWithShadow(tr, label, barX + barW / 2, y + 4, 0xFFFFFFFF);
        } else if (s instanceof BoolSetting bs) {
            ctx.drawTextWithShadow(tr, tr.trimToWidth(s.name, w - 64), x + 8, ty, 0xFFDDDDDD);
            int swW = 40, swH = Math.min(20, h - 6);
            drawSwitch(ctx, xEnd - swW - 8, y + (h - swH) / 2, swW, swH, bs.on());
            hits.add(new Hit(x, y, xEnd - x, h, listTop, height, b -> bs.click(0), null));
        } else if (s instanceof ColorSetting cs) {
            ctx.drawTextWithShadow(tr, tr.trimToWidth(s.name, w - 110), x + 8, ty, 0xFFDDDDDD);
            ctx.fill(xEnd - 96, y + 4, xEnd - 76, y + h - 4, 0xFF000000 | cs.rgb());
            ctx.drawTextWithShadow(tr, "< " + cs.display() + " >", xEnd - 70, ty, 0xFF8FB8FF);
            int mid = x + (xEnd - x) / 2;
            hits.add(new Hit(x, y, mid - x, h, listTop, height, b -> cs.click(1), null));
            hits.add(new Hit(mid, y, xEnd - mid, h, listTop, height, b -> cs.click(0), null));
        } else {
            String val = "< " + s.display() + " >";
            int vw = tr.getWidth(val);
            ctx.drawTextWithShadow(tr, tr.trimToWidth(s.name, Math.max(20, w - vw - 20)), x + 8, ty, 0xFFDDDDDD);
            ctx.drawTextWithShadow(tr, val, xEnd - vw - 8, ty, 0xFF8FB8FF);
            int mid = x + (xEnd - x) / 2;
            hits.add(new Hit(x, y, mid - x, h, listTop, height, b -> s.click(1), null));
            hits.add(new Hit(mid, y, xEnd - mid, h, listTop, height, b -> s.click(0), null));
        }
    }

    private void drawBind(DrawContext ctx, Module m, int x, int y, int xEnd, int w) {
        TextRenderer tr = textRenderer;
        int h = rowH - 2;
        ctx.fill(x, y, xEnd, y + h, 0xFF171722);
        int ty = y + (h - 8) / 2;
        String val = binding == m ? "press a key..." : KeyNames.name(m.key());
        ctx.drawTextWithShadow(tr, "Keybind (needs a keyboard)", x + 8, ty, 0xFFDDDDDD);
        int vw = tr.getWidth(val);
        ctx.drawTextWithShadow(tr, val, xEnd - vw - 8, ty, binding == m ? 0xFFFFD60A : 0xFF8FB8FF);
        hits.add(new Hit(x, y, xEnd - x, h, listTop, height, b -> {
            if (m.key() >= 0 && binding != m) m.setKey(-1);
            else binding = m;
        }, null));
    }

    // ------------------------------------------------------------------ input

    private Hit topHit(double mx, double my) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            if (hits.get(i).contains(mx, my)) return hits.get(i);
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (binding != null) {
            binding = null;
            return true;
        }
        pressing = true;
        moved = false;
        pressX = mx;
        pressY = my;
        pressHit = topHit(mx, my);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!pressing) return super.mouseDragged(mx, my, button, dx, dy);
        if (!moved && (Math.abs(mx - pressX) > 6 || Math.abs(my - pressY) > 6)) moved = true;
        if (moved) scroll -= (int) Math.round(dy);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (pressing && !moved && pressHit != null && pressHit.click != null) {
            pressHit.click.accept(0);
        }
        pressing = false;
        pressHit = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll -= (int) Math.round(vertical * rowH);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (binding != null) {
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE) {
                binding.setKey(-1);
            } else if (keyCode != GLFW.GLFW_KEY_ESCAPE) {
                binding.setKey(keyCode);
            }
            binding = null;
            return true;
        }
        if (NexusClient.openKey != null && NexusClient.openKey.matchesKey(keyCode, scanCode)) {
            close();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_PAGE_DOWN) scroll += rowH * 4;
        if (keyCode == GLFW.GLFW_KEY_PAGE_UP) scroll -= rowH * 4;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
