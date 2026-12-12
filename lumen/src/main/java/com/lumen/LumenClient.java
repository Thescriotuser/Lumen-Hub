package com.lumen;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.lumen.config.Config;
import com.lumen.gui.ClickGui;
import com.lumen.module.Modules;
import com.lumen.render.Overlay;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Set;

public class LumenClient implements ClientModInitializer {
    private static boolean prevKey;
    private static boolean fullbrightApplied;
    private static final Set<Integer> glowed = new HashSet<>();

    @Override
    public void onInitializeClient() {
        Config.load();
        ClientTickEvents.END_CLIENT_TICK.register(LumenClient::tick);
        HudRenderCallback.EVENT.register((g, delta) -> Overlay.render(g, delta.getGameTimeDeltaPartialTick(true)));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
            ClientCommandManager.literal("wp")
                .then(ClientCommandManager.literal("add")
                    .then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(ctx -> {
                        Minecraft mc = Minecraft.getInstance();
                        String n = StringArgumentType.getString(ctx, "name");
                        Config.addWaypoint(n, mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.level.dimension().toString());
                        ctx.getSource().sendFeedback(Component.literal("Waypoint '" + n + "' added"));
                        return 1;
                    })))
                .then(ClientCommandManager.literal("del")
                    .then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(ctx -> {
                        String n = StringArgumentType.getString(ctx, "name");
                        boolean ok = Config.removeWaypoint(n);
                        ctx.getSource().sendFeedback(Component.literal(ok ? "Removed '" + n + "'" : "No waypoint '" + n + "'"));
                        return 1;
                    })))
                .then(ClientCommandManager.literal("list").executes(ctx -> {
                    for (Config.Waypoint w : Config.waypoints())
                        ctx.getSource().sendFeedback(Component.literal(w.name + "  " + (int) w.x + " " + (int) w.y + " " + (int) w.z));
                    return 1;
                }))));
    }

    private static void tick(Minecraft mc) {
        // Right Shift: polled directly so it works regardless of key-binding API changes.
        long win = GLFW.glfwGetCurrentContext();
        boolean down = win != 0 && GLFW.glfwGetKey(win, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        if (down && !prevKey) {
            if (mc.screen instanceof ClickGui gui) gui.beginClose();
            else if (mc.screen == null && mc.player != null) mc.setScreen(new ClickGui());
        }
        prevKey = down;

        if (mc.level == null || mc.player == null) { glowed.clear(); fullbrightApplied = false; return; }

        // Fullbright: client-side night vision, refreshed before it can start flickering
        if (Modules.FULLBRIGHT.isEnabled()) {
            MobEffectInstance cur = mc.player.getEffect(MobEffects.NIGHT_VISION);
            if (cur == null || cur.getDuration() < 400) {
                mc.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false, false));
                fullbrightApplied = true;
            }
        } else if (fullbrightApplied) {
            mc.player.removeEffect(MobEffects.NIGHT_VISION);
            fullbrightApplied = false;
        }

        // Glow outlines (client-side glowing flag; vanilla draws it through walls)
        if (Modules.GLOW.isEnabled()) {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e == mc.player) continue;
                if (e instanceof Player || e instanceof ItemEntity) { e.setGlowingTag(true); glowed.add(e.getId()); }
            }
        } else if (!glowed.isEmpty()) {
            for (int id : glowed) { Entity e = mc.level.getEntity(id); if (e != null) e.setGlowingTag(false); }
            glowed.clear();
        }

        // Particle helix
        if (Modules.PARTICLES.isEnabled()) {
            long t = mc.level.getGameTime();
            double ang = t * 0.25, y = mc.player.getY() + (t % 40) / 40.0 * 1.9;
            for (int k = 0; k < 2; k++) {
                double a = ang + k * Math.PI;
                mc.level.addParticle(ParticleTypes.END_ROD,
                    mc.player.getX() + Math.cos(a) * 0.8, y, mc.player.getZ() + Math.sin(a) * 0.8, 0, 0.01, 0);
            }
        }
    }
}
