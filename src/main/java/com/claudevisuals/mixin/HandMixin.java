package com.claudevisuals.mixin;

import com.claudevisuals.Modules;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Сдвигает и масштабирует предмет в руке. На дальность и удары не влияет. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class HandMixin {
    @Inject(method = "applyItemArmTransform", at = @At("RETURN"), require = 0)
    private void claudevisuals$hands(CallbackInfo ci, @Local(argsOnly = true) PoseStack poseStack,
                                     @Local(argsOnly = true) HumanoidArm arm) {
        if (!Modules.HANDS.enabled) return;
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        poseStack.translate(side * Modules.HANDS.s(0).value, Modules.HANDS.s(1).value, -Modules.HANDS.s(2).value);
        poseStack.mulPose(Axis.ZP.rotationDegrees(side * Modules.HANDS.s(4).value));
        float scale = Modules.HANDS.s(3).value;
        poseStack.scale(scale, scale, scale);
    }
}
