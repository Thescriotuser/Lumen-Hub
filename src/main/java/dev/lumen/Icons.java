package dev.lumen;

import net.minecraft.client.gui.GuiGraphics;
import java.util.Map;

public final class Icons {
    private static final Map<String, String> ART = Map.ofEntries(
        Map.entry("Wings", "#.......#,##.....##,###...###,####.####,.###.###.,..##.##..,...#.#..."),
        Map.entry("Halo", "..#####..,##.....##,##.....##,..#####..,.........,...###...,..#####.."),
        Map.entry("Sky Shading", "...###...,.#######.,#########,#########,.#######.,........."),
        Map.entry("Atmosphere", "...###...,..#####..,.#######.,#########,.........,.#######.,.........,..#####.."),
        Map.entry("Aurora", "#...#...#,##..##..#,##..##.##,.#..##.##,.#...#..#,.....#..."),
        Map.entry("Jump Circles", "....#....,...###...,....#....,..#####..,##.....##,..#####.."),
        Map.entry("Floating Motes", "#......#.,....#....,.#.......,......#..,...#....#,#.....#.."),
        Map.entry("Trail", ".......##,......###,..#...###,####...##,.........,..#####.."),
        Map.entry("Motion Blur", "###..###.,.....####,##...####,.....####,.###..##."),
        Map.entry("Block Outline", "..#######,.##....##,#######.#,#.....#.#,#.....#.#,#.....##.,#######.."),
        Map.entry("Crosshair", "....#....,....#....,....#....,.........,###...###,.........,....#....,....#....,....#...."),
        Map.entry("Watermark", "##.......,##.......,##.......,##.......,##.......,#########,#########"),
        Map.entry("FPS & Coords", ".......##,....##.##,....##.##,.##.##.##,.##.##.##,#########"),
        Map.entry("Keystrokes", "...###...,...###...,.........,###.###.###,###.###.###"));

    public static void draw(GuiGraphics g, String name, float cx, float cy, int color) {
        String[] rows = ART.getOrDefault(name, "###,###,###").split(",");
        int x = Math.round(cx - rows[0].length()), y = Math.round(cy - rows.length);
        for (int j = 0; j < rows.length; j++)
            for (int i = 0; i < rows[j].length(); i++)
                if (rows[j].charAt(i) == '#') g.fill(x + i * 2, y + j * 2, x + i * 2 + 2, y + j * 2 + 2, color);
    }
}
