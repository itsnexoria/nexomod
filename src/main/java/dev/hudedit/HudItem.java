package dev.hudedit;

import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** One movable HUD element: either a vanilla one (wrapped) or a custom text widget. */
public final class HudItem {
	public record Rect(int x, int y, int w, int h) {
		public boolean contains(double px, double py) {
			return px >= x && px < x + w && py >= y && py < y + h;
		}
	}

	@FunctionalInterface
	public interface Bounds {
		Rect get(int screenW, int screenH, Minecraft mc);
	}

	public final String key;
	public final String label;
	public final Identifier vanilla; // null for custom widgets
	public final Bounds bounds;      // default (unmoved) bounds
	public final Supplier<String> text; // null for vanilla elements
	public final boolean defaultVisible;

	private HudItem(String key, String label, Identifier vanilla, Bounds bounds, Supplier<String> text, boolean defaultVisible) {
		this.key = key;
		this.label = label;
		this.vanilla = vanilla;
		this.bounds = bounds;
		this.text = text;
		this.defaultVisible = defaultVisible;
	}

	public static HudItem vanilla(String key, String label, Identifier id, Bounds bounds) {
		return new HudItem(key, label, id, bounds, null, true);
	}

	public static HudItem custom(String key, String label, int x, int y, Supplier<String> text, boolean defaultVisible) {
		Bounds b = (sw, sh, mc) -> {
			String s = mc.player == null ? label : text.get();
			return new Rect(x, y, mc.font.width(s) + 6, 12);
		};
		return new HudItem(key, label, null, b, text, defaultVisible);
	}
}
