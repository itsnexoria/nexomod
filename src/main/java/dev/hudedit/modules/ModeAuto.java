package dev.hudedit.modules;

import dev.hudedit.core.AtomicIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.hudedit.core.Module;
import dev.hudedit.core.Modes;
import dev.hudedit.core.Modules;
import dev.hudedit.core.Setting;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Switches the HUD mode (Normal / PvP / Grind) by itself when something changes: you join a server that has a rule
 * (/nexo mode server pvp), you change dimension, or you switch to a weapon or a tool. It only reacts to changes, so you
 * can still pick a mode by hand and it stays until the next change.
 */
public final class ModeAuto extends Module {
	private static final String[] OPTS = {"Keep", "Normal", "PvP", "Grind"};
	private static final Map<String, Integer> SERVER = new LinkedHashMap<>();
	private static boolean loaded;

	private final Setting.Bool held = add(new Setting.Bool("held", "By held item (weapon = PvP, tool = Grind)", true));
	private final Setting.Choice over = add(new Setting.Choice("over", "Overworld", 0, OPTS));
	private final Setting.Choice nether = add(new Setting.Choice("nether", "Nether", 0, OPTS));
	private final Setting.Choice end = add(new Setting.Choice("end", "The End", 0, OPTS));

	private String lastServer;
	private int lastDim = -1, lastCat = -2;

	public ModeAuto() {
		super("mode_auto", "Mode auto-switch", "Changes the HUD mode by server, dimension or held item.", Category.UTILITY, false);
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("nexo_modeauto.json");
	}

	private static void ensureLoaded() {
		if (loaded) return;
		loaded = true;
		try {
			if (!Files.exists(file())) return;
			JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
			for (var e : o.entrySet()) SERVER.put(e.getKey(), e.getValue().getAsInt());
		} catch (Throwable t) {
			dev.hudedit.core.Log.warn("mode rules: " + t);
		}
	}

	/** Re-reads the rules file (after an import). */
	public static void reloadFromDisk() {
		loaded = false;
		SERVER.clear();
		ensureLoaded();
	}

	/** mode 0..2, or -1 to remove the rule for this server. */
	public static void setServer(String key, int mode) {
		ensureLoaded();
		if (mode < 0) SERVER.remove(key); else SERVER.put(key, mode);
		try {
			JsonObject o = new JsonObject();
			for (var e : SERVER.entrySet()) o.addProperty(e.getKey(), e.getValue());
			AtomicIO.writeString(file(), o.toString());
		} catch (Throwable t) {
			dev.hudedit.core.Log.warn("mode rules save: " + t);
		}
	}

	private static int category(ItemStack st) {
		if (st.isEmpty()) return -1;
		if (st.is(ItemTags.SWORDS) || st.getItem() == Items.MACE || st.getItem() == Items.BOW || st.getItem() == Items.CROSSBOW
			|| st.getItem() == Items.TRIDENT) return Modes.PVP;
		if (st.is(ItemTags.PICKAXES) || st.is(ItemTags.AXES) || st.is(ItemTags.SHOVELS) || st.is(ItemTags.HOES)
			|| st.getItem() == Items.SHEARS) return Modes.GRIND;
		return -1;
	}

	private int dimRule(int dim) {
		int idx = dim == 0 ? over.index : dim == 1 ? nether.index : dim == 2 ? end.index : 0;
		return idx - 1;
	}

	@Override
	public void onEnable() {
		lastServer = null;
		lastDim = -1;
		lastCat = -2;
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null) {
			lastServer = null;
			lastDim = -1;
			lastCat = -2;
			return;
		}
		ensureLoaded();
		String server = Modules.serverKey(mc);
		int dim = Navigator.dimOf(mc);
		int cat = held.value ? category(p.getMainHandItem()) : -1;
		boolean joined = !server.equals(lastServer), dimChanged = dim != lastDim, catChanged = cat != lastCat;
		if (!joined && !dimChanged && !catChanged) return;
		int target = -1;
		if (catChanged && cat >= 0 && !joined && !dimChanged) {
			target = cat;
		} else {
			Integer sv = SERVER.get(server);
			if (joined && sv != null) target = sv;
			else if (joined || dimChanged) target = dimRule(dim);
			if (target < 0 && catChanged && cat >= 0) target = cat;
		}
		lastServer = server;
		lastDim = dim;
		lastCat = cat;
		if (target >= 0) Modes.set(mc, target);
	}
}
