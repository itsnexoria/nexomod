package dev.hudedit.modules;

import java.util.function.Supplier;

import dev.hudedit.core.Module;
import dev.hudedit.core.OptionBackup;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;

/** Reduces motion/visual noise using vanilla accessibility options (restored when turned off). */
public final class VisualTweaks extends Module {
	private static final class Tweak {
		final String name;
		final Supplier<OptionInstance<Double>> opt;
		boolean applied;
		double saved;

		Tweak(String name, Supplier<OptionInstance<Double>> opt) {
			this.name = name;
			this.opt = opt;
		}

		void update(boolean on) {
			OptionInstance<Double> o = opt.get();
			if (on) {
				if (!applied) {
					saved = o.get();
					applied = true;
					OptionBackup.put("vt:" + name, saved);
				}
				if (o.get() != 0.0) o.set(0.0);
			} else if (applied) {
				applied = false;
				o.set(saved);
				OptionBackup.drop("vt:" + name);
			}
		}
	}

	private final Setting.Bool hurt = add(new Setting.Bool("hurt", "No hurt camera shake", true));
	private final Setting.Bool distortion = add(new Setting.Bool("distortion", "No nausea/portal wobble", true));
	private final Setting.Bool fovFx = add(new Setting.Bool("fovfx", "No sprint/speed FOV change", false));
	private final Setting.Bool weather = add(new Setting.Bool("weather", "Clear weather (visual only)", false));

	private final Tweak hurtT = new Tweak("damageTiltStrength", () -> Minecraft.getInstance().options.damageTiltStrength());
	private final Tweak distT = new Tweak("screenEffectScale", () -> Minecraft.getInstance().options.screenEffectScale());
	private final Tweak fovT = new Tweak("fovEffectScale", () -> Minecraft.getInstance().options.fovEffectScale());

	public VisualTweaks() {
		super("visual_tweaks", "Visual tweaks", "Less screen shake, wobble and FOV changes; optional clear weather.",
			Category.UTILITY, false);
	}

	@Override
	public void tick() {
		hurtT.update(hurt.value);
		distT.update(distortion.value);
		fovT.update(fovFx.value);
		Minecraft mc = Minecraft.getInstance();
		if (weather.value && mc.level != null) {
			mc.level.setRainLevel(0f);
			mc.level.setThunderLevel(0f);
		}
	}

	@Override
	public void onDisable() {
		hurtT.update(false);
		distT.update(false);
		fovT.update(false);
	}
}
