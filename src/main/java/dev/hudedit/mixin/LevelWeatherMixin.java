package dev.hudedit.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.hudedit.core.Hooks;
import dev.hudedit.modules.CustomWeather;
import net.minecraft.world.level.Level;

/** Client-side only: the integrated server shares this class, so every hook checks isClientSide(). */
@Mixin(Level.class)
public abstract class LevelWeatherMixin {
	@Inject(method = "getRainLevel", at = @At("RETURN"), cancellable = true, require = 0)
	private void hudedit$rain(float partialTick, CallbackInfoReturnable<Float> cir) {
		if (!((Level) (Object) this).isClientSide()) return;
		Hooks.rain++;
		Float v = CustomWeather.rain(cir.getReturnValue());
		if (v != null) cir.setReturnValue(v);
	}

	@Inject(method = "getThunderLevel", at = @At("RETURN"), cancellable = true, require = 0)
	private void hudedit$thunder(float partialTick, CallbackInfoReturnable<Float> cir) {
		if (!((Level) (Object) this).isClientSide()) return;
		Hooks.thunder++;
		Float v = CustomWeather.thunder(cir.getReturnValue());
		if (v != null) cir.setReturnValue(v);
	}
}
