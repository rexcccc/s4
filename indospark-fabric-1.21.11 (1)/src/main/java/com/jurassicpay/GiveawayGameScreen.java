package com.jurassicpay;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Playable animated minigame arena where every !join <ign> entrant competes using their
 * real Minecraft skin head (fetched via minotar.net) with their username floating above it.
 * Supports all 4 categories: Races, Survival, Luck, and Battles.
 */
public class GiveawayGameScreen extends Screen {
    private static final long DURATION_MS = 4600L;
    private static final Random RNG = new Random();

    private record HitRect(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private final Screen parent;
    private final GiveawayManager.GameMode mode;
    private final List<String> players = new ArrayList<>();
    private final List<HitRect> hitboxes = new ArrayList<>();
    private final List<Double> speeds = new ArrayList<>();
    private final List<Double> elimTimes = new ArrayList<>();

    private long startMs;
    private String winner = "";
    private int winnerIdx = 0;

    public GiveawayGameScreen(Screen parent, GiveawayManager.GameMode mode) {
        super(Component.literal(mode.title));
        this.parent = parent;
        this.mode = mode;
        resetRound();
    }

    private void resetRound() {
        players.clear();
        speeds.clear();
        elimTimes.clear();
        GiveawayManager gm = GiveawayManager.get();
        if (gm.entrants.isEmpty()) {
            players.add("NoEntrants");
        } else {
            players.addAll(gm.entrants);
        }
        winnerIdx = RNG.nextInt(players.size());
        winner = players.get(winnerIdx);
        gm.lastWinner = winner;

        for (int i = 0; i < players.size(); i++) {
            speeds.add(i == winnerIdx ? 1.0 : (0.58 + RNG.nextDouble() * 0.34));
            elimTimes.add(i == winnerIdx ? 99.0 : (0.28 + RNG.nextDouble() * 0.56));
        }
        startMs = System.currentTimeMillis();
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

        long age = System.currentTimeMillis() - startMs;
        float t = Math.max(0f, Math.min(1f, age / (float) DURATION_MS));
        boolean finished = (t >= 1f);

        g.fill(0, 0, width, height, 0xAA000000);
        int ww = Math.max(400, Math.min(600, Math.round(width * 0.86f)));
        int wh = Math.max(240, Math.min(360, Math.round(height * 0.84f)));
        int wx = (width - ww) / 2;
        int wy = (height - wh) / 2;

        g.fill(wx, wy, wx + ww, wy + wh, th.bg);
        drawBorder(g, wx, wy, ww, wh, mode.category.color);

        // Header
        g.fill(wx + 1, wy + 1, wx + ww - 1, wy + 24, th.panel);
        g.fill(wx + 1, wy + 24, wx + ww - 1, wy + 25, mode.category.color);
        drawPill(g, wx + 8, wy + 4, 48, 16, "← Back", th.sparkBg, th.accent, th.accent, () -> minecraft.setScreen(parent));
        g.drawString(font, mode.title.toUpperCase() + "  •  " + players.size() + " PLAYERS", wx + 64, wy + 8, mode.category.color, false);
        String prize = gm.prize == null || gm.prize.isBlank() ? "" : ("Prize: " + gm.prize);
        g.drawString(font, prize, wx + ww - font.width(prize) - 10, wy + 8, Theme.AMBER_GOLD, false);

        // Arena bounds
        int ax = wx + 16;
        int ay = wy + 36;
        int aw = ww - 32;
        int ah = wh - 76;
        g.fill(ax, ay, ax + aw, ay + ah, th.sparkBg);
        drawBorder(g, ax, ay, aw, ah, Theme.mix(th.border, mode.category.color, 0.5f));

        switch (mode.category) {
            case RACES -> renderRaceArena(g, ax, ay, aw, ah, t, gm);
            case SURVIVAL -> renderSurvivalArena(g, ax, ay, aw, ah, t, age, gm);
            case LUCK -> renderLuckArena(g, ax, ay, aw, ah, t, age, gm);
            case BATTLES -> renderBattleArena(g, ax, ay, aw, ah, t, age, gm);
            default -> renderLuckArena(g, ax, ay, aw, ah, t, age, gm);
        }

        // Winner celebration banner once finished
        if (finished) {
            int bw = 220, bh = 56;
            int bx = (width - bw) / 2;
            int by = wy + wh / 2 - bh / 2;
            g.fill(bx + 3, by + 3, bx + bw + 3, by + bh + 3, 0xAA000000);
            g.fill(bx, by, bx + bw, by + bh, 0xF012100E);
            drawBorder(g, bx, by, bw, bh, Theme.AMBER_GOLD);
            gm.drawSkinHead(g, winner, bx + 12, by + 16, 3);
            g.drawString(font, "WINNER!", bx + 48, by + 10, Theme.AMBER_GOLD, false);
            g.drawString(font, winner, bx + 48, by + 23, Theme.JUNGLE_GREEN, false);
            if (!prize.isEmpty()) {
                g.drawString(font, gm.prize, bx + 48, by + 36, Theme.CREAM_TEXT, false);
            }
        }

        // Footer buttons
        int fy = wy + wh - 28;
        drawPill(g, wx + ww / 2 - 96, fy, 88, 18, "Reroll", Theme.mix(th.panel, Theme.AMBER_GOLD, 0.25f), Theme.AMBER_GOLD, Theme.AMBER_GOLD, this::resetRound);
        drawPill(g, wx + ww / 2 + 8, fy, 88, 18, "Done", th.panel, Theme.CREAM_TEXT, th.accent, () -> minecraft.setScreen(parent));

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderRaceArena(GuiGraphics g, int ax, int ay, int aw, int ah, float t, GiveawayManager gm) {
        int count = Math.min(8, players.size());
        int laneH = Math.max(22, ah / Math.max(1, count));
        int finishX = ax + aw - 28;
        // Checkered finish line
        for (int yy = ay + 2; yy < ay + ah - 2; yy += 6) {
            g.fill(finishX, yy, finishX + 4, Math.min(ay + ah - 2, yy + 3), ((yy / 6) % 2 == 0) ? 0xFFFFFFFF : 0xFF111827);
            g.fill(finishX + 4, yy, finishX + 8, Math.min(ay + ah - 2, yy + 3), ((yy / 6) % 2 == 0) ? 0xFF111827 : 0xFFFFFFFF);
        }
        for (int i = 0; i < count; i++) {
            String ign = players.get(i);
            int ly = ay + i * laneH;
            g.fill(ax + 2, ly + laneH - 1, finishX, ly + laneH, 0x3338BDF8);
            double progress = Math.min(1.0, t * speeds.get(i) * 1.05);
            int px = ax + 14 + (int) Math.round(progress * (finishX - ax - 36));
            int py = ly + Math.max(8, laneH / 2 - 4);
            // Floating username above skin
            String lbl = ign.length() > 10 ? ign.substring(0, 10) : ign;
            g.drawString(font, lbl, px + 8 - font.width(lbl) / 2, py - 9, i == winnerIdx ? Theme.AMBER_GOLD : Theme.CREAM_TEXT, false);
            gm.drawSkinHead(g, ign, px, py, 2);
        }
    }

    private void renderSurvivalArena(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm) {
        int count = Math.min(12, players.size());
        int cols = Math.min(6, Math.max(2, count));
        int rows = (int) Math.ceil(count / (double) cols);
        int cellW = aw / cols;
        int cellH = ah / Math.max(1, rows);

        // Falling meteor hazard streaks
        for (int m = 0; m < 4; m++) {
            int mx = ax + ((m * 97 + (int) (age * 0.14)) % Math.max(20, aw - 10));
            int my = ay + ((m * 53 + (int) (age * 0.18)) % Math.max(20, ah - 10));
            g.fill(mx, my, mx + 4, my + 8, Theme.INGEN_RED);
            g.fill(mx + 1, my + 6, mx + 3, my + 10, Theme.AMBER_GOLD);
        }

        for (int i = 0; i < count; i++) {
            String ign = players.get(i);
            boolean alive = t < elimTimes.get(i);
            int cx = ax + (i % cols) * cellW + cellW / 2 - 12;
            int cy = ay + (i / cols) * cellH + cellH / 2 - 8 + (alive ? (int) Math.round(Math.sin(age * 0.008 + i) * 3) : 0);
            String lbl = ign.length() > 9 ? ign.substring(0, 9) : ign;
            g.drawString(font, lbl, cx + 12 - font.width(lbl) / 2, cy - 10, alive ? Theme.CREAM_TEXT : Theme.INGEN_RED, false);
            gm.drawSkinHead(g, ign, cx, cy, 3);
            if (!alive) {
                g.fill(cx, cy, cx + 24, cy + 24, 0x99450A0A);
                g.drawString(font, "OUT", cx + 3, cy + 8, Theme.INGEN_RED, false);
            }
        }
    }

    private void renderLuckArena(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm) {
        int count = Math.min(12, players.size());
        // Decelerating spotlight highlight cycling across entrants
        int activeIdx = t >= 1f ? winnerIdx : ((int) (Math.pow(t, 0.45) * 34 + winnerIdx) % Math.max(1, count));
        int cols = Math.min(6, Math.max(2, count));
        int rows = (int) Math.ceil(count / (double) cols);
        int cellW = aw / cols;
        int cellH = ah / Math.max(1, rows);

        for (int i = 0; i < count; i++) {
            String ign = players.get(i);
            int cx = ax + (i % cols) * cellW + cellW / 2 - 12;
            int cy = ay + (i / cols) * cellH + cellH / 2 - 8;
            boolean lit = (i == activeIdx);
            if (lit) {
                g.fill(cx - 5, cy - 14, cx + 29, cy + 29, 0x44FBBF24);
                drawBorder(g, cx - 5, cy - 14, 34, 43, Theme.AMBER_GOLD);
            }
            String lbl = ign.length() > 9 ? ign.substring(0, 9) : ign;
            g.drawString(font, lbl, cx + 12 - font.width(lbl) / 2, cy - 10, lit ? Theme.AMBER_GOLD : Theme.CREAM_TEXT, false);
            gm.drawSkinHead(g, ign, cx, cy, 3);
        }
    }

    private void renderBattleArena(GuiGraphics g, int ax, int ay, int aw, int ah, float t, long age, GiveawayManager gm) {
        int cx = ax + aw / 2;
        int cy = ay + ah / 2;
        // Center King-of-Hill / Sumo ring
        g.fill(cx - 48, cy - 36, cx + 48, cy + 36, 0x33C084FC);
        drawBorder(g, cx - 48, cy - 36, 96, 72, 0xFFC084FC);

        int count = Math.min(8, players.size());
        for (int i = 0; i < count; i++) {
            String ign = players.get(i);
            boolean alive = t < elimTimes.get(i);
            double ang = (i / (double) Math.max(1, count)) * Math.PI * 2 + age * 0.002;
            double dist = alive ? (i == winnerIdx ? (1.0 - t) * 58 : 44 + Math.sin(age * 0.006 + i) * 14) : 115;
            int px = Math.max(ax + 8, Math.min(ax + aw - 32, cx + (int) Math.round(Math.cos(ang) * dist) - 12));
            int py = Math.max(ay + 14, Math.min(ay + ah - 28, cy + (int) Math.round(Math.sin(ang) * (dist * 0.65)) - 12));
            String lbl = ign.length() > 9 ? ign.substring(0, 9) : ign;
            g.drawString(font, lbl, px + 12 - font.width(lbl) / 2, py - 9, alive ? Theme.CREAM_TEXT : Theme.MUTED_STONE, false);
            gm.drawSkinHead(g, ign, px, py, 3);
        }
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
