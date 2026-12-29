package com.claudevisuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;

public class ClaudeVisuals implements ClientModInitializer {
    public static KeyMapping menuKey, zoomKey;

    @Override
    public void onInitializeClient() {
        Modules.load();

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("claudevisuals", "main"));
        menuKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.claudevisuals.menu", InputConstants.KEY_RSHIFT, category));

        zoomKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.claudevisuals.zoom", InputConstants.KEY_C, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) {
                if (client.gui.screen() == null) client.gui.setScreen(new MenuScreen());
            }
            WorldFx.tick(client);
            Combat.tick(client);
        });

        LevelRenderEvents.COLLECT_SUBMITS.register(SkyRender::submit);
        LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
            WorldFx.render();
            Extras.render();
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("claudevisuals", "hud"), Hud::draw);
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> graphics -> {
            if (Hud.customCrosshair()) Hud.drawCrosshair(graphics);
            else original.extractRenderState(graphics);
        });

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide() && !player.isSpectator()) {
                WorldFx.onHit(entity);
                Combat.onHit(entity);
            }
            return InteractionResult.PASS;
        });
    }
}
