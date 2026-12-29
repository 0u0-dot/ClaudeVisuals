package com.claudevisuals.mixin;

import com.claudevisuals.Sky;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Подменяет только то, что видит камера: небо, туман, солнце. Сервер об этом не знает. */
@Mixin(EnvironmentAttributeProbe.class)
public class AttributeProbeMixin {
    @Inject(method = "getValue", at = @At("RETURN"), cancellable = true, require = 0)
    private void claudevisuals$override(CallbackInfoReturnable<Object> cir,
                                        @Local(argsOnly = true) EnvironmentAttribute<?> attribute) {
        Object original = cir.getReturnValue();
        Object replaced = Sky.override(attribute, original);
        if (replaced != original) cir.setReturnValue(replaced);
    }
}
