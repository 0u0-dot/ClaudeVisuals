package com.claudevisuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MenuScreen extends Screen {
    private static final int ACCENT = 0xFFD97757, PANEL = 0xF0141419, SIDE = 0xF01B1B22,
            CARD = 0xFF23232C, HOVER = 0xFF2E2E39, TEXT = 0xFFFFFFFF, MUTED = 0xFF9A9AA8;
    private static final int SIDEBAR = 92, CARD_H = 34, ROW_H = 20;

    private int left, top, w, h;
    private String category = Modules.CATEGORIES[0];
    private String query = "";
    private Modules.Module opened;
    private int scroll;

    public MenuScreen() {
        super(Component.literal("Claude Visuals"));
    }

    @Override
    protected void init() {
        w = Math.min(width - 16, 440);
        h = Math.min(height - 16, 260);
        left = (width - w) / 2;
        top = (height - h) / 2;
        EditBox search = new EditBox(font, left + SIDEBAR + 10, top + 10, w - SIDEBAR - 20, 16,
                Component.literal("Поиск"));
        search.setHint(Component.literal("Поиск..."));
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            opened = null;
            scroll = 0;
        });
        addRenderableWidget(search);
    }

    private List<Modules.Module> visible() {
        List<Modules.Module> list = new ArrayList<>();
        String q = query.toLowerCase(Locale.ROOT);
        for (Modules.Module m : Modules.ALL) {
            boolean inCategory = category.equals(Modules.CATEGORIES[0]) || m.category.equals(category);
            boolean found = q.isEmpty() || m.name.toLowerCase(Locale.ROOT).contains(q);
            if (q.isEmpty() ? inCategory : found) list.add(m);
        }
        return list;
    }

    private int areaX() { return left + SIDEBAR + 10; }
    private int areaY() { return top + 34; }
    private int areaW() { return w - SIDEBAR - 20; }
    private int areaH() { return h - 42; }
    private int cardW() { return (areaW() - 6) / 2; }

    private int maxScroll() {
        int content = opened != null ? 24 + opened.settings.size() * (ROW_H + 4)
                : (visible().size() + 1) / 2 * (CARD_H + 6);
        return Math.max(0, content - areaH());
    }

    private static boolean inside(double mx, double my, int x, int y, int width, int height) {
        return mx >= x && mx < x + width && my >= y && my < y + height;
    }

    // Свой фон без размытия
    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        g.fill(0, 0, width, height, 0x80000000);
        g.fill(left, top, left + w, top + h, PANEL);
        g.fill(left, top, left + SIDEBAR, top + h, SIDE);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int mx = g.mouseX(), my = g.mouseY();

        g.text(font, "Claude", left + 10, top + 10, ACCENT);
        g.text(font, "Visuals", left + 10, top + 21, TEXT);
        for (int i = 0; i < Modules.CATEGORIES.length; i++) {
            int y = top + 40 + i * 20;
            boolean selected = Modules.CATEGORIES[i].equals(category);
            if (selected || inside(mx, my, left + 4, y, SIDEBAR - 8, 17)) {
                g.fill(left + 4, y, left + SIDEBAR - 4, y + 17, selected ? HOVER : CARD);
            }
            if (selected) g.fill(left + 4, y, left + 6, y + 17, ACCENT);
            g.text(font, Modules.CATEGORIES[i], left + 12, y + 5, selected ? TEXT : MUTED);
        }

        int by = top + h - 22;
        g.fill(left + 4, by, left + SIDEBAR - 4, by + 17, inside(mx, my, left + 4, by, SIDEBAR - 8, 17) ? HOVER : CARD);
        g.centeredText(font, "Двигать HUD", left + SIDEBAR / 2, by + 5, ACCENT);

        g.enableScissor(areaX(), areaY(), areaX() + areaW(), areaY() + areaH());
        if (opened == null) cards(g, mx, my);
        else settings(g, mx, my);
        g.disableScissor();
    }

    private void cards(GuiGraphicsExtractor g, int mx, int my) {
        List<Modules.Module> list = visible();
        for (int i = 0; i < list.size(); i++) {
            Modules.Module m = list.get(i);
            int x = areaX() + (i % 2) * (cardW() + 6);
            int y = areaY() + (i / 2) * (CARD_H + 6) - scroll;
            g.fill(x, y, x + cardW(), y + CARD_H, inside(mx, my, x, y, cardW(), CARD_H) ? HOVER : CARD);
            g.enableScissor(x, y, x + cardW() - 30, y + CARD_H);
            g.text(font, m.name, x + 6, y + 6, m.enabled ? TEXT : MUTED);
            g.text(font, m.description, x + 6, y + 20, MUTED);
            g.disableScissor();
            int tx = x + cardW() - 26, ty = y + 6;
            g.fill(tx, ty, tx + 20, ty + 10, m.enabled ? ACCENT : 0xFF4A4A55);
            int knob = m.enabled ? tx + 11 : tx + 1;
            g.fill(knob, ty + 1, knob + 8, ty + 9, TEXT);
            g.text(font, "•••", x + cardW() - 24, y + 21, MUTED);
        }
    }

    private void settings(GuiGraphicsExtractor g, int mx, int my) {
        int y = areaY() - scroll;
        g.text(font, "< Назад", areaX(), y + 5, ACCENT);
        g.text(font, opened.name, areaX() + 56, y + 5, TEXT);
        y += 24;
        for (Modules.Setting s : opened.settings) {
            g.fill(areaX(), y, areaX() + areaW(), y + ROW_H,
                    inside(mx, my, areaX(), y, areaW(), ROW_H) ? HOVER : CARD);
            g.text(font, s.name, areaX() + 6, y + 6, TEXT);
            int textX = areaX() + areaW() - font.width(s.text()) - 8;
            g.text(font, s.text(), textX, y + 6, ACCENT);
            if (s.color) g.fill(textX - 16, y + 5, textX - 6, y + 15, 0xFF000000 | s.rgb());
            y += ROW_H + 4;
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        boolean leftButton = event.button() == InputConstants.MOUSE_BUTTON_LEFT;

        for (int i = 0; i < Modules.CATEGORIES.length; i++) {
            if (inside(mx, my, left + 4, top + 40 + i * 20, SIDEBAR - 8, 17)) {
                category = Modules.CATEGORIES[i];
                opened = null;
                scroll = 0;
                return true;
            }
        }
        if (inside(mx, my, left + 4, top + h - 22, SIDEBAR - 8, 17)) {
            minecraft.gui.setScreen(new HudEditScreen());
            return true;
        }
        if (inside(mx, my, areaX(), areaY(), areaW(), areaH())) {
            if (opened == null) {
                List<Modules.Module> list = visible();
                for (int i = 0; i < list.size(); i++) {
                    int x = areaX() + (i % 2) * (cardW() + 6);
                    int y = areaY() + (i / 2) * (CARD_H + 6) - scroll;
                    if (!inside(mx, my, x, y, cardW(), CARD_H)) continue;
                    boolean dots = inside(mx, my, x + cardW() - 30, y + 18, 30, CARD_H - 18);
                    if (!leftButton || dots) {
                        opened = list.get(i);
                        scroll = 0;
                    } else {
                        list.get(i).enabled = !list.get(i).enabled;
                        Combat.notify(list.get(i).name + (list.get(i).enabled ? ": вкл" : ": выкл"));
                        Modules.save();
                    }
                    return true;
                }
            } else {
                int y = areaY() - scroll;
                if (inside(mx, my, areaX(), y, 50, 20)) {
                    opened = null;
                    scroll = 0;
                    return true;
                }
                y += 24;
                for (Modules.Setting s : opened.settings) {
                    if (inside(mx, my, areaX(), y, areaW(), ROW_H)) {
                        s.cycle(leftButton ? 1 : -1);
                        Modules.save();
                        return true;
                    }
                    y += ROW_H + 4;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        scroll = (int) Math.max(0, Math.min(maxScroll(), scroll - scrollY * 20));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (ClaudeVisuals.menuKey.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
