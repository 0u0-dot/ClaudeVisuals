package com.claudevisuals;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Клик берёт элемент, второй клик кладёт. */
public class HudEditScreen extends Screen {
    private Modules.Module held;
    private int offsetX, offsetY;

    public HudEditScreen() {
        super(Component.literal("HUD"));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        g.fill(0, 0, width, height, 0x60000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        if (minecraft.player == null) return;
        if (held != null) {
            int[] b = Hud.BOUNDS.get(held);
            held.x = fraction(g.mouseX() - offsetX, width - b[2] - 6);
            held.y = fraction(g.mouseY() - offsetY, height - b[3] - 6);
        }
        for (Modules.Module m : Hud.ELEMENTS) {
            if (!m.enabled) continue;
            Hud.element(g, minecraft, m, true);
            int[] b = Hud.BOUNDS.get(m);
            if (b == null) continue;
            int color = m == held ? 0xFFD97757 : 0x80FFFFFF;
            g.fill(b[0] - 1, b[1] - 1, b[0] + b[2] + 1, b[1], color);
            g.fill(b[0] - 1, b[1] + b[3], b[0] + b[2] + 1, b[1] + b[3] + 1, color);
            g.fill(b[0] - 1, b[1], b[0], b[1] + b[3], color);
            g.fill(b[0] + b[2], b[1], b[0] + b[2] + 1, b[1] + b[3], color);
        }
        g.centeredText(font, "Клик: взять и поставить. Esc: готово", width / 2, height / 2 - 30, 0xFFFFFFFF);
    }

    private static float fraction(int position, int range) {
        return range <= 0 ? 0 : Math.max(0, Math.min(1, (position - 3f) / range));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (held != null) {
            held = null;
            Modules.save();
            return true;
        }
        for (Modules.Module m : Hud.ELEMENTS) {
            int[] b = Hud.BOUNDS.get(m);
            if (m.enabled && b != null && event.x() >= b[0] && event.x() < b[0] + b[2]
                    && event.y() >= b[1] && event.y() < b[1] + b[3]) {
                held = m;
                offsetX = (int) event.x() - b[0];
                offsetY = (int) event.y() - b[1];
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        Modules.save();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
