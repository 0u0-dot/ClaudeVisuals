package com.claudevisuals;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Hud {
    private static final int BG = 0xB0101016, WHITE = 0xFFFFFFFF, MUTED = 0xFFA8A8B8;
    private static final EquipmentSlot[] GEAR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
    public static final List<Modules.Module> ELEMENTS = List.of(Modules.INFO, Modules.STATS, Modules.POTIONS,
            Modules.ARMOR, Modules.COOLDOWNS, Modules.COUNTERS, Modules.INVENTORY, Modules.TARGET_HUD, Modules.KEYS);
    /** Последние прямоугольники элементов: x, y, ширина, высота. */
    public static final Map<Modules.Module, int[]> BOUNDS = new HashMap<>();

    private static long second;
    private static int frames, fps;
    private static final List<Long> CLICKS = new ArrayList<>(), RIGHT_CLICKS = new ArrayList<>();
    private static boolean attackDown, useDown;
    private static LivingEntity target;
    private static long targetSeen;
    private static float shownHealth;

    public static boolean customCrosshair() {
        return Modules.CROSSHAIR.enabled && Minecraft.getInstance().options.getCameraType().isFirstPerson();
    }

    public static void drawCrosshair(GuiGraphicsExtractor g) {
        int x = g.guiWidth() / 2, y = g.guiHeight() / 2;
        int color = 0xFF000000 | Modules.CROSSHAIR.s(0).rgb();
        int length = (int) Modules.CROSSHAIR.s(1).value, gap = (int) Modules.CROSSHAIR.s(2).value;
        g.fill(x - gap - length, y, x - gap, y + 1, color);
        g.fill(x + gap + 1, y, x + gap + length + 1, y + 1, color);
        g.fill(x, y - gap - length, x + 1, y - gap, color);
        g.fill(x, y + gap + 1, x + 1, y + gap + length + 1, color);
    }

    public static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.screen() instanceof HudEditScreen) return;
        countFrame(mc);
        overlays(g, mc.player);
        for (Modules.Module m : ELEMENTS) {
            if (m.enabled) element(g, mc, m, false);
        }
        moduleList(g, mc);
        notes(g, mc);
    }

    private static void countFrame(Minecraft mc) {
        frames++;
        long now = System.currentTimeMillis();
        if (now / 1000 != second) {
            second = now / 1000;
            fps = frames;
            frames = 0;
        }
        boolean attack = mc.options.keyAttack.isDown(), use = mc.options.keyUse.isDown();
        if (attack && !attackDown) CLICKS.add(now);
        if (use && !useDown) RIGHT_CLICKS.add(now);
        attackDown = attack;
        useDown = use;
        CLICKS.removeIf(t -> now - t > 1000);
        RIGHT_CLICKS.removeIf(t -> now - t > 1000);
    }

    /** Ставит элемент по сохранённым долям экрана и возвращает левый верхний угол. */
    private static int[] place(GuiGraphicsExtractor g, Modules.Module m, int w, int h) {
        int x = 3 + Math.round(m.x * Math.max(0, g.guiWidth() - w - 6));
        int y = 3 + Math.round(m.y * Math.max(0, g.guiHeight() - h - 6));
        BOUNDS.put(m, new int[]{x, y, w, h});
        return new int[]{x, y};
    }

    private static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, Modules.Module m) {
        // срезанные уголки вместо прямых
        g.fill(x + 1, y, x + w - 1, y + h, BG);
        g.fill(x, y + 1, x + 1, y + h - 1, BG);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, BG);
        g.fill(x + 2, y, x + w - 2, y + 1, 0xFF000000 | m.s(0).rgb());
    }

    private static void list(GuiGraphicsExtractor g, Font font, Modules.Module m, String title, List<String> lines) {
        int w = font.width(title);
        for (String line : lines) w = Math.max(w, font.width(line));
        w += 10;
        int h = 15 + lines.size() * 10;
        int[] p = place(g, m, w, h);
        panel(g, p[0], p[1], w, h, m);
        g.text(font, title, p[0] + 5, p[1] + 4, 0xFF000000 | m.s(0).rgb());
        for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), p[0] + 5, p[1] + 14 + i * 10, WHITE);
    }

    public static void element(GuiGraphicsExtractor g, Minecraft mc, Modules.Module m, boolean preview) {
        LocalPlayer player = mc.player;
        Font font = mc.font;
        if (m == Modules.INFO) {
            list(g, font, m, "Claude Visuals", List.of(fps + " FPS  " + (int) Math.floor(player.getX()) + " "
                    + (int) Math.floor(player.getY()) + " " + (int) Math.floor(player.getZ())));
        } else if (m == Modules.STATS) {
            PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(player.getUUID());
            double speed = Math.hypot(player.getX() - player.xo, player.getZ() - player.zo) * 20;
            list(g, font, m, "Статистика", List.of("CPS: " + CLICKS.size() + " | " + RIGHT_CLICKS.size(),
                    "Пинг: " + (info == null ? 0 : info.getLatency()) + " мс",
                    "Скорость: " + String.format("%.1f", speed) + " б/с", "Комбо: " + Combat.combo));
        } else if (m == Modules.POTIONS) {
            List<String> lines = new ArrayList<>();
            for (MobEffectInstance effect : player.getActiveEffects()) {
                int seconds = effect.getDuration() / 20;
                String time = effect.isInfiniteDuration() ? "∞" : seconds / 60 + ":" + String.format("%02d", seconds % 60);
                String level = effect.getAmplifier() > 0 ? " " + (effect.getAmplifier() + 1) : "";
                lines.add(effect.getEffect().value().getDisplayName().getString() + level + "  " + time);
            }
            if (preview && lines.isEmpty()) lines.add("Скорость 2  1:30");
            if (!lines.isEmpty()) list(g, font, m, "Зелья", lines);
        } else if (m == Modules.ARMOR) {
            gear(g, mc, m, preview);
        } else if (m == Modules.COOLDOWNS) {
            cooldowns(g, mc, m, preview);
        } else if (m == Modules.COUNTERS) {
            counters(g, mc, m);
        } else if (m == Modules.INVENTORY) {
            int[] p = place(g, m, 166, 58);
            panel(g, p[0], p[1], 166, 58, m);
            for (int i = 0; i < 27; i++) {
                ItemStack stack = player.getInventory().getItem(9 + i);
                if (stack.isEmpty()) continue;
                int x = p[0] + 2 + (i % 9) * 18, y = p[1] + 3 + (i / 9) * 18;
                g.item(stack, x, y);
                g.itemDecorations(font, stack, x, y);
            }
        } else if (m == Modules.TARGET_HUD) {
            targetHud(g, mc, m, preview);
        } else if (m == Modules.KEYS) {
            int[] p = place(g, m, 64, 64);
            key(g, mc, mc.options.keyUp, "W", p[0] + 22, p[1], 20);
            key(g, mc, mc.options.keyLeft, "A", p[0], p[1] + 22, 20);
            key(g, mc, mc.options.keyDown, "S", p[0] + 22, p[1] + 22, 20);
            key(g, mc, mc.options.keyRight, "D", p[0] + 44, p[1] + 22, 20);
            key(g, mc, mc.options.keyAttack, "ЛКМ", p[0], p[1] + 44, 31);
            key(g, mc, mc.options.keyUse, "ПКМ", p[0] + 33, p[1] + 44, 31);
        }
    }

    private static void gear(GuiGraphicsExtractor g, Minecraft mc, Modules.Module m, boolean preview) {
        List<ItemStack> stacks = new ArrayList<>();
        for (EquipmentSlot slot : GEAR) {
            ItemStack stack = mc.player.getItemBySlot(slot);
            if (!stack.isEmpty()) stacks.add(stack);
        }
        if (stacks.isEmpty()) {
            if (!preview) return;
            stacks.add(new ItemStack(Items.TOTEM_OF_UNDYING));
        }
        int w = stacks.size() * 22 + 4;
        int[] p = place(g, m, w, 32);
        panel(g, p[0], p[1], w, 32, m);
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = stacks.get(i);
            int x = p[0] + 5 + i * 22;
            g.item(stack, x, p[1] + 3);
            if (stack.isDamageableItem()) {
                int percent = 100 * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage();
                int color = percent > 50 ? 0xFF5CE06A : percent > 20 ? 0xFFFFD83D : 0xFFFF4040;
                g.centeredText(mc.font, percent + "%", x + 8, p[1] + 21, color);
            } else {
                g.centeredText(mc.font, String.valueOf(stack.getCount()), x + 8, p[1] + 21, WHITE);
            }
        }
    }

    private static void cooldowns(GuiGraphicsExtractor g, Minecraft mc, Modules.Module m, boolean preview) {
        Map<String, Float> active = new java.util.LinkedHashMap<>();
        Map<String, ItemStack> icons = new HashMap<>();
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            float left = mc.player.getCooldowns().getCooldownPercent(stack, 0f);
            if (left <= 0) continue;
            String name = stack.getItem().getDescriptionId();
            active.put(name, left);
            icons.put(name, stack);
        }
        if (preview && active.isEmpty()) {
            active.put("preview", 0.6f);
            icons.put("preview", new ItemStack(Items.ENDER_PEARL));
        }
        if (active.isEmpty()) return;
        int w = active.size() * 22 + 4;
        int[] p = place(g, m, w, 26);
        panel(g, p[0], p[1], w, 26, m);
        int x = p[0] + 5;
        for (Map.Entry<String, Float> entry : active.entrySet()) {
            g.item(icons.get(entry.getKey()), x, p[1] + 3);
            g.fill(x, p[1] + 21, x + 16, p[1] + 23, 0xFF30303A);
            g.fill(x, p[1] + 21, x + (int) (16 * entry.getValue()), p[1] + 23, 0xFF000000 | m.s(0).rgb());
            x += 22;
        }
    }

    private static void counters(GuiGraphicsExtractor g, Minecraft mc, Modules.Module m) {
        ItemStack[] stacks = {new ItemStack(Items.TOTEM_OF_UNDYING), new ItemStack(Items.ENCHANTED_GOLDEN_APPLE),
                new ItemStack(Items.GOLDEN_APPLE), new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.ARROW)};
        int[] p = place(g, m, 5 * 24 + 4, 30);
        panel(g, p[0], p[1], 5 * 24 + 4, 30, m);
        for (int i = 0; i < stacks.length; i++) {
            int x = p[0] + 6 + i * 24;
            int count = Combat.count(mc.player, stacks[i].getItem());
            g.item(stacks[i], x, p[1] + 3);
            g.centeredText(mc.font, String.valueOf(count), x + 8, p[1] + 20, count == 0 ? MUTED : WHITE);
        }
    }

    private static void targetHud(GuiGraphicsExtractor g, Minecraft mc, Modules.Module m, boolean preview) {
        long now = System.currentTimeMillis();
        // цель берётся только из того, на что наведён прицел в пределах удара
        if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity living
                && !living.isInvisible()) {
            if (living != target) shownHealth = living.getHealth();
            target = living;
            targetSeen = now;
        }
        LivingEntity shown = now - targetSeen < 1500 && target != null && !target.isInvisible() ? target : null;
        if (shown == null && preview) shown = mc.player;
        if (shown == null) return;

        float health = shown.getHealth() + shown.getAbsorptionAmount();
        float max = Math.max(1, shown.getMaxHealth());
        shownHealth += (health - shownHealth) * 0.15f;
        int w = 132, h = 46;
        int[] p = place(g, m, w, h);
        panel(g, p[0], p[1], w, h, m);
        g.text(mc.font, shown.getName().getString(), p[0] + 6, p[1] + 5, WHITE);
        String hp = String.format("%.1f HP", health);
        g.text(mc.font, hp, p[0] + w - mc.font.width(hp) - 6, p[1] + 16, MUTED);
        g.fill(p[0] + 6, p[1] + 17, p[0] + 80, p[1] + 23, 0xFF30303A);
        float part = Math.max(0, Math.min(1, shownHealth / max));
        int color = part > 0.5f ? 0xFF5CE06A : part > 0.25f ? 0xFFFFD83D : 0xFFFF4040;
        g.fill(p[0] + 6, p[1] + 17, p[0] + 6 + (int) (74 * part), p[1] + 23, color);
        for (int i = 0; i < GEAR.length; i++) {
            ItemStack stack = shown.getItemBySlot(GEAR[i]);
            if (stack.isEmpty()) continue;
            g.item(stack, p[0] + 6 + i * 18, p[1] + 27);
        }
    }

    private static void overlays(GuiGraphicsExtractor g, LocalPlayer player) {
        int w = g.guiWidth(), h = g.guiHeight();
        if (Modules.LOW_HP.enabled && player.getHealth() > 0 && player.getHealth() <= Modules.LOW_HP.s(0).value) {
            double pulse = 0.7 + 0.3 * Math.sin(System.currentTimeMillis() / 160.0);
            for (int i = 0; i < 14; i++) {
                int color = (int) ((14 - i) * 9 * pulse) << 24 | 0xE01010;
                int a = i * 2, b = a + 2;
                g.fill(a, a, w - a, b, color);
                g.fill(a, h - b, w - a, h - a, color);
                g.fill(a, b, b, h - b, color);
                g.fill(w - b, b, w - a, h - b, color);
            }
        }
        if (Modules.HIT_MARKER.enabled && System.currentTimeMillis() - Combat.lastHit < 220) {
            int color = 0xFF000000 | Modules.HIT_MARKER.s(0).rgb();
            for (int i = 4; i < 9; i++) {
                for (int sx = -1; sx <= 1; sx += 2) {
                    for (int sy = -1; sy <= 1; sy += 2) {
                        int x = w / 2 + sx * i, y = h / 2 + sy * i;
                        g.fill(x, y, x + 1, y + 1, color);
                    }
                }
            }
        }
    }

    private static void moduleList(GuiGraphicsExtractor g, Minecraft mc) {
        if (!Modules.INFO.enabled || Modules.INFO.s(1).value == 0) return;
        Font font = mc.font;
        List<String> names = new ArrayList<>();
        for (Modules.Module m : Modules.ALL) {
            if (m.enabled && !ELEMENTS.contains(m)) names.add(m.name);
        }
        names.sort((a, b) -> font.width(b) - font.width(a));
        int y = 3;
        for (String name : names) {
            if (y > g.guiHeight() / 2) break;
            int x = g.guiWidth() - font.width(name) - 6;
            g.fill(x - 3, y, g.guiWidth() - 2, y + 11, BG);
            g.fill(g.guiWidth() - 2, y, g.guiWidth(), y + 11, 0xFF000000 | Modules.INFO.s(0).rgb());
            g.text(font, name, x, y + 2, WHITE);
            y += 11;
        }
    }

    private static void notes(GuiGraphicsExtractor g, Minecraft mc) {
        long now = System.currentTimeMillis();
        Combat.NOTES.removeIf(n -> now - n.time() > 2500);
        int y = g.guiHeight() - 40;
        for (Combat.Note note : Combat.NOTES) {
            int w = mc.font.width(note.text()) + 14;
            float slide = Math.min(1, Math.min(now - note.time(), 2500 - (now - note.time())) / 180f);
            int x = g.guiWidth() - (int) (w * slide) - 2;
            panel(g, x, y, w, 17, Modules.NOTIFY);
            g.text(mc.font, note.text(), x + 7, y + 5, WHITE);
            y -= 20;
        }
    }

    private static void key(GuiGraphicsExtractor g, Minecraft mc, KeyMapping key, String label, int x, int y, int w) {
        boolean down = key.isDown();
        g.fill(x, y, x + w, y + 20, down ? 0xD0000000 | Modules.KEYS.s(0).rgb() : BG);
        g.centeredText(mc.font, label, x + w / 2, y + 6, WHITE);
    }
}
