package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.HudModule.Anchor;

/** Extra info widgets: biome, hunger/saturation, held stack count. */
public final class MoreWidgets {
	public static List<HudModule> create() {
		List<HudModule> l = new ArrayList<>();
		l.add(new dev.hudedit.core.TextHud("biome", "Biome", "Current biome.", Anchor.TL, 4, 170, false, "Biome: plains", mc -> {
			if (mc.player == null || mc.level == null) return List.of();
			String b = mc.level.getBiome(mc.player.blockPosition()).unwrapKey()
				.map(k -> k.identifier().getPath().replace('_', ' ')).orElse("-");
			return List.of("Biome: " + b);
		}));
		l.add(new dev.hudedit.core.TextHud("hunger", "Hunger", "Food and saturation.", Anchor.TL, 4, 184, false, "Food 20 | Sat 5.0", mc -> {
			if (mc.player == null) return List.of();
			var f = mc.player.getFoodData();
			return List.of("Food " + f.getFoodLevel() + " | Sat " + dev.hudedit.core.Fmt.f1(f.getSaturationLevel()));
		}));
		l.add(new dev.hudedit.core.TextHud("held_count", "Held count", "Total of the held item in your inventory.", Anchor.TL, 4, 198, false, "Held: 64", mc -> {
			if (mc.player == null) return List.of();
			var held = mc.player.getMainHandItem();
			if (held.isEmpty()) return List.of();
			int n = 0;
			var inv = mc.player.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) {
				var s = inv.getItem(i);
				if (s.is(held.getItem())) n += s.getCount();
			}
			return List.of(held.getHoverName().getString() + ": " + n);
		}));
		l.add(new dev.hudedit.core.TextHud("server", "Server info", "Server address and online players.", Anchor.TL, 4, 212, false, "play.example.net | 20 online", mc -> {
			if (mc.getConnection() == null) return List.of();
			String ip = mc.getCurrentServer() != null ? mc.getCurrentServer().ip : "Singleplayer";
			return List.of(ip + " | " + mc.getConnection().getOnlinePlayers().size() + " online");
		}));
		return l;
	}

	private MoreWidgets() {}
}
