package dev.hudedit.modules;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import dev.hudedit.core.Fmt;
import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;

/** Warns a few seconds before a potion effect runs out, and when a beacon effect starts fading because you left its range. */
public final class EffectAlarm extends Module {
	private final Setting.Num lead = add(new Setting.Num("lead", "Warn this many seconds before an effect ends", 10f, 2f, 60f, 1f));
	private final Setting.Num minLen = add(new Setting.Num("minlen", "Ignore effects that lasted less than (seconds)", 30f, 0f, 600f, 5f));
	private final Setting.Bool beacon = add(new Setting.Bool("beacon", "Beacon effects: warn when you leave the beacon", true));
	private final Setting.Num beaconLead = add(new Setting.Num("beaconlead", "Beacon warning at (seconds left)", 3f, 1f, 8f, 1f));
	private final Setting.Bool sound = add(new Setting.Bool("sound", "Alarm sound", true));

	/** What was seen of one effect: the longest duration (to tell short effects from long ones) and whether it was already announced. */
	private static final class Seen {
		int longest;
		int last;
		boolean warned;
	}

	private final Map<Holder<MobEffect>, Seen> seen = new HashMap<>();
	private final Set<Holder<MobEffect>> active = new HashSet<>();

	public EffectAlarm() {
		super("effect_alarm", "Effect alarm", "Alerts shortly before a potion effect ends, and when you drift out of a beacon's range.",
			Category.UTILITY, false);
	}

	@Override
	public void onDisable() {
		seen.clear();
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) {
			seen.clear();
			return;
		}
		if (mc.player.tickCount % 5 != 0) return;
		active.clear();
		for (MobEffectInstance inst : mc.player.getActiveEffects()) {
			if (inst.isInfiniteDuration()) continue;
			Holder<MobEffect> key = inst.getEffect();
			active.add(key);
			int d = inst.getDuration();
			Seen s = seen.computeIfAbsent(key, k -> new Seen());
			if (d > s.last + 20) { // topped up (drank another, or the beacon refreshed it)
				s.longest = Math.max(d, s.longest);
				s.warned = false;
			}
			s.last = d;
			boolean ambient = inst.isAmbient();
			if (ambient && !beacon.value) continue;
			int threshold = (ambient ? beaconLead.i() : lead.i()) * 20;
			if (!ambient && s.longest < minLen.i() * 20) continue;
			if (!s.warned && d > 0 && d <= threshold) {
				s.warned = true;
				String name = inst.getEffect().value().getDisplayName().getString();
				Toasts.push(mc, ambient ? name + " is fading: you left the beacon?" : name + " ends in " + Fmt.f0(d / 20.0) + "s");
				if (sound.value) AfkMode.ring();
			} else if (d > threshold + 40) {
				s.warned = false;
			}
		}
		seen.keySet().retainAll(active);
	}
}
