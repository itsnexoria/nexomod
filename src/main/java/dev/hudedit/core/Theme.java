package dev.hudedit.core;

import com.google.gson.JsonObject;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** Menu look and feel, saved with the main config. */
public final class Theme {
	public static final int[] ACCENTS = {
		0xFF55AAFF, 0xFF55FF55, 0xFFFF5555, 0xFFFFAA00, 0xFFAA55FF, 0xFFFF55FF, 0xFF55FFFF, 0xFFFFFFFF, 0xFFFF3030
	};
	public static final String[] NAMES = {"Dark", "Midnight", "Light", "Crimson", "Forest", "Glass", "Nexo", "Frosted"};
	// head, body, row, rowHover, headText, textOn, textOff, text, dim
	private static final int[][] T = {
		{0xE0202020, 0xB0101010, 0x30000000, 0x60FFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF999999, 0xFFDDDDDD, 0x66000000},
		{0xE0101838, 0xC00A1022, 0x30203060, 0x604060FF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF8899BB, 0xFFCCDDFF, 0x77000010},
		{0xF0DADADA, 0xD8F2F2F2, 0x30000000, 0x50000000, 0xFF111111, 0xFF111111, 0xFF777777, 0xFF222222, 0x44FFFFFF},
		{0xE0380A0A, 0xC0200505, 0x30601010, 0x60FF4040, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFAA8888, 0xFFFFDDDD, 0x66100000},
		{0xE0103018, 0xC0081808, 0x30206020, 0x6040FF60, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF88AA88, 0xFFDDFFDD, 0x66001000},
		{0x70FFFFFF, 0x40FFFFFF, 0x20FFFFFF, 0x50FFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFCCCCCC, 0xFFFFFFFF, 0x33000000},
		// Nexo: dark stone with a red glow, like the logo
		{0xF01C1618, 0xE8131011, 0x2CFFFFFF, 0x50FF3030, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF9A9094, 0xFFEDE6E7, 0x99000000},
		// Frosted: smoky blue-grey glass over a blurred game, light rims (see Draw.glass); readable on bright scenes too
		{0x7A2A3648, 0x6A1A2230, 0x1EFFFFFF, 0x40FFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFB9C4D4, 0xFFF1F5FA, 0x14FFFFFF},
	};
	public static final int FROSTED = 7;
	public static int style = FROSTED;
	public static boolean frosted() { return style == FROSTED; }
	private static int scaled(int argb) {
		float glass = dev.hudedit.modules.ThemeTuning.glass();
		if (style != FROSTED || glass == 1f) return argb;
		int al = Math.min(255, Math.round((argb >>> 24) * glass));
		return (al << 24) | (argb & 0xFFFFFF);
	}

	public static int head() { return scaled(T[style][0]); }
	public static int body() { return scaled(T[style][1]); }
	public static int row() { return T[style][2]; }
	public static int rowHover() { return T[style][3]; }
	public static int headText() { return T[style][4]; }
	public static int textOn() { return T[style][5]; }
	public static int textOff() { return T[style][6]; }
	public static int text() { return T[style][7]; }
	public static int dim() { return T[style][8]; }

	public static int accentIndex = 8;
	public static boolean animations = true;
	public static boolean sounds = true;

	public static int accent() {
		return ACCENTS[accentIndex];
	}

	public static void play(float pitch) {
		if (!sounds) return;
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch));
	}

	public static void load(JsonObject o) {
		if (o.has("accent")) accentIndex = Math.floorMod(o.get("accent").getAsInt(), ACCENTS.length);
		if (o.has("animations")) animations = o.get("animations").getAsBoolean();
		if (o.has("sounds")) sounds = o.get("sounds").getAsBoolean();
		if (o.has("style")) style = Math.floorMod(o.get("style").getAsInt(), NAMES.length);
	}

	public static void save(JsonObject o) {
		o.addProperty("accent", accentIndex);
		o.addProperty("animations", animations);
		o.addProperty("sounds", sounds);
		o.addProperty("style", style);
	}

	private Theme() {}
}
