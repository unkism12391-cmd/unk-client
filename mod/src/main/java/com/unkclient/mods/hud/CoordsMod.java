package com.unkclient.mods.hud;

import com.unkclient.mods.HudMod;
import com.unkclient.mods.Option;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.BlockPos;

public class CoordsMod extends HudMod {
    private final Option.Bool direction = add(new Option.Bool("direction", "Show Facing", true));
    private final Option.Bool biome = add(new Option.Bool("biome", "Show Biome", false));
    private final Option.Bool nether = add(new Option.Bool("nether", "Show Nether / Overworld Coords", false));
    private final Option.Choice layout = add(new Option.Choice("layout", "Layout", 0, "Lines", "One line"));

    public CoordsMod() {
        super("coords", "Coordinates", "Shows your X Y Z, which way you face, and more.", 0.005, 0.42, false);
    }

    private List<String> lines() {
        List<String> out = new ArrayList<>();
        var p = mc().player;
        if (p == null) {
            out.add("X: 0  Y: 64  Z: 0");
            return out;
        }
        BlockPos b = p.getBlockPos();
        if (layout.value == 1) {
            out.add(b.getX() + ", " + b.getY() + ", " + b.getZ());
        } else {
            out.add("X: " + b.getX());
            out.add("Y: " + b.getY());
            out.add("Z: " + b.getZ());
        }
        if (direction.value) {
            out.add("Facing: " + facing(p.getYaw()));
        }
        if (nether.value && mc().world != null) {
            boolean inNether = mc().world.getRegistryKey() == net.minecraft.world.World.NETHER;
            out.add(inNether
                ? "Overworld: " + b.getX() * 8 + ", " + b.getZ() * 8
                : "Nether: " + Math.floorDiv(b.getX(), 8) + ", " + Math.floorDiv(b.getZ(), 8));
        }
        if (biome.value && mc().world != null) {
            String id = mc().world.getBiome(b).getKey().map(k -> k.getValue().getPath()).orElse("unknown");
            out.add("Biome: " + pretty(id));
        }
        return out;
    }

    private static String facing(float yaw) {
        String[] dirs = {"South (+Z)", "South West", "West (-X)", "North West", "North (-Z)", "North East", "East (+X)", "South East"};
        int i = Math.floorMod(Math.round(yaw / 45f), 8);
        return dirs[i];
    }

    private static String pretty(String id) {
        StringBuilder s = new StringBuilder();
        for (String part : id.split("_")) {
            if (!part.isEmpty()) {
                s.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1)).append(' ');
            }
        }
        return s.toString().trim();
    }

    @Override
    public int width() {
        int w = 0;
        for (String l : lines()) {
            w = Math.max(w, font().getWidth(l));
        }
        return w + 8;
    }

    @Override
    public int height() {
        return lines().size() * 10 + 6;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview) {
        List<String> lines = lines();
        if (background.value) {
            ctx.fill(0, 0, width(), height(), backgroundColor.value);
        }
        int y = 4;
        for (String l : lines) {
            ctx.drawText(font(), l, 4, y, textColor.value, shadow.value);
            y += 10;
        }
    }
}
