package dev.nexus.module;

import dev.nexus.Config;
import dev.nexus.setting.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    public final String name;
    public final String description;
    public final Category category;
    protected final MinecraftClient mc = MinecraftClient.getInstance();

    private final List<Setting<?>> settings = new ArrayList<>();
    private boolean enabled;
    private int key = -1;
    boolean keyDown;
    /** GUI state: whether the settings list is expanded. */
    public boolean expanded;

    protected Module(String name, String description, Category category) {
        this.name = name;
        this.description = description;
        this.category = category;
    }

    protected <S extends Setting<?>> S add(S setting) {
        settings.add(setting);
        return setting;
    }

    public List<Setting<?>> settings() {
        return settings;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean value) {
        if (value == enabled) return;
        enabled = value;
        try {
            if (value) onEnable();
            else onDisable();
        } catch (Throwable t) {
            ModuleManager.fail(this, t);
        }
        Config.markDirty();
    }

    public void toggle() {
        setEnabled(!enabled);
    }

    /** Used when loading config: restores state without running enable hooks. */
    public void restoreEnabled(boolean value) {
        if (persistEnabled()) enabled = value;
    }

    protected boolean persistEnabled() {
        return true;
    }

    public int key() {
        return key;
    }

    public void setKey(int key) {
        this.key = key;
        Config.markDirty();
    }

    protected void onEnable() {
    }

    protected void onDisable() {
    }

    public void onTick() {
    }

    public void onRender3D() {
    }

    public void onHud(DrawContext ctx) {
    }

    public void onShutdown() {
    }

    public void onDisconnect() {
    }
}
