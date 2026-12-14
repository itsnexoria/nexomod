package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import dev.hudedit.core.Draw;
import dev.hudedit.core.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Look at a chest, barrel or shulker box you have opened before and a small tooltip shows what was in it last time.
 * With an item search active ("/nexo search diamond"), matching items are listed first and highlighted.
 */
public final class ChestPreview extends Module {
	private final Setting.Num lines = add(new Setting.Num("lines", "Lines shown", 8f, 3f, 16f, 1f));
	private final Setting.Bool onlyMatches = add(new Setting.Bool("onlyMatches", "While searching, show only matching items", false));

	private BlockPos lastPos;
	private ChestMemory.Rec lastRec;

	public ChestPreview() {
		super("chest_preview", "Chest preview", "Look at a chest you opened before to see what is inside it (uses Chest memory).",
			Category.HUD, false);
	}

	private ChestMemory.Rec lookup(Minecraft mc, BlockPos p) {
		BlockPos partner = ChestMemory.partnerOf(mc, p);
		for (ChestMemory.Rec r : ChestMemory.here(mc)) {
			if (r.dim != Navigator.dimOf(mc)) continue;
			if (near(r, p) || (partner != null && near(r, partner))) return r;
		}
		return null;
	}

	private static boolean near(ChestMemory.Rec r, BlockPos p) {
		return Math.abs(r.x - (p.getX() + 0.5)) < 0.6 && Math.abs(r.y - p.getY()) < 0.6 && Math.abs(r.z - (p.getZ() + 0.5)) < 0.6;
	}

	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (!enabled || mc.level == null || mc.player == null || mc.options.hideGui || mc.screen != null) return;
		if (!(mc.hitResult instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK) {
			lastPos = null;
			lastRec = null;
			return;
		}
		BlockPos p = b.getBlockPos();
		if (!p.equals(lastPos)) {
			lastPos = p;
			lastRec = lookup(mc, p);
		}
		ChestMemory.Rec r = lastRec;
		if (r == null) return;

		List<ChestMemory.Item> items = new ArrayList<>(r.items);
		items.sort((a, c) -> {
			boolean am = ItemSearch.matches(a.name, a.id), cm = ItemSearch.matches(c.name, c.id);
			if (ItemSearch.active() && am != cm) return am ? -1 : 1;
			return Integer.compare(c.count, a.count);
		});
		if (ItemSearch.active() && onlyMatches.value) items.removeIf(it -> !ItemSearch.matches(it.name, it.id));

		int max = lines.i(), shown = Math.min(max, items.size());
		int pw = 150, ph = 14 + Math.max(1, shown) * 10 + (items.size() > shown ? 10 : 0) + 4;
		int x = g.guiWidth() / 2 + 18, y = g.guiHeight() / 2 - ph / 2;
		if (Theme.frosted()) {
			Draw.glass(g, x, y, x + pw, y + ph, 3, Theme.body());
		} else {
			g.fill(x - 1, y - 1, x + pw + 1, y + ph + 1, Theme.accent());
			g.fill(x, y, x + pw, y + ph, 0xE0101014);
		}
		g.fill(x, y, x + pw, y + 12, Theme.head());
		String title = r.label + " - " + PlayerTags.ago(System.currentTimeMillis() - r.time) + " ago";
		g.drawString(mc.font, mc.font.plainSubstrByWidth(title, pw - 6), x + 4, y + 2, Theme.headText(), true);
		if (items.isEmpty()) {
			g.drawString(mc.font, r.items.isEmpty() ? "Empty" : "No match", x + 4, y + 16, 0xFFAAAAAA, true);
			return;
		}
		for (int i = 0; i < shown; i++) {
			ChestMemory.Item it = items.get(i);
			boolean hit = ItemSearch.active() && ItemSearch.matches(it.name, it.id);
			int col = ItemSearch.active() ? (hit ? 0xFFFFC857 : 0xFF777777) : 0xFFFFFFFF;
			String line = it.count + "x " + (it.name == null || it.name.isEmpty() ? it.id : it.name);
			g.drawString(mc.font, mc.font.plainSubstrByWidth(line, pw - 8), x + 4, y + 15 + i * 10, col, true);
		}
		if (items.size() > shown) g.drawString(mc.font, "+" + (items.size() - shown) + " more", x + 4, y + 15 + shown * 10, 0xFF888888, true);
	}
}
