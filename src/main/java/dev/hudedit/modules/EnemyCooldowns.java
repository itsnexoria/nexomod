package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

/**
 * Enemy cooldown tracker: watches nearby players for ender pearls, golden apples and totem pops and shows
 * timers for them. Detection uses what the server tells every client (thrown pearls, items in use, held items).
 */
public final class EnemyCooldowns extends HudModule {
	private static final class Log {
		String name = "?";
		long pearlAt = -1, gapAt = -1, popAt = -1, eatStart, seen;
		int pops;
		boolean hadTotem, eating;
	}

	private record Seg(String s, int c) {}

	private final Setting.Num range = add(new Setting.Num("range", "Track range (blocks)", 48, 8, 100, 8));
	private final Setting.Num pearlCd = add(new Setting.Num("pearlcd", "Pearl cooldown (s)", 1f, 0.5f, 30f, 0.5f));
	private final Setting.Num window = add(new Setting.Num("window", "Keep events for (s)", 20, 5, 60, 5));
	private final Setting.Num rows = add(new Setting.Num("rows", "Max players shown", 4, 1, 8, 1));
	private final Setting.Bool alerts = add(new Setting.Bool("alerts", "Toast on pearl / pop", false));

	private final Map<UUID, Log> logs = new HashMap<>();
	private final Set<Integer> seenPearls = new HashSet<>();

	public EnemyCooldowns() {
		super("enemy_cd", "Enemy cooldowns", "Pearl, golden apple and totem pop timers for nearby players.", Anchor.TR, 4, 60, false);
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer me = mc.player;
		if (me == null || mc.level == null) {
			logs.clear();
			seenPearls.clear();
			return;
		}
		long now = System.currentTimeMillis();
		double r = range.value;
		for (AbstractClientPlayer p : mc.level.players()) {
			if (p == me || p.distanceTo(me) > r) continue;
			Log l = logs.computeIfAbsent(p.getUUID(), k -> new Log());
			l.name = p.getName().getString();
			l.seen = now;
			boolean eating = p.isUsingItem()
				&& (p.getUseItem().is(Items.GOLDEN_APPLE) || p.getUseItem().is(Items.ENCHANTED_GOLDEN_APPLE));
			if (eating && !l.eating) {
				l.eating = true;
				l.eatStart = now;
			} else if (!eating && l.eating) {
				l.eating = false;
				if (now - l.eatStart > 1200) {
					l.gapAt = now;
					if (alerts.value) Toasts.push(mc, l.name + " ate a golden apple");
				}
			}
			boolean has = p.getMainHandItem().is(Items.TOTEM_OF_UNDYING) || p.getOffhandItem().is(Items.TOTEM_OF_UNDYING);
			if (l.hadTotem && !has) {
				MobEffectInstance rg = p.getEffect(MobEffects.REGENERATION);
				if (rg != null && rg.getAmplifier() >= 1 && rg.getDuration() > 600) {
					l.pops++;
					l.popAt = now;
					if (alerts.value) Toasts.push(mc, l.name + " popped a totem (" + l.pops + ")");
				}
			}
			l.hadTotem = has;
		}
		AABB box = me.getBoundingBox().inflate(r);
		for (Entity e : mc.level.getEntities((Entity) me, box, en -> en.getType() == EntityType.ENDER_PEARL)) {
			if (seenPearls.add(e.getId()) && e instanceof Projectile pr && pr.getOwner() instanceof Player owner && owner != me) {
				Log l = logs.computeIfAbsent(owner.getUUID(), k -> new Log());
				l.name = owner.getName().getString();
				l.pearlAt = now;
				l.seen = now;
				if (alerts.value) Toasts.push(mc, l.name + " threw an ender pearl");
			}
		}
		if (seenPearls.size() > 300) seenPearls.clear();
		logs.values().removeIf(l -> now - l.seen > 60000);
	}

	private List<List<Seg>> build() {
		long now = System.currentTimeMillis();
		long win = (long) (window.value * 1000);
		List<Log> list = new ArrayList<>();
		for (Log l : logs.values()) {
			long last = Math.max(Math.max(l.pearlAt, l.gapAt), l.popAt);
			if (l.eating || (last > 0 && now - last < win)) list.add(l);
		}
		list.sort((a, b) -> Long.compare(Math.max(Math.max(b.pearlAt, b.gapAt), b.popAt), Math.max(Math.max(a.pearlAt, a.gapAt), a.popAt)));
		List<List<Seg>> out = new ArrayList<>();
		for (Log l : list) {
			if (out.size() >= rows.i()) break;
			List<Seg> row = new ArrayList<>();
			row.add(new Seg(l.name + "  ", 0xFFFFFFFF));
			if (l.pearlAt > 0 && now - l.pearlAt < win) {
				float el = (now - l.pearlAt) / 1000f;
				if (el < pearlCd.value) row.add(new Seg("PEARL " + dev.hudedit.core.Fmt.f1(pearlCd.value - el) + "s  ", 0xFFFF5555));
				else row.add(new Seg("pearl ready  ", 0xFF55FF55));
			}
			if (l.eating) {
				row.add(new Seg("EATING GAP " + dev.hudedit.core.Fmt.f1((now - l.eatStart) / 1000f) + "s  ", 0xFFFFAA00));
			} else if (l.gapAt > 0 && now - l.gapAt < win) {
				row.add(new Seg("gap " + dev.hudedit.core.Fmt.f0((now - l.gapAt) / 1000f) + "s ago  ", 0xFFFFFF55));
			}
			if (l.pops > 0) {
				boolean fresh = now - l.popAt < 5000;
				row.add(new Seg((fresh ? "POP! x" : "pops x") + l.pops + "  ", fresh ? 0xFF55FFFF : 0xFF00AAAA));
				if (!l.hadTotem) row.add(new Seg("NO TOTEM", 0xFFFF5555));
			}
			out.add(row);
		}
		return out;
	}

	private List<List<Seg>> demo() {
		List<List<Seg>> out = new ArrayList<>();
		List<Seg> a = new ArrayList<>();
		a.add(new Seg("Steve  ", 0xFFFFFFFF));
		a.add(new Seg("PEARL 0.6s  ", 0xFFFF5555));
		a.add(new Seg("gap 8s ago  ", 0xFFFFFF55));
		out.add(a);
		List<Seg> b = new ArrayList<>();
		b.add(new Seg("Alex  ", 0xFFFFFFFF));
		b.add(new Seg("pops x2  ", 0xFF00AAAA));
		b.add(new Seg("NO TOTEM", 0xFFFF5555));
		out.add(b);
		return out;
	}

	@Override
	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || idle() || build().isEmpty()) return;
		super.render(g);
	}

	private List<List<Seg>> shown() {
		List<List<Seg>> b = build();
		return b.isEmpty() ? demo() : b;
	}

	@Override
	protected int contentW(Minecraft mc) {
		int w = 100;
		for (List<Seg> row : shown()) {
			int rw = 0;
			for (Seg s : row) rw += mc.font.width(s.s());
			w = Math.max(w, rw);
		}
		return w;
	}

	@Override
	protected int contentH(Minecraft mc) {
		return Math.max(1, shown().size()) * 10;
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		int a = Math.max(5, Math.round(255 * alpha));
		int yy = y;
		for (List<Seg> row : shown()) {
			int xx = x;
			for (Seg s : row) {
				g.drawString(mc.font, s.s(), xx, yy, (a << 24) | (s.c() & 0xFFFFFF), true);
				xx += mc.font.width(s.s());
			}
			yy += 10;
		}
	}
}
