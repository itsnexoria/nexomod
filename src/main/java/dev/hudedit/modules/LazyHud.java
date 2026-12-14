package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;

/** Text widgets recompute their lines at most this often instead of every frame. Saves CPU on low-end PCs. */
public final class LazyHud extends Module {
	public static LazyHud INSTANCE;
	/** Bumped once per rendered frame; widgets reuse their lines within one frame. */
	public static int frame;

	private final Setting.Num interval = add(new Setting.Num("interval", "Refresh every (ms)", 200, 50, 1000, 50));

	public LazyHud() {
		super("lazy_hud", "Lazy HUD updates", "Text widgets refresh a few times a second instead of every frame.", Category.UTILITY, false);
		INSTANCE = this;
	}

	public static long intervalMs() {
		LazyHud l = INSTANCE;
		return l != null && l.enabled ? (long) l.interval.value : 0L;
	}
}
