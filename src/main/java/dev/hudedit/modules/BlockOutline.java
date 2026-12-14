package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.util.Mth;

/**
 * Colour and thickness of the outline drawn around the block you are looking at. LevelRendererMixin passes the vanilla
 * values through here; with the module off (or the setting on "vanilla") they come back unchanged.
 */
public final class BlockOutline extends Module {
	public static BlockOutline INSTANCE;

	private final Setting.Choice colorMode = add(new Setting.Choice("colormode", "Colour", 1, "Vanilla", "Custom", "Rainbow", "Accent of the menu"));
	private final Setting.Color color = add(new Setting.Color("color", "Custom colour", 0x55FFFF));
	private final Setting.Num opacity = add(new Setting.Num("opacity", "Opacity (%)", 100f, 10f, 100f, 5f));
	private final Setting.Num thickness = add(new Setting.Num("thickness", "Thickness (0 = vanilla)", 3f, 0f, 8f, 0.5f));
	private final Setting.Num rainbowSpeed = add(new Setting.Num("rainbowspeed", "Rainbow speed", 4f, 1f, 10f, 1f));

	public BlockOutline() {
		super("block_outline", "Block outline", "Colour and thickness of the outline around the block you look at.", Category.UTILITY, false);
		INSTANCE = this;
	}

	/** @param vanilla the colour the game wanted to use (ARGB) */
	public static int color(int vanilla) {
		BlockOutline m = INSTANCE;
		if (m == null || !m.enabled || m.colorMode.index == 0) return vanilla;
		int alpha = Math.round(m.opacity.value * 2.55f) & 0xFF;
		int rgb = switch (m.colorMode.index) {
			case 2 -> Mth.hsvToRgb((System.currentTimeMillis() * m.rainbowSpeed.i() / 40 % 360) / 360f, 0.8f, 1f);
			case 3 -> dev.hudedit.core.Theme.accent();
			default -> m.color.rgb;
		};
		return (alpha << 24) | (rgb & 0xFFFFFF);
	}

	public static float width(float vanilla) {
		BlockOutline m = INSTANCE;
		return m == null || !m.enabled || m.thickness.value <= 0f ? vanilla : m.thickness.value;
	}
}
