package com.claudevisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Состояние для PvP-помощника. Только показывает информацию, за игрока ничего не делает. */
public final class Combat {
    public record Note(String text, long time) {
    }

    public static final List<Note> NOTES = new ArrayList<>();
    public static long lastHit;
    public static int combo;
    private static final Map<LivingEntity, Integer> HIT_TARGETS = new HashMap<>();
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final boolean[] WARNED = new boolean[4];
    private static int totems = -1;
    private static Integer savedFov;

    public static void notify(String text) {
        if (!Modules.NOTIFY.enabled) return;
        NOTES.add(new Note(text, System.currentTimeMillis()));
        while (NOTES.size() > 4) NOTES.remove(0);
    }

    public static int count(LocalPlayer player, Item item) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }

    public static void onHit(Entity target) {
        lastHit = System.currentTimeMillis();
        combo++;
        if (target instanceof LivingEntity living) HIT_TARGETS.put(living, 100);
        Extras.bubble(target);
        LocalPlayer player = Minecraft.getInstance().player;
        if (Modules.HIT_SOUND.enabled && player != null) {
            SoundEvent[] sounds = {SoundEvents.EXPERIENCE_ORB_PICKUP, SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundEvents.ARROW_HIT_PLAYER};
            player.playSound(sounds[(int) Modules.HIT_SOUND.s(0).value], Modules.HIT_SOUND.s(1).value, 1f);
        }
    }

    public static void tick(Minecraft mc) {
        zoom(mc);
        LocalPlayer player = mc.player;
        if (mc.level == null || player == null) {
            HIT_TARGETS.clear();
            totems = -1;
            combo = 0;
            return;
        }
        if (player.hurtTime > 0) combo = 0;

        HIT_TARGETS.entrySet().removeIf(entry -> {
            LivingEntity target = entry.getKey();
            if (target.level() != mc.level) return true;
            if (target.isDeadOrDying()) {
                Extras.kill(target);
                notify("Цель повержена: " + target.getName().getString());
                return true;
            }
            entry.setValue(entry.getValue() - 1);
            return entry.getValue() <= 0;
        });

        int now = count(player, Items.TOTEM_OF_UNDYING);
        if (totems > 0 && now < totems) notify("Тотемов осталось: " + now);
        totems = now;

        for (int i = 0; i < ARMOR.length; i++) {
            ItemStack stack = player.getItemBySlot(ARMOR[i]);
            boolean low = stack.isDamageableItem()
                    && stack.getMaxDamage() - stack.getDamageValue() < stack.getMaxDamage() / 10;
            if (low && !WARNED[i]) notify("Ломается: " + stack.getHoverName().getString());
            WARNED[i] = low;
        }
    }

    private static void zoom(Minecraft mc) {
        boolean wanted = Modules.ZOOM.enabled && ClaudeVisuals.zoomKey.isDown() && mc.gui.screen() == null;
        if (wanted && savedFov == null) {
            savedFov = mc.options.fov().get();
            mc.options.fov().set(30);
        } else if (!wanted && savedFov != null) {
            mc.options.fov().set(savedFov);
            savedFov = null;
        }
    }
}
