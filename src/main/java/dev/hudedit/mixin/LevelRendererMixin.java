package dev.hudedit.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.hudedit.modules.BlockOutline;
import dev.hudedit.modules.MotionSaver;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;

/**
 * Hook for the chunk rebuild limiter (LevelRenderer.compileSections schedules the dirty chunk sections each frame) and
 * for the block outline module (renderHitOutline takes the line colour and width as its last two arguments).
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	@Inject(method = "compileSections", at = @At("HEAD"), cancellable = true, require = 0)
	private void hudedit$limitRebuilds(Camera camera, CallbackInfo ci) {
		if (MotionSaver.skipThisFrame()) ci.cancel();
	}

	@ModifyVariable(method = "renderHitOutline", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private int hudedit$outlineColor(int color) {
		return BlockOutline.color(color);
	}

	@ModifyVariable(method = "renderHitOutline", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private float hudedit$outlineWidth(float width) {
		return BlockOutline.width(width);
	}
}
