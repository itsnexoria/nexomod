package dev.hudedit.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.hudedit.core.Hooks;
import dev.hudedit.modules.Freelook;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

@Mixin(Entity.class)
public abstract class EntityMixin {
	@Inject(method = "turn", at = @At("HEAD"), cancellable = true, require = 0)
	private void hudedit$freelookTurn(double yRot, double xRot, CallbackInfo ci) {
		Hooks.turn++;
		if (Freelook.active && (Object) this == Minecraft.getInstance().player) {
			Freelook.yaw += (float) yRot * Freelook.sens;
			float dp = (float) xRot * Freelook.sens * (Freelook.invertY ? -1f : 1f);
			Freelook.pitch = Math.max(-90f, Math.min(90f, Freelook.pitch + dp));
			ci.cancel();
		}
	}
}
