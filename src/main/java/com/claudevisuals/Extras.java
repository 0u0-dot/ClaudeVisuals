package com.claudevisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Крылья, нимб, пузыри, эффекты убийства, светлячки, блок и стили цели. */
public final class Extras {
    private record Burst(Vec3 pos, long start, long seed) {
    }

    private static final List<Burst> BUBBLES = new ArrayList<>();
    private static final List<Burst> KILLS = new ArrayList<>();

    public static void bubble(Entity target) {
        Minecraft mc = Minecraft.getInstance();
        if (!Modules.BUBBLES.enabled || mc.player == null) return;
        // чуть ближе к игроку, чтобы волну не прятала модель
        Vec3 center = target.getBoundingBox().getCenter();
        Vec3 toEye = mc.player.getEyePosition().subtract(center).normalize().scale(0.5);
        BUBBLES.add(new Burst(center.add(toEye), System.currentTimeMillis(), 0));
    }

    public static void kill(Entity target) {
        if (Modules.KILL_FX.enabled) {
            KILLS.add(new Burst(target.position(), System.currentTimeMillis(), target.getId()));
        }
    }

    public static void render() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) {
            BUBBLES.clear();
            KILLS.clear();
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        long now = System.currentTimeMillis();
        double time = (now % 100_000L) / 1000.0;
        boolean third = !mc.options.getCameraType().isFirstPerson() && !player.isInvisible();
        Vec3 pos = player.getPosition(partial);

        if (Modules.WINGS.enabled && third) wings(player, pos, time);
        if (Modules.HALO.enabled && third) {
            Vec3 head = pos.add(0, player.getEyeHeight() + 0.55 + Math.sin(time * 2) * 0.03, 0);
            int rgb = Modules.HALO.s(0).rgb();
            WorldFx.circle(head, 0.32, WorldFx.argb(255, rgb), 5f);
            WorldFx.circle(head, 0.27, WorldFx.argb(110, rgb), 3f);
        }

        targetStyle(mc, partial, time);
        blockOutline(mc, level);

        if (Modules.FIREFLIES.enabled) {
            int rgb = Modules.FIREFLIES.s(0).rgb();
            Random random = new Random(11);
            for (int i = 0; i < (int) Modules.FIREFLIES.s(1).value; i++) {
                // неподвижные в мире точки, повторяющиеся каждые 24 блока вокруг игрока
                double x = wrap(random.nextDouble() * 24 - pos.x) + pos.x;
                double z = wrap(random.nextDouble() * 24 - pos.z) + pos.z;
                double y = pos.y + random.nextDouble() * 5 + Math.sin(time + i) * 0.3;
                Vec3 p = new Vec3(x + Math.sin(time * 0.7 + i) * 0.4, y, z + Math.cos(time * 0.6 + i) * 0.4);
                int alpha = (int) (140 + 110 * Math.sin(time * 3 + i * 2.1));
                Gizmos.point(p, WorldFx.argb(alpha, rgb), 4f);
            }
        }

        Vec3 look = player.getViewVector(partial);
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = right.cross(look).normalize();
        BUBBLES.removeIf(b -> now - b.start() > 450);
        for (Burst b : BUBBLES) {
            float t = (now - b.start()) / 450f;
            double radius = 0.1 + Math.sqrt(t) * 0.6;
            int color = WorldFx.argb((int) (255 * (1 - t)), Modules.BUBBLES.s(0).rgb());
            Vec3 previous = b.pos().add(right.scale(radius));
            for (int i = 1; i <= 32; i++) {
                double a = i / 32.0 * Math.PI * 2;
                Vec3 next = b.pos().add(right.scale(Math.cos(a) * radius)).add(up.scale(Math.sin(a) * radius));
                Gizmos.line(previous, next, color, 4f);
                previous = next;
            }
        }

        KILLS.removeIf(k -> now - k.start() > 900);
        for (Burst k : KILLS) killEffect(k, (now - k.start()) / 900f);
    }

    private static double wrap(double value) {
        return ((value % 24) + 36) % 24 - 12;
    }

    private static void wings(LocalPlayer player, Vec3 pos, double time) {
        double yaw = Math.toRadians(player.yBodyRot);
        Vec3 side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3 back = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw));
        double size = Modules.WINGS.s(1).value;
        double flap = 0.35 + Math.sin(time * 3) * 0.25;
        int rgb = Modules.WINGS.s(0).rgb();
        Vec3 root = pos.add(0, player.getEyeHeight() - 0.35, 0).add(back.scale(0.18));
        for (int dir = -1; dir <= 1; dir += 2) {
            Vec3 out = side.scale(dir * Math.cos(flap)).add(back.scale(Math.sin(flap)));
            Vec3 elbow = root.add(out.scale(0.55 * size)).add(0, 0.42 * size, 0);
            Vec3 tip = root.add(out.scale(1.25 * size)).add(0, 0.25 * size, 0);
            Gizmos.line(root, elbow, WorldFx.argb(255, rgb), 5f);
            Gizmos.line(elbow, tip, WorldFx.argb(255, rgb), 4f);
            // перья свисают вдоль кости крыла
            for (int i = 1; i <= 14; i++) {
                double t = i / 14.0;
                Vec3 from = t < 0.5 ? root.lerp(elbow, t * 2) : elbow.lerp(tip, t * 2 - 1);
                Vec3 to = from.add(out.scale(0.18 * size * t)).add(0, -(0.35 + 0.4 * Math.sin(t * Math.PI)) * size, 0);
                Gizmos.line(from, to, WorldFx.argb((int) (220 - 90 * t), rgb), 4f);
            }
        }
    }

    private static void targetStyle(Minecraft mc, float partial, double time) {
        int style = (int) Modules.TARGET.s(1).value;
        if (!Modules.TARGET.enabled || style == 0) return;
        // только цель под прицелом в пределах дальности удара
        if (!(mc.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Player target)
                || target.isInvisible()) return;
        int rgb = Modules.TARGET.s(0).rgb();
        Vec3 middle = target.getPosition(partial).add(0, target.getBbHeight() / 2, 0);
        for (int k = 0; k < 4; k++) {
            double a = time * 3 + k * Math.PI / 2;
            if (style == 1) {
                for (int tail = 0; tail < 10; tail++) {
                    double b = a - tail * 0.12;
                    Vec3 p = middle.add(Math.cos(b) * 0.7, Math.sin(b * 1.3 + k) * 0.6, Math.sin(b) * 0.7);
                    Gizmos.point(p, WorldFx.argb(255 - tail * 24, rgb), 8f - tail * 0.6f);
                }
            } else {
                Vec3 p = middle.add(Math.cos(a) * 0.75, Math.sin(time * 2 + k * 1.6) * 0.5, Math.sin(a) * 0.75);
                Gizmos.cuboid(new AABB(p, p).inflate(0.05, 0.12, 0.05),
                        GizmoStyle.strokeAndFill(WorldFx.argb(255, rgb), 2f, WorldFx.argb(120, rgb)));
            }
        }
    }

    private static void blockOutline(Minecraft mc, ClientLevel level) {
        if (!Modules.BLOCK.enabled || !(mc.hitResult instanceof BlockHitResult hit)
                || hit.getType() == HitResult.Type.MISS) return;
        BlockPos pos = hit.getBlockPos();
        var shape = level.getBlockState(pos).getShape(level, pos);
        if (shape.isEmpty()) return;
        int rgb = Modules.BLOCK.s(0).rgb();
        Gizmos.cuboid(shape.bounds().move(pos).inflate(0.003),
                GizmoStyle.strokeAndFill(WorldFx.argb(255, rgb), 2.5f, WorldFx.argb((int) Modules.BLOCK.s(1).value, rgb)));
    }

    private static void killEffect(Burst burst, float t) {
        int color = WorldFx.argb((int) (255 * (1 - t)), Modules.KILL_FX.s(0).rgb());
        Random random = new Random(burst.seed());
        if (Modules.KILL_FX.s(1).value == 0) {
            for (int bolt = 0; bolt < 3; bolt++) {
                Vec3 previous = burst.pos();
                for (int i = 1; i <= 12; i++) {
                    Vec3 next = burst.pos().add(random.nextGaussian() * 0.25, i * 0.8, random.nextGaussian() * 0.25);
                    Gizmos.line(previous, next, color, bolt == 0 ? 7f : 3f);
                    previous = next;
                }
            }
            WorldFx.circle(burst.pos().add(0, 0.05, 0), t * 2.5, color, 4f);
        } else {
            Vec3 center = burst.pos().add(0, 1, 0);
            for (int i = 0; i < 90; i++) {
                Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
                double distance = Math.sqrt(t) * (1.5 + random.nextDouble());
                Gizmos.line(center.add(dir.scale(distance)), center.add(dir.scale(distance * 0.82)), color, 4f);
            }
        }
    }
}
