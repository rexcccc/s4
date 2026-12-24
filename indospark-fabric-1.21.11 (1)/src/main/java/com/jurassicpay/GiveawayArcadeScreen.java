package com.jurassicpay;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Dedicated floating screen listing all 20 Giveaway Arcade games split into 4 categories
 * (Races, Survival, Luck, Battles), plus a live !join <ign> player skin strip with floating nametags.
 */
public class GiveawayArcadeScreen extends Screen {
    private record HitRect(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private final Screen parent;
    private GiveawayManager.Category filter = GiveawayManager.Category.ALL;
    private final List<HitRect> hitboxes = new ArrayList<>();

    public GiveawayArcadeScreen(Screen parent) {
        super(Component.literal("Giveaway Arcade"));
        this.parent = parent;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        for (int i = hitboxes.size() - 1; i >= 0; i--) {
            HitRect hr = hitboxes.get(i);
            if (hr.contains(mx, my)) {
                hr.action().run();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        hitboxes.clear();
        Theme.SquadTheme th = Theme.active();
        GiveawayManager gm = GiveawayManager.get();

        g.fill(0, 0, width, height, 0x99000000);
        int ww = Math.max(420, Math.min(640, Math.round(width * 0.90f)));
        int wh = Math.max(260, Math.min(410, Math.round(height * 0.90f)));
        int wx = (width - ww) / 2;
        int wy = (height - wh) / 2;

        g.fill(wx + 3, wy + 3, wx + ww + 3, wy + wh + 3, 0x88000000);
        g.fill(wx, wy, wx + ww, wy + wh, th.bg);
        drawBorder(g, wx, wy, ww, wh, th.accent);

        // Header
        g.fill(wx + 1, wy + 1, wx + ww - 1, wy + 24, th.panel);
        g.fill(wx + 1, wy + 24, wx + ww - 1, wy + 25, th.accent);
        drawPill(g, wx + 8, wy + 4, 48, 16, "← Back", th.sparkBg, th.accent, th.accent, () -> minecraft.setScreen(parent));
        g.drawString(font, "GIVEAWAY ARCADE  •  20 GAMES", wx + 64, wy + 8, Theme.AMBER_GOLD, false);
        String skinHint = gm.entrants.size() + " skin(s) ready";
        g.drawString(font, skinHint, wx + ww - font.width(skinHint) - 10, wy + 8, th.muted, false);

        // Category pills + Live !join <ign> skin strip
        int barY = wy + 30;
        int cx = wx + 10;
        for (GiveawayManager.Category cat : GiveawayManager.Category.values()) {
            boolean sel = (cat == filter);
            int count = GiveawayManager.GameMode.byCategory(cat).size();
            String lbl = cat.label + " (" + count + ")";
            int pw = Math.max(42, font.width(lbl) + 12);
            drawPill(g, cx, barY, pw, 16, lbl, sel ? cat.color : th.panel, sel ? 0xFF0A1016 : cat.color, cat.color, () -> filter = cat);
            cx += pw + 4;
        }

        // Skin preview heads right side of filter bar
        int maxSkins = Math.min(5, gm.entrants.size());
        int sx = wx + ww - 14 - maxSkins * 32;
        if (sx > cx + 8) {
            for (int i = 0; i < maxSkins; i++) {
                String ign = gm.entrants.get(i);
                String shortName = ign.length() > 6 ? ign.substring(0, 6) : ign;
                g.drawString(font, shortName, sx + 8 - font.width(shortName) / 2, barY - 2, Theme.CREAM_TEXT, false);
                gm.drawSkinHead(g, ign, sx, barY + 7, 2);
                sx += 32;
            }
        }

        // Game grid (4 columns when ALL, or 2 columns when filtered)
        int gridX = wx + 10;
        int gridY = barY + 26;
        int gridW = ww - 20;
        int gridH = (wy + wh - 32) - gridY;

        List<GiveawayManager.GameMode> list = GiveawayManager.GameMode.byCategory(filter);
        int cols = (filter == GiveawayManager.Category.ALL) ? 4 : 2;
        int rows = (int) Math.ceil(list.size() / (double) cols);
        int gapX = 6, gapY = 5;
        int cw = (gridW - (cols - 1) * gapX) / cols;
        int ch = Math.max(24, (gridH - Math.max(0, rows - 1) * gapY) / Math.max(1, rows));

        for (int i = 0; i < list.size(); i++) {
            GiveawayManager.GameMode mode = list.get(i);
            int ci = i % cols;
            int ri = i / cols;
            int gx = gridX + ci * (cw + gapX);
            int gy = gridY + ri * (ch + gapY);
            boolean sel = (mode == gm.selectedGame);
            boolean hov = mouseX >= gx && mouseX <= gx + cw && mouseY >= gy && mouseY <= gy + ch;
            int ccol = mode.category.color;
            int cbg = sel ? Theme.mix(th.panel, ccol, 0.28f) : (hov ? Theme.mix(th.panel, ccol, 0.14f) : th.panel);
            int cbd = sel ? ccol : Theme.mix(th.border, ccol, 0.35f);

            g.fill(gx, gy, gx + cw, gy + ch, cbg);
            drawBorder(g, gx, gy, cw, ch, cbd);
            g.fill(gx, gy, gx + 3, gy + ch, ccol);
            g.drawString(font, mode.title, gx + 7, gy + 4, sel ? Theme.CREAM_TEXT : ccol, false);
            if (ch >= 26) {
                String d = trimTo(mode.desc, cw - 12);
                g.drawString(font, d, gx + 7, gy + 15, th.muted, false);
            }
            hitboxes.add(new HitRect(gx, gy, cw, ch, () -> gm.selectedGame = mode));
        }

        // Bottom bar
        int fy = wy + wh - 26;
        g.fill(wx + 1, fy - 2, wx + ww - 1, fy - 1, Theme.mix(th.bg, th.accent, 0.4f));
        g.drawString(font, "Selected: " + gm.selectedGame.title + "  (" + gm.selectedGame.category.label + ")", wx + 12, fy + 6, Theme.CREAM_TEXT, false);
        drawPill(g, wx + ww - 134, fy + 2, 124, 18, "Use Selected Game →", Theme.mix(th.panel, Theme.JUNGLE_GREEN, 0.28f), Theme.JUNGLE_GREEN, Theme.JUNGLE_GREEN,
                () -> minecraft.setScreen(parent));

        super.render(g, mouseX, mouseY, partialTick);
    }

    private String trimTo(String s, int maxW) {
        if (font.width(s) <= maxW) return s;
        String out = s;
        while (out.length() > 3 && font.width(out + "..") > maxW) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "..";
    }

    private void drawPill(GuiGraphics g, int x, int y, int w, int h, String text, int bg, int fg, int border, Runnable action) {
        int r = Math.min(5, Math.min(w, h) / 2 - 1);
        for (int row = 0; row < h; row++) {
            int dy = row < r ? r - row : (row >= h - r ? row - (h - r - 1) : 0);
            int inset = dy <= 0 ? 0 : r - (int) Math.floor(Math.sqrt(Math.max(0, r * r - dy * dy)));
            g.fill(x + inset, y + row, x + w - inset, y + row + 1, border);
            if (row > 0 && row < h - 1) {
                g.fill(x + inset + 1, y + row, x + w - inset - 1, y + row + 1, bg);
            }
        }
        g.drawString(font, text, x + (w - font.width(text)) / 2, y + (h - 7) / 2, fg, false);
        hitboxes.add(new HitRect(x, y, w, h, action));
    }

    private void drawBorder(GuiGraphics g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col);
        g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y, x + 1, y + h, col);
        g.fill(x + w - 1, y, x + w, y + h, col);
    }
}
