package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Item cooldowns (pearl, shield, chorus, wind charge, goat horn) and weapon attack cooldown as readiness bars. */
public final class CooldownHud extends HudModule {
	private record Row(ItemStack stack, float ready) {}

	private static final Item[] ITEMS = {Items.ENDER_PEARL, Items.SHIELD, Items.CHORUS_FRUIT, Items.WIND_CHARGE, Items.GOAT_HORN};
	private static final int ROW = 14, BAR = 36;

	private final Setting.Bool attack = add(new Setting.Bool("attack", "Attack cooldown", true));

	public CooldownHud() {
		super("cooldowns", "Cooldown timers", "Ender pearl, shield, chorus fruit, wind charge, goat horn and attack cooldown.",
			Anchor.BL, 6, -90, false);
	}

	private List<Row> rows(Minecraft mc) {
		List<Row> out = new ArrayList<>();
		LocalPlayer p = mc.player;
		if (p == null) return out;
		for (Item it : ITEMS) {
			ItemStack st = new ItemStack(it);
			float pct = p.getCooldowns().getCooldownPercent(st, 0f);
			if (pct > 0f) out.add(new Row(st, 1f - pct));
		}
		if (attack.value) {
			float s = p.getAttackStrengthScale(0f);
			if (s < 1f) out.add(new Row(new ItemStack(Items.IRON_SWORD), s));
		}
		return out;
	}

	private List<Row> rowsOrSample(Minecraft mc) {
		List<Row> r = rows(mc);
		if (r.isEmpty()) r.add(new Row(new ItemStack(Items.ENDER_PEARL), 0.5f));
		return r;
	}

	@Override
	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || idle() || rows(mc).isEmpty()) return;
		super.render(g);
	}

	@Override
	protected int contentW(Minecraft mc) {
		return 18 + BAR + 4 + mc.font.width("100%");
	}

	@Override
	protected int contentH(Minecraft mc) {
		return rowsOrSample(mc).size() * ROW - 2;
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		int i = 0;
		for (Row r : rowsOrSample(mc)) {
			int ry = y + i++ * ROW;
			g.pose().pushMatrix();
			g.pose().translate(x, ry - 1);
			g.pose().scale(0.8f, 0.8f);
			g.renderItem(r.stack(), 0, 0);
			g.pose().popMatrix();
			int bx = x + 14;
			g.fill(bx, ry + 4, bx + BAR, ry + 8, 0x80000000);
			g.fill(bx, ry + 4, bx + Math.round(BAR * r.ready()), ry + 8, 0xFF000000 | textColor.rgb);
			text(g, mc, Math.round(r.ready() * 100) + "%", bx + BAR + 4, ry + 2);
		}
	}
}
