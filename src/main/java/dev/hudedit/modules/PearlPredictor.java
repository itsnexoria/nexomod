package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Pearl landing predictor: simulates every ender pearl in flight (yours and other players') with the same physics
 * the game uses and shows where and when it lands, plus a warning if an enemy pearl lands close to you.
 */
public final class PearlPredictor extends HudModule {
	private static final class Pred {
		int id, ticks;
		String owner;
		boolean mine;
		double x, y, z;
	}

	private record Line(String s, int c) {}

	private static final String[] CARD = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

	private final Setting.Num range = add(new Setting.Num("range", "Track range (blocks)", 64, 16, 128, 16));
	private final Setting.Bool mine = add(new Setting.Bool("mine", "Show my own pearls", true));
	private final Setting.Num danger = add(new Setting.Num("danger", "Danger radius (blocks)", 8, 4, 24, 2));
	private final Setting.Bool warn = add(new Setting.Bool("warn", "Alert when an enemy pearl lands near me", true));
	private final Setting.Bool track = add(new Setting.Bool("track", "Point coords tracker at enemy pearls", false));

	private final List<Pred> preds = new ArrayList<>();
	private final Set<Integer> warned = new HashSet<>();
	private int lastTracked = -1;

	public PearlPredictor() {
		super("pearl_predictor", "Pearl landing predictor", "Where and when ender pearls in flight will land.", Anchor.C, 0, -60, false);
	}

	private Pred simulate(Minecraft mc, Entity e) {
		Vec3 pos = e.position(), vel = e.getDeltaMovement();
		if (vel.lengthSqr() < 1.0E-6) return null;
		for (int t = 1; t <= 200; t++) {
			Vec3 next = pos.add(vel);
			BlockHitResult hit = mc.level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
			if (hit.getType() != HitResult.Type.MISS) {
				Vec3 l = hit.getLocation();
				Pred p = new Pred();
				p.ticks = t;
				p.x = l.x;
				p.y = l.y;
				p.z = l.z;
				return p;
			}
			pos = next;
			vel = new Vec3(vel.x * 0.99, vel.y * 0.99 - 0.03, vel.z * 0.99);
			if (pos.y < -80) {
				Pred p = new Pred();
				p.ticks = t;
				p.x = pos.x;
				p.y = pos.y;
				p.z = pos.z;
				return p;
			}
		}
		return null;
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer me = mc.player;
		if (me == null || mc.level == null) {
			preds.clear();
			warned.clear();
			return;
		}
		List<Pred> out = new ArrayList<>();
		Set<Integer> ids = new HashSet<>();
		AABB box = me.getBoundingBox().inflate(range.value);
		for (Entity e : mc.level.getEntities((Entity) me, box, en -> en.getType() == EntityType.ENDER_PEARL)) {
			if (out.size() >= 4) break;
			Entity owner = e instanceof Projectile pr ? pr.getOwner() : null;
			boolean isMine = owner == me;
			if (isMine && !mine.value) continue;
			Pred p = simulate(mc, e);
			if (p == null) continue;
			p.id = e.getId();
			p.mine = isMine;
			p.owner = owner != null ? owner.getName().getString() : "Unknown";
			out.add(p);
			ids.add(p.id);
			if (!isMine) enemyPearl(mc, me, p);
		}
		preds.clear();
		preds.addAll(out);
		warned.retainAll(ids);
	}

	private void enemyPearl(Minecraft mc, LocalPlayer me, Pred p) {
		double d = Math.hypot(p.x - me.getX(), p.z - me.getZ());
		if (warn.value && d <= danger.value && warned.add(p.id)) {
			Toasts.push(mc, p.owner + "'s pearl lands " + Math.round(d) + " m from you in "
				+ dev.hudedit.core.Fmt.f1(p.ticks / 20.0) + "s");
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS, 1.0f));
		}
		if (track.value && p.id != lastTracked) {
			lastTracked = p.id;
			Navigator.set(mc, p.x, p.y, p.z, Navigator.dimOf(mc), p.owner + " pearl");
		}
	}

	private List<Line> lines(Minecraft mc, boolean demo) {
		List<Line> out = new ArrayList<>();
		if (demo) {
			out.add(new Line("Steve's pearl lands in 1.8s  24 m NE (ahead)", 0xFFFF5555));
			out.add(new Line("My pearl lands in 0.9s  12 m N (ahead)", 0xFF55FFFF));
			return out;
		}
		LocalPlayer me = mc.player;
		if (me == null) return out;
		float yaw = Freelook.active ? Freelook.yaw : me.getYRot();
		for (Pred p : preds) {
			double dx = p.x - me.getX(), dz = p.z - me.getZ();
			double dist = Math.hypot(dx, dz);
			float yawT = (float) Math.toDegrees(Math.atan2(-dx, dz));
			String card = CARD[Math.floorMod(Math.round(Mth.wrapDegrees(yawT) / 45f), 8)];
			float rel = Mth.wrapDegrees(yawT - yaw);
			String where = Math.abs(rel) < 45 ? "ahead" : Math.abs(rel) > 135 ? "behind" : rel > 0 ? "right" : "left";
			String name = p.mine ? "My pearl" : p.owner + "'s pearl";
			String s = name + " lands in " + dev.hudedit.core.Fmt.f1(p.ticks / 20.0) + "s  " + Math.round(dist) + " m " + card + " (" + where + ")";
			int col = p.mine ? 0xFF55FFFF : dist <= danger.value ? 0xFFFF5555 : 0xFFFFFF55;
			out.add(new Line(s, col));
		}
		return out;
	}

	@Override
	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || idle() || preds.isEmpty()) return;
		super.render(g);
	}

	private List<Line> shown(Minecraft mc) {
		List<Line> l = lines(mc, false);
		return l.isEmpty() ? lines(mc, true) : l;
	}

	@Override
	protected int contentW(Minecraft mc) {
		int w = 100;
		for (Line l : shown(mc)) w = Math.max(w, mc.font.width(l.s()));
		return w;
	}

	@Override
	protected int contentH(Minecraft mc) {
		return Math.max(1, shown(mc).size()) * 10;
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		int a = Math.max(5, Math.round(255 * alpha));
		int yy = y;
		for (Line l : shown(mc)) {
			g.drawString(mc.font, l.s(), x, yy, (a << 24) | (l.c() & 0xFFFFFF), true);
			yy += 10;
		}
	}
}
