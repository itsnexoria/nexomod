package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.Draw;
import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Target the crosshair is on (or last hit): name, ping, health bar, armor, effects, last damage and held items. */
public final class EnemyHud extends HudModule {
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
		EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};

	private final Setting.Bool gear = add(new Setting.Bool("gear", "Show armor & items", true));
	private final Setting.Bool ping = add(new Setting.Bool("ping", "Show ping", true));
	private final Setting.Bool distance = add(new Setting.Bool("distance", "Show distance", true));
	private final Setting.Choice hold = add(new Setting.Choice("hold", "Keep after look away", 1,
		"Off", "3 s", "6 s"));
	private final Setting.Bool armorVal = add(new Setting.Bool("armorval", "Armor points + blocking", true));
	private final Setting.Bool flash = add(new Setting.Bool("flash", "Flash the health bar when your target is hit", true));
	private final Setting.Bool dmg = add(new Setting.Bool("dmg", "Last damage + hit count", true));
	private final Setting.Bool effects = add(new Setting.Bool("effects", "Potion effects", true));
	private final Setting.Num maxFx = add(new Setting.Num("maxfx", "Max effects shown", 3, 1, 6, 1));

	private LivingEntity target, prevTarget;
	private long seen;
	private int lastSerial = -1, hitSeen = -1, hits;
	private float lastHp = -1f, lastDamage;
	private long lastDamageAt;

	public EnemyHud() {
		super("enemy", "Enemy info", "Armor, held item, health, effects and ping of your target.", Anchor.C, 90, 0, false);
	}

	private LivingEntity current(Minecraft mc) {
		if (mc.crosshairPickEntity instanceof LivingEntity le && le.isAlive()) {
			target = le;
			seen = System.currentTimeMillis();
		} else if (Combat.lastTarget instanceof LivingEntity le && le.isAlive()
			&& (target == null || Combat.hitSerial != lastSerial)) {
			target = le;
			lastSerial = Combat.hitSerial;
			seen = System.currentTimeMillis();
		}
		long keep = hold.index * 3000L;
		if (target != null && (!target.isAlive() || target.isRemoved() || System.currentTimeMillis() - seen > keep)) {
			if (!(mc.crosshairPickEntity == target)) target = null;
		}
		if (target != prevTarget) {
			prevTarget = target;
			hits = 0;
			lastHp = -1f;
			lastDamage = 0f;
			hitSeen = Combat.hitSerial;
		}
		if (target != null) {
			if (Combat.hitSerial != hitSeen) {
				hitSeen = Combat.hitSerial;
				if (Combat.lastTarget == target) hits++;
			}
			float hp = target.getHealth() + target.getAbsorptionAmount();
			if (lastHp >= 0f && lastHp - hp > 0.05f) {
				lastDamage = lastHp - hp;
				lastDamageAt = System.currentTimeMillis();
			}
			lastHp = hp;
		}
		return target;
	}

	@Override
	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || idle()) return;
		if (current(mc) == null) return;
		super.render(g);
	}

	private List<String> info(LivingEntity e) {
		List<String> out = new ArrayList<>();
		boolean demo = e == null;
		if (armorVal.value) {
			String s = "Armor " + (demo ? 20 : e.getArmorValue());
			if (!demo && e.isBlocking()) s += "  BLOCKING";
			out.add(s);
		}
		if (dmg.value && (demo || (lastDamage > 0f && System.currentTimeMillis() - lastDamageAt < 3000))) {
			out.add(demo ? "Last hit: -6.0 (3 hits)"
				: "Last hit: -" + dev.hudedit.core.Fmt.f1(lastDamage) + " (" + hits + " hits)");
		}
		if (effects.value && !demo) {
			int n = 0;
			for (MobEffectInstance inst : e.getActiveEffects()) {
				if (n++ >= maxFx.i()) break;
				String nm = inst.getEffect().value().getDisplayName().getString();
				int amp = inst.getAmplifier();
				String t = inst.getDuration() < 0 ? "inf" : Draw.time(inst.getDuration());
				out.add(nm + (amp > 0 ? " " + (amp + 1) : "") + " " + t);
			}
		}
		return out;
	}

	@Override
	protected int contentW(Minecraft mc) {
		int w = gear.value ? 6 * 17 + 8 : 110;
		for (String s : info(target)) w = Math.max(w, mc.font.width(s));
		return w;
	}

	@Override
	protected int contentH(Minecraft mc) {
		return 10 + 9 + info(target).size() * 10 + (gear.value ? 18 : 0);
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		LivingEntity e = target;
		boolean demo = e == null;
		int w = contentW(mc);
		String name = demo ? "Enemy" : e.getName().getString();
		String extra = "";
		if (ping.value && e instanceof Player p && mc.getConnection() != null) {
			var info = mc.getConnection().getPlayerInfo(p.getUUID());
			if (info != null) extra += info.getLatency() + "ms ";
		}
		if (distance.value && e != null) {
			extra += dev.hudedit.core.Fmt.f1(mc.player.distanceTo(e)) + "m";
		}
		text(g, mc, name, x, y);
		if (!extra.isEmpty()) text(g, mc, extra, x + w - mc.font.width(extra), y);
		float hp = demo ? 20f : e.getHealth() + e.getAbsorptionAmount(), max = demo ? 20f : e.getMaxHealth();
		int by = y + 11, bw = w;
		float f = Math.max(0f, Math.min(1f, hp / Math.max(1f, max)));
		int col = f > 0.5f ? 0xFF55FF55 : f > 0.25f ? 0xFFFFFF55 : 0xFFFF5555;
		int a = Math.round(255 * alpha);
		g.fill(x, by, x + bw, by + 6, ((a * 0x55 / 255) << 24));
		long since = System.currentTimeMillis() - lastDamageAt;
		float fl = flash.value && !demo && lastDamage > 0f && since < 350 ? 1f - since / 350f : 0f;
		if (fl > 0f) { // red "ghost" of the health that was just lost, fading out
			float before = Math.max(f, Math.min(1f, (hp + lastDamage) / Math.max(1f, max)));
			int ga = Math.round(a * fl);
			g.fill(x + Math.round(bw * f), by, x + Math.round(bw * before), by + 6, (ga << 24) | 0xFF3030);
			int r = ((col >> 16) & 255) + Math.round((255 - ((col >> 16) & 255)) * fl * 0.7f);
			int gg = ((col >> 8) & 255) + Math.round((255 - ((col >> 8) & 255)) * fl * 0.7f);
			int bb = (col & 255) + Math.round((255 - (col & 255)) * fl * 0.7f);
			col = 0xFF000000 | (r << 16) | (gg << 8) | bb;
		}
		g.fill(x, by, x + Math.round(bw * f), by + 6, (a << 24) | (col & 0xFFFFFF));
		String t = dev.hudedit.core.Fmt.f1(hp);
		g.drawString(mc.font, t, x + (bw - mc.font.width(t)) / 2, by - 1, (a << 24) | 0xFFFFFF, true);
		int ly = y + 19;
		for (String s : info(e)) {
			text(g, mc, s, x, ly);
			ly += 10;
		}
		if (!gear.value) return;
		for (int i = 0; i < SLOTS.length; i++) {
			ItemStack st = demo ? (i == 4 ? new ItemStack(Items.DIAMOND_SWORD) : ItemStack.EMPTY) : e.getItemBySlot(SLOTS[i]);
			if (st.isEmpty()) continue;
			g.renderItem(st, x + i * 17, ly);
			g.renderItemDecorations(mc.font, st, x + i * 17, ly);
		}
	}
}
