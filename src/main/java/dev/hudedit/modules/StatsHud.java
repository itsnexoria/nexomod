package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public final class StatsHud extends HudModule {
	private final Setting.Bool kills = add(new Setting.Bool("kills", "Kills", true));
	private final Setting.Bool deaths = add(new Setting.Bool("deaths", "Deaths", true));
	private final Setting.Bool kdr = add(new Setting.Bool("kdr", "K/D ratio", true));
	private final Setting.Bool streak = add(new Setting.Bool("streak", "Kill streak", true));
	private final Setting.Bool pops = add(new Setting.Bool("pops", "Totem pops", false));
	private final Setting.Bool reset = add(new Setting.Bool("reset", "Reset stats (click)", false));

	public StatsHud() {
		super("stats", "Session stats", "Kills, deaths, streak and totem pops this session.",
			Anchor.TL, 4, 162, false);
	}

	private List<String> lines() {
		List<String> l = new ArrayList<>();
		if (kills.value) l.add("Kills: " + StatsTracker.kills);
		if (deaths.value) l.add("Deaths: " + StatsTracker.deaths);
		if (kdr.value) l.add("K/D: " + dev.hudedit.core.Fmt.f2(StatsTracker.deaths == 0 ? StatsTracker.kills : StatsTracker.kills / (double) StatsTracker.deaths));
		if (streak.value) l.add("Streak: " + StatsTracker.streak + " (best " + StatsTracker.best + ")");
		if (pops.value) l.add("Pops: " + StatsTracker.pops);
		if (l.isEmpty()) l.add("Stats");
		return l;
	}

	@Override
	public void tick() {
		if (reset.value) {
			StatsTracker.reset();
			reset.value = false;
		}
	}

	@Override
	protected int contentW(Minecraft mc) {
		int w = 0;
		for (String s : lines()) w = Math.max(w, mc.font.width(s));
		return w;
	}

	@Override
	protected int contentH(Minecraft mc) {
		return lines().size() * 10 - 1;
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		int i = 0;
		for (String s : lines()) text(g, mc, s, x, y + 10 * i++);
	}
}
