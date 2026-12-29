package com.claudevisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Всё, что рисуется в мире. Гизмо проверяют глубину, поэтому сквозь стены ничего не видно. */
public final class WorldFx {
    private static final class Particle {
        Vec3 pos, old, velocity;
        int age;
        final int life;
        final boolean snow;

        Particle(Vec3 pos, Vec3 velocity, int life, boolean snow) {
            this.pos = pos;
            this.old = pos;
            this.velocity = velocity;
            this.life = life;
            this.snow = snow;
        }
    }

    private static final class Ring {
        final Vec3 center;
        int age;

        Ring(Vec3 center) {
            this.center = center;
        }
    }

    private static final Random RANDOM = new Random();
    private static final List<Particle> PARTICLES = new ArrayList<>();
    private static final List<Ring> RINGS = new ArrayList<>();
    private static final List<Vec3> TRAIL = new ArrayList<>();
    private static ClientLevel lastLevel;
    private static boolean wasOnGround;
    private static boolean weatherChanged;
    private static float savedRain, savedThunder;

    static int argb(int alpha, int rgb) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level != lastLevel) {
            lastLevel = level;
            PARTICLES.clear();
            RINGS.clear();
            TRAIL.clear();
            weatherChanged = false;
        }
        if (level == null || player == null || mc.isPaused()) return;

        weather(level);

        if (Modules.JUMP.enabled && wasOnGround && !player.onGround() && player.getDeltaMovement().y > 0.1) {
            RINGS.add(new Ring(new Vec3(player.xo, player.yo + 0.05, player.zo)));
        }
        wasOnGround = player.onGround();
        RINGS.removeIf(r -> ++r.age > 16);

        if (Modules.TRAIL.enabled) {
            TRAIL.add(player.position().add(0, 0.1, 0));
            while (TRAIL.size() > (int) Modules.TRAIL.s(1).value) TRAIL.remove(0);
        } else {
            TRAIL.clear();
        }

        if (Modules.SNOW.enabled) {
            for (int i = 0; i < (int) Modules.SNOW.s(1).value; i++) {
                Vec3 pos = player.position().add(RANDOM.nextDouble() * 24 - 12, RANDOM.nextDouble() * 6 + 3,
                        RANDOM.nextDouble() * 24 - 12);
                if (level.canSeeSky(BlockPos.containing(pos))) {
                    PARTICLES.add(new Particle(pos, new Vec3(0, -0.08, 0), 100, true));
                }
            }
        }

        PARTICLES.removeIf(p -> {
            p.old = p.pos;
            p.pos = p.pos.add(p.velocity);
            if (p.snow) {
                if (!level.getBlockState(BlockPos.containing(p.pos)).isAir()) return true;
            } else {
                p.velocity = p.velocity.scale(0.9).add(0, -0.02, 0);
            }
            return ++p.age > p.life;
        });
    }

    private static void weather(ClientLevel level) {
        if (Modules.WEATHER.enabled) {
            if (!weatherChanged) {
                savedRain = level.getRainLevel(1f);
                savedThunder = level.getThunderLevel(1f);
                weatherChanged = true;
            }
            int mode = (int) Modules.WEATHER.s(0).value;
            level.setRainLevel(mode == 0 ? 0f : 1f);
            level.setThunderLevel(mode == 2 ? 1f : 0f);
        } else if (weatherChanged) {
            level.setRainLevel(savedRain);
            level.setThunderLevel(savedThunder);
            weatherChanged = false;
        }
    }

    public static void onHit(Entity target) {
        if (!Modules.HITS.enabled) return;
        Vec3 center = target.getBoundingBox().getCenter();
        for (int i = 0; i < (int) Modules.HITS.s(1).value; i++) {
            Vec3 velocity = new Vec3(RANDOM.nextGaussian(), RANDOM.nextGaussian() + 0.5, RANDOM.nextGaussian())
                    .scale(0.12);
            PARTICLES.add(new Particle(center, velocity, 10 + RANDOM.nextInt(10), false));
        }
    }

    public static void render() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) return;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();

        // EntityHitResult появляется только в пределах дальности удара
        Entity aimed = mc.hitResult instanceof EntityHitResult hit ? hit.getEntity() : null;

        if (Modules.HITBOXES.enabled) {
            boolean mobs = Modules.HITBOXES.s(4).value > 0;
            int alpha = (int) Modules.HITBOXES.s(2).value;
            float width = Modules.HITBOXES.s(3).value;
            for (Entity e : level.entitiesForRendering()) {
                if (e == player || e.isInvisible() || e.isSpectator()) continue;
                if (!(e instanceof Player) && !(mobs && e instanceof LivingEntity)) continue;
                if (e.distanceToSqr(player) > 64 * 64) continue;
                int rgb = e == aimed && e instanceof Player ? Modules.HITBOXES.s(1).rgb() : Modules.HITBOXES.s(0).rgb();
                AABB box = e.getBoundingBox().move(e.getPosition(partial).subtract(e.position()));
                Gizmos.cuboid(box, GizmoStyle.strokeAndFill(argb(230, rgb), width, argb(alpha, rgb)));
            }
        }

        if (Modules.TARGET.enabled && Modules.TARGET.s(1).value == 0 && aimed instanceof Player && !aimed.isInvisible()) {
            double phase = (System.currentTimeMillis() % 1600L) / 1600.0 * Math.PI * 2;
            Vec3 base = aimed.getPosition(partial);
            double y = (Math.sin(phase) + 1) / 2 * aimed.getBbHeight();
            circle(base.add(0, y, 0), aimed.getBbWidth() * 0.95, argb(255, Modules.TARGET.s(0).rgb()), 3f);
        }

        if (Modules.HAT.enabled && !firstPerson && !player.isInvisible()) {
            Vec3 head = player.getPosition(partial).add(0, player.getEyeHeight() + 0.25, 0);
            double radius = Modules.HAT.s(1).value;
            int rgb = Modules.HAT.s(0).rgb();
            Vec3 top = head.add(0, radius * 0.55, 0);
            for (int i = 0; i < 48; i++) {
                double a = i / 48.0 * Math.PI * 2;
                Vec3 edge = head.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
                Gizmos.line(top, edge, argb(150, rgb), 3f);
            }
            circle(head, radius, argb(255, rgb), 3f);
        }

        int ringColor = Modules.JUMP.s(0).rgb();
        for (Ring r : RINGS) {
            float t = Math.min(1f, (r.age + partial) / 16f);
            circle(r.center, t * Modules.JUMP.s(1).value, argb((int) (255 * (1 - t)), ringColor), 4f);
        }

        int trailColor = Modules.TRAIL.s(0).rgb();
        for (int i = 1; i < TRAIL.size(); i++) {
            Gizmos.line(TRAIL.get(i - 1), TRAIL.get(i), argb(255 * i / TRAIL.size(), trailColor), 5f);
        }

        int sparkColor = Modules.HITS.s(0).rgb();
        int snowColor = Modules.SNOW.s(0).rgb();
        for (Particle p : PARTICLES) {
            Vec3 pos = p.old.lerp(p.pos, partial);
            if (p.snow) Gizmos.point(pos, argb(220, snowColor), 4f);
            else Gizmos.point(pos, argb(255 - 200 * p.age / p.life, sparkColor), 6f);
        }
    }

    static void circle(Vec3 center, double radius, int color, float width) {
        Vec3 previous = center.add(radius, 0, 0);
        for (int i = 1; i <= 40; i++) {
            double a = i / 40.0 * Math.PI * 2;
            Vec3 next = center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            Gizmos.line(previous, next, color, width);
            previous = next;
        }
    }
}
