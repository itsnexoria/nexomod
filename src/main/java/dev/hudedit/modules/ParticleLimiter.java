package dev.hudedit.modules;

import java.util.concurrent.ThreadLocalRandom;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;

/** Caps how many particles get created (hooked by a mixin into particle creation). Hit particles can be kept. */
public final class ParticleLimiter extends Module {
	public static ParticleLimiter INSTANCE;

	private final Setting.Num dist = add(new Setting.Num("dist", "Max distance (blocks)", 24, 4, 64, 4));
	private final Setting.Num density = add(new Setting.Num("density", "Density %", 60, 10, 100, 10));
	private final Setting.Num perTick = add(new Setting.Num("pertick", "Max new per tick", 60, 10, 300, 10));
	private final Setting.Bool keepHits = add(new Setting.Bool("keephits", "Keep hit/crit particles", true));

	public static long calls;
	private int created;

	public ParticleLimiter() {
		super("particle_limit", "Particle limiter", "Fewer particles = more FPS in big fights and farms.", Category.UTILITY, false);
		INSTANCE = this;
	}

	@Override
	public void tick() {
		created = 0;
	}

	/** True when this particle may be created. Never throws. */
	public boolean allow(ParticleOptions o, double x, double y, double z) {
		calls++;
		try {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null) return true;
			if (keepHits.value) {
				ParticleType<?> t = o.getType();
				if (t == ParticleTypes.CRIT || t == ParticleTypes.ENCHANTED_HIT || t == ParticleTypes.DAMAGE_INDICATOR
					|| t == ParticleTypes.SWEEP_ATTACK) return true;
			}
			double dx = x - mc.player.getX(), dy = y - mc.player.getY(), dz = z - mc.player.getZ();
			double d = dist.value;
			if (dx * dx + dy * dy + dz * dz > d * d) return false;
			if (density.value < 100 && ThreadLocalRandom.current().nextInt(100) >= density.i()) return false;
			return ++created <= perTick.i();
		} catch (Throwable t) {
			dev.hudedit.core.Log.debug("ParticleLimiter.allow", t);
			return true;
		}
	}
}
