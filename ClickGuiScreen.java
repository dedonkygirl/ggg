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

/** Desktop ClickGUI: one draggable, scrollable panel per category. */
public class ClickGuiScreen extends Screen {
    private static final int PW = 140, HH = 18, MH = 16, SH = 14;
    private static final int COL_ACCENT = 0xFF4C8DFF;

    private static final class Panel {
        final Category cat;
        int x, y, scroll;
        boolean open;

        Panel(Category cat, int x, int y, boolean open) {
            this.cat = cat;
            this.x = x;
            this.y = y;
            this.open = open;
        }
    }

    private final List<Panel> panels = new ArrayList<>();
    private final List<Hit> hits = new ArrayList<>();
    private Hit dragging;
    private Module binding;
    private String hoverDescription;

    public ClickGuiScreen() {
        super(Text.literal("Nexus"));
        int i = 0;
        for (Category c : Category.values()) {
            int[] saved = Config.panels.get(c.name());
            if (saved != null) {
                panels.add(new Panel(c, saved[0], saved[1], saved[2] == 1));
            } else {
                panels.add(new Panel(c, 10 + i * (PW + 8), 28, true));
            }
            i++;
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        savePanels();
        Config.save();
        super.close();
    }

    private void savePanels() {
        for (Panel p : panels) {
            Config.panels.put(p.cat.name(), new int[]{p.x, p.y, p.open ? 1 : 0});
        }
    }

    private int settingsHeight(Module m) {
        int n = 1; // bind row
        for (Setting<?> s : m.settings()) {
            if (s.isVisible()) n++;
        }
        return n * SH;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        hits.clear();
        hoverDescription = null;
        ctx.fill(0, 0, width, height, 0x90000000);
        for (Panel p : panels) {
            p.x = clamp(p.x, 0, Math.max(0, width - PW));
            p.y = clamp(p.y, 0, Math.max(0, height - HH));
            renderPanel(ctx, p, mx, my);
        }
        TextRenderer tr = textRenderer;
        String t = "Touch GUI";
        int bw = tr.getWidth(t) + 12;
        int bx = width - bw - 6;
        boolean hov = mx >= bx && mx < bx + bw && my >= 4 && my < 18;
        ctx.fill(bx, 4, bx + bw, 18, hov ? 0xFF3A3F5C : 0xFF2B2D42);
        ctx.drawCenteredTextWithShadow(tr, t, bx + bw / 2, 7, 0xFFFFFFFF);
        hits.add(new Hit(bx, 4, bw, 14, 0, height, b -> {
            Config.guiMode = "TOUCH";
            Config.markDirty();
            savePanels();
            client.setScreen(new TouchGuiScreen());
        }, null));
        ctx.drawTextWithShadow(tr, "Nexus  |  left-click: toggle  |  right-click: settings  |  scroll panels with wheel", 8, 7, 0xFFAAAAAA);
        if (hoverDescription != null) {
            int w = tr.getWidth(hoverDescription) + 8;
            int x = clamp(mx + 8, 2, Math.max(2, width - w - 2));
            int y = clamp(my + 12, 2, height - 14);
            ctx.fill(x, y, x + w, y + 12, 0xE0000000);
            ctx.drawTextWithShadow(tr, hoverDescription, x + 4, y + 2, 0xFFFFFFFF);
        }
    }

    private void renderPanel(DrawContext ctx, Panel p, int mx, int my) {
        TextRenderer tr = textRenderer;
        int x = p.x, y = p.y;
        ctx.fill(x, y, x + PW, y + HH, 0xFF2B2D42);
        ctx.fill(x, y + HH - 2, x + PW, y + HH, COL_ACCENT);
        ctx.drawCenteredTextWithShadow(tr, p.cat.label + (p.open ? "" : "  +"), x + PW / 2, y + 5, 0xFFFFFFFF);
        hits.add(new Hit(x, y, PW, HH, 0, height, b -> {
            if (b == 1) p.open = !p.open;
        }, (mx2, my2, dx, dy) -> {
            p.x = clamp(p.x + (int) Math.round(dx), 0, Math.max(0, width - PW));
            p.y = clamp(p.y + (int) Math.round(dy), 0, Math.max(0, height - HH));
        }));
        if (!p.open) return;

        List<Module> mods = ModuleManager.byCategory(p.cat);
        int content = 0;
        for (Module m : mods) {
            content += MH;
            if (m.expanded) content += settingsHeight(m);
        }
        int bodyTop = y + HH;
        int maxH = Math.max(40, height - bodyTop - 4);
        int view = Math.min(content, maxH);
        p.scroll = clamp(p.scroll, 0, Math.max(0, content - view));
        ctx.fill(x, bodyTop, x + PW, bodyTop + view, 0xE0101018);
        ctx.enableScissor(x, bodyTop, x + PW, bodyTop + view);
        int yy = bodyTop - p.scroll;
        for (Module m : mods) {
            yy = renderModule(ctx, m, x, yy, bodyTop, bodyTop + view, mx, my);
        }
        ctx.disableScissor();
    }

    private int renderModule(DrawContext ctx, Module m, int x, int y, int clipTop, int clipBottom, int mx, int my) {
        TextRenderer tr = textRenderer;
        boolean hov = mx >= x && mx < x + PW && my >= y && my < y + MH && my >= clipTop && my < clipBottom;
        int bg = m.isEnabled() ? 0xFF1F3C73 : (hov ? 0xFF262636 : 0xFF181822);
        ctx.fill(x, y, x + PW, y + MH, bg);
        if (m.isEnabled()) ctx.fill(x, y, x + 2, y + MH, COL_ACCENT);
        ctx.drawTextWithShadow(tr, tr.trimToWidth(m.name, PW - 24), x + 6, y + 4, m.isEnabled() ? 0xFFFFFFFF : 0xFFBBBBBB);
        ctx.drawTextWithShadow(tr, m.expanded ? "v" : ">", x + PW - 11, y + 4, 0xFF888888);
        if (hov) hoverDescription = m.description;
        hits.add(new Hit(x, y, PW, MH, clipTop, clipBottom, b -> {
            if (b == 0) m.toggle();
            else if (b == 1) {
                m.expanded = !m.expanded;
                Config.markDirty();
            }
        }, null));
        int yy = y + MH;
        if (!m.expanded) return yy;
        for (Setting<?> s : m.settings()) {
            if (!s.isVisible()) continue;
            renderSetting(ctx, s, x, yy, clipTop, clipBottom, mx, my);
            yy += SH;
        }
        renderBind(ctx, m, x, yy, clipTop, clipBottom, mx, my);
        yy += SH;
        return yy;
    }

    private void renderSetting(DrawContext ctx, Setting<?> s, int x, int y, int clipTop, int clipBottom, int mx, int my) {
        TextRenderer tr = textRenderer;
        boolean hov = mx >= x && mx < x + PW && my >= y && my < y + SH && my >= clipTop && my < clipBottom;
        ctx.fill(x + 2, y, x + PW, y + SH, hov ? 0xFF22222E : 0xFF14141C);
        if (s instanceof NumberSetting n) {
            int fw = (int) Math.round((PW - 2) * n.fraction());
            ctx.fill(x + 2, y, x + 2 + fw, y + SH, 0xFF2E5AA8);
            String txt = tr.trimToWidth(n.name, PW - 40) + ": " + n.display();
            ctx.drawTextWithShadow(tr, txt, x + 6, y + 3, 0xFFFFFFFF);
            final int sx = x + 2, sw = PW - 2;
            hits.add(new Hit(x + 2, y, PW - 2, SH, clipTop, clipBottom,
                    b -> n.setFraction((lastMouseX - sx) / (double) sw),
                    (mx2, my2, dx, dy) -> n.setFraction((mx2 - sx) / (double) sw)));
        } else if (s instanceof BoolSetting bs) {
            ctx.drawTextWithShadow(tr, tr.trimToWidth(s.name, PW - 36), x + 6, y + 3, 0xFFDDDDDD);
            int col = bs.on() ? 0xFF34C759 : 0xFFFF3B30;
            ctx.fill(x + PW - 26, y + 2, x + PW - 4, y + SH - 2, col);
            ctx.drawCenteredTextWithShadow(tr, bs.display(), x + PW - 15, y + 3, 0xFFFFFFFF);
            hits.add(new Hit(x + 2, y, PW - 2, SH, clipTop, clipBottom, b -> bs.click(b), null));
        } else if (s instanceof ColorSetting cs) {
            ctx.drawTextWithShadow(tr, tr.trimToWidth(s.name, PW - 60), x + 6, y + 3, 0xFFDDDDDD);
            ctx.fill(x + PW - 52, y + 2, x + PW - 38, y + SH - 2, 0xFF000000 | cs.rgb());
            ctx.drawTextWithShadow(tr, cs.display(), x + PW - 35, y + 3, 0xFFAAAAAA);
            hits.add(new Hit(x + 2, y, PW - 2, SH, clipTop, clipBottom, b -> cs.click(b), null));
        } else {
            String val = s.display();
            int vw = tr.getWidth(val);
            ctx.drawTextWithShadow(tr, tr.trimToWidth(s.name, Math.max(20, PW - vw - 14)), x + 6, y + 3, 0xFFDDDDDD);
            ctx.drawTextWithShadow(tr, val, x + PW - vw - 5, y + 3, 0xFF8FB8FF);
            hits.add(new Hit(x + 2, y, PW - 2, SH, clipTop, clipBottom, b -> s.click(b), null));
        }
    }

    private void renderBind(DrawContext ctx, Module m, int x, int y, int clipTop, int clipBottom, int mx, int my) {
        TextRenderer tr = textRenderer;
        boolean hov = mx >= x && mx < x + PW && my >= y && my < y + SH && my >= clipTop && my < clipBottom;
        ctx.fill(x + 2, y, x + PW, y + SH, hov ? 0xFF22222E : 0xFF14141C);
        String val = binding == m ? "press a key..." : KeyNames.name(m.key());
        int vw = tr.getWidth(val);
        ctx.drawTextWithShadow(tr, "Keybind", x + 6, y + 3, 0xFFDDDDDD);
        ctx.drawTextWithShadow(tr, val, x + PW - vw - 5, y + 3, binding == m ? 0xFFFFD60A : 0xFF8FB8FF);
        hits.add(new Hit(x + 2, y, PW - 2, SH, clipTop, clipBottom, b -> {
            if (b == 1) {
                m.setKey(-1);
                binding = null;
            } else {
                binding = m;
            }
        }, null));
    }

    private double lastMouseX;

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        lastMouseX = mx;
        if (binding != null) {
            binding = null;
            return true;
        }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (h.contains(mx, my)) {
                if (h.click != null) h.click.accept(button);
                if (h.drag != null) dragging = h;
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging != null && dragging.drag != null) {
            dragging.drag.drag(mx, my, dx, dy);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = null;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        for (Panel p : panels) {
            if (p.open && mx >= p.x && mx < p.x + PW && my >= p.y + HH) {
                p.scroll -= (int) Math.round(vertical * MH);
                return true;
            }
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (binding != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                // cancel
            } else if (keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE) {
                binding.setKey(-1);
            } else {
                binding.setKey(keyCode);
            }
            binding = null;
            return true;
        }
        if (NexusClient.openKey != null && NexusClient.openKey.matchesKey(keyCode, scanCode)) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
