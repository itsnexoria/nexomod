package dev.hudedit.core;

import com.google.gson.JsonObject;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

/** Wraps a vanilla HUD element so it can be moved, scaled or hidden. Offset is relative to its vanilla spot. */
public final class VanillaHud extends Module {
	@FunctionalInterface
	public interface Bounds {
		HudModule.Rect get(int sw, int sh);
	}

	public final Identifier element;
	private final Bounds bounds;
	public int dx, dy;
	public final Setting.Num scaleSetting = add(new Setting.Num("scale", "Scale", 1f, 0.5f, 3f, 0.1f));

	public VanillaHud(String id, String name, Identifier element, Bounds bounds) {
		super(id, name, "Vanilla " + name.toLowerCase() + ". Disable to hide it.", Category.VANILLA, true);
		this.element = element;
		this.bounds = bounds;
	}

	public HudModule.Rect defaultBounds(int sw, int sh) {
		return bounds.get(sw, sh);
	}

	public HudModule.Rect bounds(int sw, int sh) {
		HudModule.Rect r = bounds.get(sw, sh);
		return new HudModule.Rect(r.x() + dx, r.y() + dy, Math.round(r.w() * scaleSetting.value), Math.round(r.h() * scaleSetting.value));
	}

	public boolean isDefault() {
		return dx == 0 && dy == 0 && Math.abs(scaleSetting.value - 1f) < 0.001f;
	}

	public void render(HudElement original, GuiGraphics g, DeltaTracker dt) {
		if (!enabled || Modules.panic) return;
		if (id.equals("scoreboard") && Modules.SB != null && Modules.SB.enabled) return;
		if (isDefault()) {
			original.render(g, dt);
			return;
		}
		HudModule.Rect r = bounds.get(g.guiWidth(), g.guiHeight());
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(r.x() + dx, r.y() + dy);
		pose.scale(scaleSetting.value, scaleSetting.value);
		pose.translate(-r.x(), -r.y());
		original.render(g, dt);
		pose.popMatrix();
	}

	@Override
	public void resetToDefaults() {
		dx = 0;
		dy = 0;
		scaleSetting.value = 1f;
	}

	@Override
	public void load(JsonObject o) {
		super.load(o);
		if (o.has("dx")) dx = o.get("dx").getAsInt();
		if (o.has("dy")) dy = o.get("dy").getAsInt();
	}

	@Override
	public void save(JsonObject o) {
		super.save(o);
		o.addProperty("dx", dx);
		o.addProperty("dy", dy);
	}
}
