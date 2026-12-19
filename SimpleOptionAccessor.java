package dev.nexus.mixin;

import net.minecraft.client.option.SimpleOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SimpleOption.class)
public interface SimpleOptionAccessor<T> {
    /** Sets the option value without running the slider validator (needed for gamma above 1.0). */
    @Accessor("value")
    void nexus$setRawValue(T value);
}
