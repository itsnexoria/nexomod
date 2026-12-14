package dev.hudedit.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.hudedit.core.Hooks;
import dev.hudedit.modules.PhotoCamera;
import dev.hudedit.modules.Zoom;
import net.minecraft.client.MouseHandler;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true, require = 0)
	private void hudedit$zoomScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
		Hooks.scroll++;
		if (PhotoCamera.onScroll(yOffset) || Zoom.onScroll(yOffset) || dev.hudedit.modules.HotbarLock.blocksScroll()) ci.cancel();
	}
}
