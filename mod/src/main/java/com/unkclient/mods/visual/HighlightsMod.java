package com.unkclient.mods.visual;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** See-through colored boxes around end crystals and obsidian near you, for crystal PvP. */
public class HighlightsMod extends Mod {
    public static HighlightsMod INSTANCE;

    private final Option.Bool crystals = add(new Option.Bool("crystals", "Highlight Crystals", true));
    private final Option.Color crystalColor = add(new Option.Color("crystal_color", "Crystal Color", 0x60FF55FF, true));
    private final Option.Bool obsidian = add(new Option.Bool("obsidian", "Highlight Obsidian", true));
    private final Option.Color obsidianColor = add(new Option.Color("obsidian_color", "Obsidian Color", 0x406633CC, true));
    private final Option.Bool onlyHolding = add(new Option.Bool("only_holding", "Obsidian Only While Holding Crystals", false));
    private final Option.Int range = add(new Option.Int("range", "Obsidian Range", 6, 2, 12, 1, " blocks"));

    private final List<BlockPos> foundObsidian = new ArrayList<>();
    private long lastScan;

    public HighlightsMod() {
        super("highlights", "Crystal & Obsidian Highlights", Category.COMBAT,
            "Draws colored see-through boxes around end crystals and the obsidian near you. Colors and range can be changed.", false);
        INSTANCE = this;
    }

    private void scan(MinecraftClient c) {
        long now = System.currentTimeMillis();
        if (now - lastScan < 200) {
            return;
        }
        lastScan = now;
        foundObsidian.clear();
        BlockPos center = c.player.getBlockPos();
        int r = range.value;
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    p.set(center.getX() + x, center.getY() + y, center.getZ() + z);
                    var state = c.world.getBlockState(p);
                    if ((state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK)) && c.world.getBlockState(p.up()).isAir()) {
                        foundObsidian.add(p.toImmutable()); // only ones a crystal could go on
                    }
                }
            }
        }
    }

    public void draw(WorldRenderContext context) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (!enabled || c.player == null || c.world == null) {
            return;
        }
        Vec3d cam = c.gameRenderer.getCamera().getCameraPos();
        VertexConsumer vc = context.consumers().getBuffer(RenderLayers.debugQuads());
        var matrices = context.matrices();
        matrices.push();
        matrices.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = matrices.peek().getPositionMatrix();
        if (crystals.value) {
            for (Entity e : c.world.getEntities()) {
                if (e instanceof EndCrystalEntity && e.squaredDistanceTo(c.player) < 64 * 64) {
                    box(vc, m, e.getBoundingBox().expand(0.02), crystalColor.value);
                }
            }
        }
        boolean holding = c.player.getMainHandStack().isOf(Items.END_CRYSTAL) || c.player.getOffHandStack().isOf(Items.END_CRYSTAL);
        if (obsidian.value && (!onlyHolding.value || holding)) {
            scan(c);
            for (BlockPos p : foundObsidian) {
                // A thin slab on top, where you'd place the crystal.
                box(vc, m, new Box(p.getX(), p.getY() + 0.99, p.getZ(), p.getX() + 1, p.getY() + 1.02, p.getZ() + 1), obsidianColor.value);
            }
        }
        matrices.pop();
    }

    private static void box(VertexConsumer vc, Matrix4f m, Box b, int color) {
        float x1 = (float) b.minX;
        float y1 = (float) b.minY;
        float z1 = (float) b.minZ;
        float x2 = (float) b.maxX;
        float y2 = (float) b.maxY;
        float z2 = (float) b.maxZ;
        quad(vc, m, color, x1, y1, z1, x2, y1, z1, x2, y2, z1, x1, y2, z1);
        quad(vc, m, color, x1, y1, z2, x1, y2, z2, x2, y2, z2, x2, y1, z2);
        quad(vc, m, color, x1, y1, z1, x1, y2, z1, x1, y2, z2, x1, y1, z2);
        quad(vc, m, color, x2, y1, z1, x2, y1, z2, x2, y2, z2, x2, y2, z1);
        quad(vc, m, color, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2);
        quad(vc, m, color, x1, y1, z1, x1, y1, z2, x2, y1, z2, x2, y1, z1);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, int c, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz) {
        // Both windings, so faces show from inside and outside.
        vc.vertex(m, ax, ay, az).color(c);
        vc.vertex(m, bx, by, bz).color(c);
        vc.vertex(m, cx, cy, cz).color(c);
        vc.vertex(m, dx, dy, dz).color(c);
        vc.vertex(m, dx, dy, dz).color(c);
        vc.vertex(m, cx, cy, cz).color(c);
        vc.vertex(m, bx, by, bz).color(c);
        vc.vertex(m, ax, ay, az).color(c);
    }
}
