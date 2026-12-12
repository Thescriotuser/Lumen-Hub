package dev.lumen;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Modules {
    public static final class Setting {
        public final String name; public final float min, max, step; public float val;
        public String[] labels;
        Setting(String n, float v, float min, float max, float step) {
            name = n; val = v; this.min = min; this.max = max; this.step = step;
        }
    }
    public static final class Module {
        public final String tab, name; public boolean on, open; public float anim, knob;
        public final Map<String, Setting> settings = new LinkedHashMap<>();
        Module(String tab, String name, boolean on) { this.tab = tab; this.name = name; this.on = on; knob = on ? 1 : 0; }
        Module add(String n, float v, float min, float max, float step) {
            settings.put(n, new Setting(n, v, min, max, step)); return this;
        }
        Module choice(String n, int v, String... labels) {
            Setting s = new Setting(n, v, 0, labels.length - 1, 1); s.labels = labels; settings.put(n, s); return this;
        }
        Module toggle(String n, boolean v) { return choice(n, v ? 1 : 0, "Off", "On"); }
        public boolean is(String n) { return get(n) > .5f; }
        public float get(String n) { return settings.get(n).val; }
    }
    public static final List<Module> ALL = new ArrayList<>();
    public static final String[] TABS = {"All", "Cosmetics", "World", "Effects", "HUD"};
    private static Module m(String tab, String name, boolean on) {
        Module mod = new Module(tab, name, on); ALL.add(mod); return mod;
    }

    public static final Module WINGS = m("Cosmetics", "Wings", true)
            .add("Size", 1f, .5f, 1.8f, .05f).add("Opacity", .45f, .1f, .9f, .05f).add("Flap speed", 1f, 0, 3, .1f);
    public static final Module HALO = m("Cosmetics", "Halo", false)
            .add("Radius", .32f, .2f, .6f, .02f).add("Opacity", .6f, .1f, 1, .05f);
    public static final Module SKY = m("World", "Sky Shading", true)
            .add("Red", .55f, 0, 1, .05f).add("Green", .65f, 0, 1, .05f).add("Blue", 1f, 0, 1, .05f)
            .add("Opacity", .25f, .05f, .7f, .05f);
    public static final Module ATMOS = m("World", "Atmosphere", true).add("Horizon glow", .3f, .05f, .7f, .05f);
    public static final Module AURORA = m("World", "Aurora", false).add("Opacity", .25f, .05f, .6f, .05f);
    public static final Module JUMP = m("Effects", "Jump Circles", true)
            .add("Radius", 1.4f, .6f, 3, .1f).add("Duration", .8f, .3f, 2, .1f).add("Opacity", .7f, .1f, 1, .05f);
    public static final Module MOTES = m("Effects", "Floating Motes", false)
            .add("Amount", 60, 10, 150, 10).add("Opacity", .4f, .1f, .9f, .05f);
    public static final Module TRAIL = m("Effects", "Trail", false).add("Opacity", .35f, .1f, .8f, .05f);
    public static final Module BLUR = m("Effects", "Motion Blur", false).add("Strength", 2, 1, 3, 1);
    public static final Module MARK = m("HUD", "Watermark", true);
    public static final Module INFO = m("HUD", "FPS & Coords", true);
    public static final Module KEYS = m("HUD", "Keystrokes", false);

    public static final Module BLOCK = m("World", "Block Outline", true)
            .add("Red", 1, 0, 1, .05f).add("Green", 1, 0, 1, .05f).add("Blue", 1, 0, 1, .05f)
            .add("Opacity", .8f, .1f, 1, .05f).add("Thickness", .012f, .004f, .06f, .002f)
            .add("Fill", .12f, 0, .6f, .02f).add("Glow", .2f, 0, .8f, .05f)
            .choice("Style", 0, "Full", "Corners", "Galaxy", "Gradient", "Scan", "Face", "Breathe", "Sparkle")
            .choice("Palette", 0, "Galaxy", "Aurora", "Snow", "Sunset", "Ember").toggle("Rainbow", false).toggle("Pulse", false)
            .toggle("Smooth glide", true).toggle("Hide vanilla", true);
    public static final Module CROSS = m("HUD", "Crosshair", true)
            .choice("Style", 0, "Cross", "Dot", "Circle", "Square", "Chevron", "X")
            .add("Size", 10, 2, 30, 1).add("Gap", 4, 0, 20, 1).add("Thickness", 2, 1, 8, 1)
            .add("Red", 1, 0, 1, .05f).add("Green", 1, 0, 1, .05f).add("Blue", 1, 0, 1, .05f)
            .add("Opacity", .9f, .1f, 1, .05f)
            .toggle("Outline", true).toggle("Center dot", false).toggle("Rainbow", false).toggle("Move spread", false);
    public static final Module TARGET = m("Effects", "Target Highlight", true)
            .choice("Palette", 0, "Galaxy", "Aurora", "Snow", "Sunset", "Ember")
            .add("Opacity", .35f, .05f, .8f, .05f).toggle("Skin outline", true).toggle("Nebula shell", true)
            .add("Stars", 40, 0, 100, 5).toggle("Ground ring", true);
    public static final Module AURA = m("Cosmetics", "Aura", false)
            .choice("Palette", 0, "Galaxy", "Aurora", "Snow", "Sunset", "Ember")
            .add("Radius", .9f, .5f, 2, .1f).add("Orbs", 3, 0, 8, 1).add("Opacity", .6f, .1f, 1, .05f);
    public static final Module HAT = m("Cosmetics", "China Hat", false)
            .choice("Palette", 2, "Galaxy", "Aurora", "Snow", "Sunset", "Ember")
            .add("Width", .55f, .3f, 1, .05f).add("Opacity", .45f, .1f, .9f, .05f);
    public static final Module TILES = m("Effects", "Step Tiles", false)
            .choice("Palette", 2, "Galaxy", "Aurora", "Snow", "Sunset", "Ember")
            .add("Duration", 1.2f, .4f, 3, .2f).add("Opacity", .35f, .1f, .8f, .05f);
    public static final Module HITS = m("Effects", "Hit Particles", true)
            .choice("Palette", 0, "Galaxy", "Aurora", "Snow", "Sunset", "Ember").add("Amount", 18, 5, 50, 1);
    public static final Module ARMOR = m("HUD", "Armor HUD", false);
    public static final Module CPS = m("HUD", "CPS", false);
    public static final Module MENU = m("Menu", "Menu Style", true)
            .choice("Theme", 1, "Midnight", "Galaxy", "Frost", "Sunset", "Black", "Custom")
            .add("Red", .1f, 0, 1, .05f).add("Green", .1f, 0, 1, .05f).add("Blue", .2f, 0, 1, .05f)
            .add("Opacity", .65f, .2f, .95f, .05f).toggle("Stars", true).add("Screen dim", .35f, 0, .8f, .05f);
    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("lumen.json"); }
    public static void save() {
        JsonObject root = new JsonObject();
        for (Module m : ALL) {
            JsonObject o = new JsonObject();
            o.addProperty("on", m.on);
            m.settings.values().forEach(s -> o.addProperty(s.name, s.val));
            root.add(m.name, o);
        }
        try { Files.writeString(file(), new Gson().toJson(root)); } catch (Exception ignored) {}
    }
    public static void load() {
        try {
            JsonObject root = new Gson().fromJson(Files.readString(file()), JsonObject.class);
            for (Module m : ALL) {
                JsonObject o = root.getAsJsonObject(m.name);
                if (o == null) continue;
                if (o.has("on")) { m.on = o.get("on").getAsBoolean(); m.knob = m.on ? 1 : 0; }
                for (Setting s : m.settings.values())
                    if (o.has(s.name)) s.val = Math.max(s.min, Math.min(s.max, o.get(s.name).getAsFloat()));
            }
        } catch (Exception ignored) {}
    }
}
