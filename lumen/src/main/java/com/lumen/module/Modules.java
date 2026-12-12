package com.lumen.module;

import com.lumen.module.Module.Category;
import java.util.ArrayList;
import java.util.List;

public final class Modules {
    public static final List<Module> ALL = new ArrayList<>();

    public static final Module PLAYER_ESP     = add("Player ESP", "Boxes and health bars on players", Category.RENDER, false);
    public static final Module ITEM_ESP       = add("Item ESP", "Boxes around dropped items", Category.RENDER, false);
    public static final Module GLOW           = add("Glow Outlines", "Glowing outline on players and items", Category.RENDER, false);
    public static final Module LABELS         = add("Labels", "Name, health and distance tags", Category.RENDER, false);
    public static final Module BLOCK_OVERLAY  = add("Block Overlay", "Name and coords of the block you look at", Category.RENDER, false);
    public static final Module TRAJECTORIES   = add("Trajectories", "Flight path of bows, pearls, tridents...", Category.RENDER, false);
    public static final Module WAYPOINTS      = add("Waypoints", "Markers set with /wp add <name>", Category.RENDER, true);

    public static final Module WATERMARK      = add("Watermark", "Name + FPS panel", Category.HUD, true);
    public static final Module COORDS         = add("Coordinates", "XYZ and facing panel", Category.HUD, true);
    public static final Module RADAR          = add("Radar", "Top-down player radar", Category.HUD, false);

    public static final Module FULLBRIGHT     = add("Fullbright", "Maximum brightness everywhere", Category.WORLD, false);
    public static final Module ATMOSPHERE     = add("Atmosphere", "Warm tint and vignette", Category.WORLD, false);
    public static final Module PARTICLES      = add("Particles", "Particle helix around you", Category.WORLD, false);

    private static Module add(String n, String d, Category c, boolean def) {
        Module m = new Module(n, d, c, def);
        ALL.add(m);
        return m;
    }
    private Modules() {}
}
