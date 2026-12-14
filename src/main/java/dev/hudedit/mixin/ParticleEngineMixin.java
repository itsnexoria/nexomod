package dev.hudedit.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.hudedit.core.Hooks;
import dev.hudedit.modules.ParticleLimiter;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;

@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
	@Inject(method = "createParticle", at = @At("HEAD"), cancellable = true, require = 0)
	private void hudedit$limit(ParticleOptions options, double x, double y, double z, double xa, double ya, double za,
			CallbackInfoReturnable<Particle> cir) {
		Hooks.particle++;
		ParticleLimiter l = ParticleLimiter.INSTANCE;
		if (l != null && l.enabled && !l.allow(options, x, y, z)) cir.setReturnValue(null);
	}
}
