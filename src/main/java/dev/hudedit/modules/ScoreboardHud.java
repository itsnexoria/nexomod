package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * Replacement sidebar scoreboard that can cut lines: filter words, links/IPs, empty lines, numbers, title.
 * When enabled the vanilla sidebar is hidden. Manage filters with /sb.
 */
public final class ScoreboardHud extends HudModule {
	private record Line(Component text, String plain, int score) {}

	private static final Pattern LINK = Pattern.compile(
		"(?i)(www\\.|\\.(com|net|org|gg|io|xyz|me|co|club|tv|us|eu)\\b|\\b\\d{1,3}(\\.\\d{1,3}){3}\\b)");
	private static final Pattern LEGACY = Pattern.compile("(?i)§[0-9a-fk-or]");

	private final Setting.Bool hideTitle = add(new Setting.Bool("hideTitle", "Hide title", false));
	private final Setting.Bool numbers = add(new Setting.Bool("numbers", "Show red numbers", false));
	private final Setting.Bool hideEmpty = add(new Setting.Bool("hideEmpty", "Hide empty lines", true));
	private final Setting.Bool hideLinks = add(new Setting.Bool("hideLinks", "Hide links/IPs", true));
	private final Setting.Num maxLines = add(new Setting.Num("maxLines", "Max lines", 15, 1, 15, 1));

	public final List<String> filters = new ArrayList<>();
	private Objective objective;

	public ScoreboardHud() {
		super("sb_custom", "Custom scoreboard", "Replaces the server sidebar so you can cut lines (/nexo sb).",
			Anchor.R, -2, 0, false);
	}

	public static String normalize(String s) {
		return LEGACY.matcher(s).replaceAll("").replaceAll("\\d+", "#").trim().toLowerCase(Locale.ROOT);
	}

	private List<Line> raw(Minecraft mc) {
		List<Line> out = new ArrayList<>();
		objective = null;
		if (mc.level == null || mc.player == null) return out;
		Scoreboard sb = mc.level.getScoreboard();
		PlayerTeam team = sb.getPlayersTeam(mc.player.getScoreboardName());
		if (team != null) {
			DisplaySlot slot = DisplaySlot.teamColorToSlot(team.getColor());
			if (slot != null) objective = sb.getDisplayObjective(slot);
		}
		if (objective == null) objective = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
		if (objective == null) return out;
		Collection<PlayerScoreEntry> scores = sb.listPlayerScores(objective);
		List<PlayerScoreEntry> list = new ArrayList<>();
		for (PlayerScoreEntry e : scores) if (!e.isHidden()) list.add(e);
		list.sort(Comparator.comparingInt(PlayerScoreEntry::value).reversed()
			.thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER));
		for (int i = 0; i < Math.min(15, list.size()); i++) {
			PlayerScoreEntry e = list.get(i);
			Component name = PlayerTeam.formatNameForTeam(sb.getPlayersTeam(e.owner()), e.ownerName());
			out.add(new Line(name, name.getString(), e.value()));
		}
		return out;
	}

	public List<String> rawPlain(Minecraft mc) {
		List<String> l = new ArrayList<>();
		for (Line x : raw(mc)) l.add(x.plain());
		return l;
	}

	public boolean hidden(String plain) {
		if (hideEmpty.value && LEGACY.matcher(plain).replaceAll("").trim().isEmpty()) return true;
		if (hideLinks.value && LINK.matcher(plain).find()) return true;
		String n = normalize(plain);
		for (String f : filters) if (!f.isEmpty() && n.contains(f)) return true;
		return false;
	}

	private List<Line> visible(Minecraft mc) {
		List<Line> out = new ArrayList<>();
		for (Line l : raw(mc)) {
			if (!hidden(l.plain()) && out.size() < maxLines.i()) out.add(l);
		}
		return out;
	}

	private List<Line> visibleOrSample(Minecraft mc) {
		List<Line> v = visible(mc);
		if (objective == null || v.isEmpty()) {
			v = new ArrayList<>();
			v.add(new Line(Component.literal("Sample line"), "Sample line", 3));
			v.add(new Line(Component.literal("Another line"), "Another line", 2));
		}
		return v;
	}

	private Component title(Minecraft mc) {
		return objective != null ? objective.getDisplayName() : Component.literal("Scoreboard");
	}

	@Override
	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || idle() || visible(mc).isEmpty()) return;
		super.render(g);
	}

	@Override
	protected int contentW(Minecraft mc) {
		List<Line> v = visibleOrSample(mc);
		int w = hideTitle.value ? 0 : mc.font.width(title(mc));
		for (Line l : v) {
			int lw = mc.font.width(l.text()) + (numbers.value ? 8 + mc.font.width(String.valueOf(l.score())) : 0);
			w = Math.max(w, lw);
		}
		return w;
	}

	@Override
	protected int contentH(Minecraft mc) {
		return visibleOrSample(mc).size() * 9 + (hideTitle.value ? 0 : 10) - 1;
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		List<Line> v = visibleOrSample(mc);
		int w = contentW(mc);
		int cy = y;
		if (!hideTitle.value) {
			Component t = title(mc);
			g.drawString(mc.font, t, x + (w - mc.font.width(t)) / 2, cy, 0xFFFFFFFF, shadow.value);
			cy += 10;
		}
		for (Line l : v) {
			g.drawString(mc.font, l.text(), x, cy, 0xFFFFFFFF, shadow.value);
			if (numbers.value) {
				String n = String.valueOf(l.score());
				g.drawString(mc.font, n, x + w - mc.font.width(n), cy, 0xFFFF5555, shadow.value);
			}
			cy += 9;
		}
	}

	@Override
	public void load(JsonObject o) {
		super.load(o);
		if (!o.has("filters")) return;
		filters.clear();
		for (var e : o.getAsJsonArray("filters")) filters.add(e.getAsString());
	}

	@Override
	public void save(JsonObject o) {
		super.save(o);
		JsonArray a = new JsonArray();
		for (String s : filters) a.add(s);
		o.add("filters", a);
	}
}
