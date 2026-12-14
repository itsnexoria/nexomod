package dev.hudedit.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.OptionInstance;

@Mixin(OptionInstance.class)
public interface OptionInstanceAccessor {
	@Accessor("value")
	void hudedit$setValue(Object value);
}
