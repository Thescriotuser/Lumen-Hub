package com.lumen.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.lumen.module.Module;
import com.lumen.module.Modules;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Config {
    public static class Waypoint { public String name; public double x, y, z; public String dim; }
    private static class Data {
        Map<String, Boolean> modules = new HashMap<>();
        List<Waypoint> waypoints = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Data data = new Data();

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("lumen.json"); }

    public static void load() {
        try {
            if (Files.exists(file())) {
                Data d = GSON.fromJson(Files.readString(file()), Data.class);
                if (d != null) data = d;
                if (data.modules == null) data.modules = new HashMap<>();
                if (data.waypoints == null) data.waypoints = new ArrayList<>();
            }
        } catch (Exception ignored) { }
        for (Module m : Modules.ALL) {
            Boolean b = data.modules.get(m.name);
            if (b != null) m.setEnabled(b);
        }
    }

    public static void save() {
        try {
            for (Module m : Modules.ALL) data.modules.put(m.name, m.isEnabled());
            Files.writeString(file(), GSON.toJson(data));
        } catch (Exception ignored) { }
    }

    public static List<Waypoint> waypoints() { return data.waypoints; }

    public static void addWaypoint(String name, double x, double y, double z, String dim) {
        removeWaypoint(name);
        Waypoint w = new Waypoint();
        w.name = name; w.x = x; w.y = y; w.z = z; w.dim = dim;
        data.waypoints.add(w);
        save();
    }

    public static boolean removeWaypoint(String name) {
        boolean r = data.waypoints.removeIf(w -> w.name.equalsIgnoreCase(name));
        if (r) save();
        return r;
    }
    private Config() {}
}
