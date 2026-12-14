package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Shield and axe indicator: your own shield (ready / disabled + time left), whether your target is blocking,
 * an estimated "shield down" timer after you axe a blocking target, and a warning when the target holds an axe.
 * The target's shield timer is an estimate: the game does not tell other players' cooldowns to your client.
 */
public final class ShieldHud extends HudModule {
	private record Line(String s, int c) {}

	private static final Map<Integer, Long> DOWN = new HashMap<>();
	private static ShieldHud INSTANCE;

	private final Setting.Num disable = add(new Setting.Num("disable", "Axe disable time (s)", 5f, 1f, 10f, 0.5f));
	private final Setting.Bool alert = add(new Setting.Bool("alert", "Alert when your shield is disabled", true));
	private final Setting.Bool axeWarn = add(new Setting.Bool("axewarn", "Warn when target holds an axe", true));
	private final Setting.Bool blocking = add(new Setting.Bool("blocking", "Show when target is blocking", true));

	private boolean ownWasDown;

	public ShieldHud() {
		super("shield_hud", "Shield & axe", "Your shield status, target blocking / shield-down estimate and axe warning.", Anchor.C, 0, 52, false);
		INSTANCE = this;
	}

	public static void clear() {
		DOWN.clear();
	}

	public static void init() {
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			Minecraft mc = Minecraft.getInstance();
			ShieldHud h = INSTANCE;
			if (h != null && h.enabled && player == mc.player && entity instanceof LivingEntity le
				&& player.getMainHandItem().is(ItemTags.AXES) && le.isBlocking()) {
				DOWN.put(le.getId(), System.currentTimeMillis() + (long) (h.disable.value * 1000));
			}
			return InteractionResult.PASS;
		});
	}

	private static ItemStack findShield(LocalPlayer p) {
		if (p.getOffhandItem().is(Items.SHIELD)) return p.getOffhandItem();
		if (p.getMainHandItem().is(Items.SHIELD)) return p.getMainHandItem();
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(Items.SHIELD)) return s;
		}
		return ItemStack.EMPTY;
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null) return;
		ItemStack sh = findShield(p);
		boolean down = !sh.isEmpty() && p.getCooldowns().isOnCooldown(sh);
		if (down && !ownWasDown && alert.value) {
			Toasts.push(mc, "Your shield was disabled!");
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS, 1.0f));
		}
		ownWasDown = down;
		long now = System.currentTimeMillis();
		DOWN.values().removeIf(t -> t < now);
	}

	private LivingEntity target(Minecraft mc) {
		if (mc.crosshairPickEntity instanceof LivingEntity le && le.isAlive()) return le;
		if (Combat.lastTarget instanceof LivingEntity le && le.isAlive() && mc.player != null && le.distanceTo(mc.player) < 8f
			&& Combat.inCombat()) return le;
		return null;
	}

	private List<Line> lines(Minecraft mc, boolean demo) {
		List<Line> out = new ArrayList<>();
		if (demo) {
			out.add(new Line("Your shield: DISABLED 3.2s", 0xFFFF5555));
			out.add(new Line("Target: SHIELD DOWN ~2.8s", 0xFF55FF55));
			out.add(new Line("Target holds AXE", 0xFFFF5555));
			return out;
		}
		LocalPlayer p = mc.player;
		if (p == null) return out;
		ItemStack sh = findShield(p);
		if (!sh.isEmpty()) {
			if (p.getCooldowns().isOnCooldown(sh)) {
				float left = p.getCooldowns().getCooldownPercent(sh, 0f) * disable.value;
				out.add(new Line("Your shield: DISABLED " + dev.hudedit.core.Fmt.f1(left) + "s", 0xFFFF5555));
			} else {
				out.add(new Line("Your shield: ready", 0xFF55FF55));
			}
		}
		LivingEntity t = target(mc);
		if (t != null) {
			Long until = DOWN.get(t.getId());
			long now = System.currentTimeMillis();
			if (until != null && until > now) {
				out.add(new Line("Target: SHIELD DOWN ~" + dev.hudedit.core.Fmt.f1((until - now) / 1000f) + "s", 0xFF55FF55));
			} else if (blocking.value && t.isBlocking()) {
				out.add(new Line("Target: BLOCKING", 0xFFFFAA00));
			}
			if (axeWarn.value && t.getMainHandItem().is(ItemTags.AXES)) {
				out.add(new Line(sh.isEmpty() ? "Target holds AXE" : "Target holds AXE (can disable your shield)", 0xFFFF5555));
			}
		}
		return out;
	}

	@Override
	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || idle() || lines(mc, false).isEmpty()) return;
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
