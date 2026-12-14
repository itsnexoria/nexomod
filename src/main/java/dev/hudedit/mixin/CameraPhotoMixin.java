package dev.hudedit.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.hudedit.core.Hooks;
import dev.hudedit.modules.PhotoCamera;
import net.minecraft.client.Camera;

/** Kept separate from CameraMixin so that if this hook fails on a game version, Freelook keeps working. */
@Mixin(Camera.class)
public abstract class CameraPhotoMixin {
	@Shadow
	protected abstract void setPosition(double x, double y, double z);

	@Inject(method = "setup", at = @At("TAIL"), require = 0)
	private void hudedit$photo(CallbackInfo ci) {
		if (!PhotoCamera.active) return;
		double[] p = PhotoCamera.position();
		this.setPosition(p[0], p[1], p[2]);
		Hooks.camPos++;
	}
}
