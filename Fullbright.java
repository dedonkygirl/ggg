package dev.nexus.modules;

import dev.nexus.mixin.SimpleOptionAccessor;
import dev.nexus.module.Category;
import dev.nexus.module.Module;
import dev.nexus.setting.ModeSetting;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;

public class Fullbright extends Module {
    private final ModeSetting mode = add(new ModeSetting("Mode", "Gamma", "Gamma", "Night Vision"));

    private Double originalGamma;
    private String appliedMode;

    public Fullbright() {
        super("Fullbright", "Makes everything fully lit, even in caves and at night.", Category.RENDER);
    }

    @SuppressWarnings("unchecked")
    private void setGamma(double v) {
        ((SimpleOptionAccessor<Double>) (Object) mc.options.getGamma()).nexus$setRawValue(v);
    }

    private void restore() {
        if (originalGamma != null) {
            setGamma(originalGamma);
            originalGamma = null;
        }
        if (mc.player != null && "Night Vision".equals(appliedMode)) {
            mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
        }
        appliedMode = null;
    }

    @Override
    protected void onDisable() {
        restore();
    }

    @Override
    public void onShutdown() {
        restore();
    }

    @Override
    public void onTick() {
        if (appliedMode != null && !appliedMode.equals(mode.get())) restore();
        if (mode.is("Gamma")) {
            if (originalGamma == null) originalGamma = mc.options.getGamma().getValue();
            if (mc.options.getGamma().getValue() < 999.0) setGamma(1000.0);
            appliedMode = "Gamma";
        } else {
            if (mc.player == null) return;
            StatusEffectInstance cur = mc.player.getStatusEffect(StatusEffects.NIGHT_VISION);
            if (cur == null || cur.getDuration() < 400) {
                mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 1200, 0, false, false, false));
            }
            appliedMode = "Night Vision";
        }
    }
}
