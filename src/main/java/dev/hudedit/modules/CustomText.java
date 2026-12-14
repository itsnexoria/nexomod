package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonObject;

import dev.hudedit.core.TextHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** User-defined text widgets: "FPS: {fps} | {x} {y} {z}". Edit with /widget set <1-4> <text>; use \n for a new line. */
public final class CustomText extends TextHud {
	public static final int COUNT = 4;
	public static final String[] TPL = {"FPS: {fps}", "{x} {y} {z}  {dir}", "", ""};
	public static final String HELP = "{fps} {x} {y} {z} {dir} {health} {food} {ping} {speed} {biome} {dim} {item} {dur} {time} {kills} {deaths}";

	private final int n;

	public CustomText(int n) {
		super("custom_" + n, "Custom text " + n, "Your own text with placeholders (/nexo widget set " + n + " <text>).",
			Anchor.TL, 4, 90 + 12 * n, n == 1, "Custom text " + n, mc -> lines(n, mc));
		this.n = n;
	}

	private static List<String> lines(int n, Minecraft mc) {
		String t = TPL[n - 1];
		if (t == null || t.isBlank()) return List.of("(empty: /nexo widget set " + n + " <text>)");
		List<String> out = new ArrayList<>();
		for (String line : t.split("\\\\n")) out.add(fill(line, mc));
		return out;
	}

	public static String fill(String s, Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || s.indexOf('{') < 0) return s;
		Vec3 v = p.getDeltaMovement();
		PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(p.getUUID());
		ItemStack st = p.getMainHandItem();
		int dur = st.isDamageableItem() ? st.getMaxDamage() - st.getDamageValue() : 0;
		String[] dirs = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
		int di = Math.floorMod(Math.round(p.getYRot() / 45f), 8);
		String[][] map = {
			{"{fps}", String.valueOf(mc.getFps())},
			{"{x}", String.valueOf((int) Math.floor(p.getX()))},
			{"{y}", String.valueOf((int) Math.floor(p.getY()))},
			{"{z}", String.valueOf((int) Math.floor(p.getZ()))},
			{"{dir}", dirs[di]},
			{"{health}", String.valueOf(Math.round(p.getHealth()))},
			{"{food}", String.valueOf(p.getFoodData().getFoodLevel())},
			{"{ping}", info == null ? "-" : String.valueOf(info.getLatency())},
			{"{speed}", dev.hudedit.core.Fmt.f1(Math.hypot(v.x, v.z) * 20)},
			{"{biome}", mc.level == null ? "-" : mc.level.getBiome(p.blockPosition()).unwrapKey()
				.map(k -> k.identifier().getPath().replace('_', ' ')).orElse("-")},
			{"{dim}", mc.level == null ? "-" : mc.level.dimension().identifier().getPath()},
			{"{item}", st.isEmpty() ? "-" : st.getHoverName().getString()},
			{"{dur}", String.valueOf(dur)},
			{"{time}", java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))},
			{"{kills}", String.valueOf(StatsTracker.kills)},
			{"{deaths}", String.valueOf(StatsTracker.deaths)},
		};
		for (String[] m : map) s = s.replace(m[0], m[1]);
		return s;
	}

	@Override
	public void load(JsonObject o) {
		super.load(o);
		if (o.has("template")) TPL[n - 1] = o.get("template").getAsString();
	}

	@Override
	public void save(JsonObject o) {
		super.save(o);
		o.addProperty("template", TPL[n - 1]);
	}
}
