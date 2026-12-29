package com.claudevisuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.effect.MobEffects;

/** Своя небесная сфера вокруг камеры. Не зависит от измерения, поэтому работает в любом мире. */
public final class SkyRender {
    private static final float[] SPEED = {0f, 0.004f, 0.015f};

    public static void submit(LevelSubmitContext context) {
        if (!Modules.SKY.enabled) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (mc.level == null || player == null) return;
        // под водой, в лаве и при слепоте небо не рисуем
        if (player.isUnderWater() || player.isInLava() || player.hasEffect(MobEffects.BLINDNESS)
                || player.hasEffect(MobEffects.DARKNESS)) return;

        // дальше любого ландшафта, но в пределах дальней плоскости камеры
        float radius = Math.max(256, mc.options.getEffectiveRenderDistance() * 32);
        float time = (System.currentTimeMillis() % 3_600_000L) / 1000f;
        int style = (int) Modules.SKY.s(0).value;
        int top = Modules.SKY.s(1).rgb(), horizon = Modules.SKY.s(2).rgb();
        float spin = time * SPEED[(int) Modules.SKY.s(3).value];

        PoseStack poseStack = context.poseStack();
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.debugFilledBox(),
                (pose, buffer) -> SkyArt.emit((scale, points, colors) -> {
                    // обе стороны, чтобы отсечение граней не спрятало небо изнутри
                    for (int k = 0; k < 4; k++) vertex(pose, buffer, points, colors, k, radius * scale);
                    for (int k = 3; k >= 0; k--) vertex(pose, buffer, points, colors, k, radius * scale);
                }, style, top, horizon, time, spin));
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float[] p, int[] c, int k, float r) {
        buffer.addVertex(pose, p[k * 3] * r, p[k * 3 + 1] * r, p[k * 3 + 2] * r).setColor(0xFF000000 | c[k]);
    }
}
