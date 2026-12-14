package dev.hudedit.modules;

import java.util.Arrays;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.Module;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** 8 macro slots, each bindable in Controls. Set text with /macro set <1-8> <text>. Text starting with / runs a command. */
public final class Macros extends Module {
	public static final int N = 8;
	public final String[] texts = new String[N];
	private final KeyMapping[] keys = new KeyMapping[N];

	public Macros() {
		super("macros", "Macros", "Keybinds that send chat or commands. Use /nexo macro set <1-8> <text>.",
			Category.UTILITY, true);
		Arrays.fill(texts, "");
	}

	@Override
	public void registerKeys(KeyMapping.Category c) {
		for (int i = 0; i < N; i++) {
			keys[i] = KeyBindingHelper.registerKeyBinding(
				new KeyMapping("key.hudedit.macro." + (i + 1), InputConstants.Type.KEYSYM, -1, c));
		}
	}

	@Override
	public void onEnable() {
		for (KeyMapping k : keys) while (k != null && k.consumeClick()) { /* drop presses made while off */ }
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		for (int i = 0; i < N; i++) {
			if (keys[i] == null) continue;
			while (keys[i].consumeClick()) run(mc, i);
		}
	}

	private void run(Minecraft mc, int i) {
		String t = texts[i];
		if (t == null) return;
		if (t.length() > 256) t = t.substring(0, 256); // longer chat lines get you kicked
		if (t.isEmpty() || mc.screen != null || mc.getConnection() == null) return;
		if (t.startsWith("/")) mc.getConnection().sendCommand(t.substring(1));
		else mc.getConnection().sendChat(t);
	}

	@Override
	public void load(JsonObject o) {
		super.load(o);
		for (int i = 0; i < N; i++) {
			if (o.has("macro" + (i + 1))) texts[i] = o.get("macro" + (i + 1)).getAsString();
		}
	}

	@Override
	public void save(JsonObject o) {
		super.save(o);
		for (int i = 0; i < N; i++) o.addProperty("macro" + (i + 1), texts[i]);
	}
}
