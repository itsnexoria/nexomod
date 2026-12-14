package dev.hudedit.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public abstract class Setting {
	public final String key;
	public final String label;

	protected Setting(String key, String label) {
		this.key = key;
		this.label = label;
	}

	public abstract void load(JsonObject o);

	public abstract void save(JsonObject o);

	/** Back to the default this setting was created with. */
	public abstract void reset();

	/** True while the value is still the default (the menu shows a reset button only when it is not). */
	public boolean isDefault() {
		return true;
	}

	protected static JsonElement get(JsonObject o, String k) {
		return o.has(k) && !o.get(k).isJsonNull() ? o.get(k) : null;
	}

	public static final class Bool extends Setting {
		public boolean value;
		private final boolean def;

		public Bool(String key, String label, boolean def) {
			super(key, label);
			this.value = def;
			this.def = def;
		}

		@Override public void reset() { value = def; }

		@Override public boolean isDefault() { return value == def; }

		@Override public void load(JsonObject o) { JsonElement e = get(o, key); if (e != null) value = e.getAsBoolean(); }
		@Override public void save(JsonObject o) { o.addProperty(key, value); }
	}

	public static final class Num extends Setting {
		public final float min, max, step;
		public float value;
		private float def;

		@Override public void reset() { value = def; }

		@Override public boolean isDefault() { return value == def; }

		/** Changes the default (and current) value; widgets use it to ship their own defaults. */
		public Num defaults(float d) {
			this.def = d;
			this.value = d;
			return this;
		}

		public Num(String key, String label, float def, float min, float max, float step) {
			super(key, label);
			this.value = def;
			this.def = def;
			this.min = min;
			this.max = max;
			this.step = step;
		}

		public void set(float v) {
			v = Math.round(v / step) * step;
			value = Math.max(min, Math.min(max, v));
		}

		public int i() { return Math.round(value); }

		@Override public void load(JsonObject o) { JsonElement e = get(o, key); if (e != null) set(e.getAsFloat()); }
		@Override public void save(JsonObject o) { o.addProperty(key, value); }
	}

	public static final class Choice extends Setting {
		public final String[] options;
		public int index;
		private int def;

		public Choice defaults(int d) {
			this.def = d;
			this.index = d;
			return this;
		}

		public Choice(String key, String label, int def, String... options) {
			super(key, label);
			this.options = options;
			this.index = def;
			this.def = def;
		}

		@Override public void reset() { index = def; }

		@Override public boolean isDefault() { return index == def; }

		public String get() { return options[index]; }

		public void next() { index = (index + 1) % options.length; }

		@Override public void load(JsonObject o) { JsonElement e = get(o, key); if (e != null) index = Math.floorMod(e.getAsInt(), options.length); }
		@Override public void save(JsonObject o) { o.addProperty(key, index); }
	}

	public static final class Color extends Setting {
		public static final int[] PALETTE = {
			0xFFFFFFFF, 0xFFAAAAAA, 0xFF555555, 0xFF000000, 0xFFFF5555, 0xFFFFAA00,
			0xFFFFFF55, 0xFF55FF55, 0xFF55FFFF, 0xFF5555FF, 0xFFAA55FF, 0xFFFF55FF
		};
		public int rgb; // 0xRRGGBB, alpha handled separately
		private final int defRgb;

		public Color(String key, String label, int argb) {
			super(key, label);
			this.rgb = argb & 0xFFFFFF;
			this.defRgb = this.rgb;
		}

		@Override public void reset() { rgb = defRgb; }

		@Override public boolean isDefault() { return rgb == defRgb; }

		public int argb(int alpha) { return (alpha << 24) | rgb; }

		@Override public void load(JsonObject o) { JsonElement e = get(o, key); if (e != null) rgb = e.getAsInt() & 0xFFFFFF; }
		@Override public void save(JsonObject o) { o.addProperty(key, rgb); }
	}
}
