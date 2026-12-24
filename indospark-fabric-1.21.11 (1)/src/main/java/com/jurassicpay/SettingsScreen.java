package com.jurassicpay;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.fabricmc.loader.api.FabricLoader;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Centered floating Indo'sPark / Jurassic Reborn popup dashboard (MC 1.21.11 API compliant).
 * 7 tabs: Main, Safety, Animations, Alerts, Logs, Hotkeys, Settings.
 * Uses custom dark-themed clickable hitboxes (zero vanilla grey buttons overlapping bottom strips).
 */
public class SettingsScreen extends Screen {
    public enum Tab {
        MAIN("Main"),
        SAFETY("Safety"),
        ANIMATIONS("Animations"),
        ALERTS("Alerts"),
        LOGS("Logs"),
        STREAM_CHAT("Stream Chat"),
        HOTKEYS("Hotkeys"),
        SETTINGS("Settings");

        public final String label;
        Tab(String label) { this.label = label; }
    }

    private record HitRect(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private final Screen parent;
    private Tab activeTab = Tab.MAIN;
    private final List<HitRect> hitboxes = new ArrayList<>();
    private int sliderX, sliderY, sliderW, sliderH;
    private boolean draggingSlider = false;

    // Floating popup bounds calculated per frame/init
    private int wx, wy, ww, wh;
    private static final int HEADER_H = 24;
    private static final int FOOTER_H = 22;

    public SettingsScreen(Screen parent) {
        super(Component.literal("Jurassic Reborn"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        computeWindowBounds();
    }

    private void computeWindowBounds() {
        ww = Math.max(410, Math.min(650, Math.round(width * 0.88f)));
        wh = Math.max(240, Math.min(390, Math.round(height * 0.84f)));
        wx = (width - ww) / 2;
        wy = (height - wh) / 2;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        if (activeTab == Tab.ANIMATIONS && sliderW > 0
                && mx >= sliderX && mx <= sliderX + sliderW
                && my >= sliderY - 4 && my <= sliderY + sliderH + 6) {
            draggingSlider = true;
            updateSlider(mx);
            return true;
        }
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
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingSlider) {
            updateSlider(event.x());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingSlider) {
            draggingSlider = false;
            JurassicPayConfig.get().save();
            return true;
        }
        return super.mouseReleased(event);
    }

    private void updateSlider(double mx) {
        double v = Math.max(0.0, Math.min(1.0, (mx - sliderX) / (double) Math.max(1, sliderW)));
        JurassicPayConfig.get().animationIntensity = v;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        computeWindowBounds();
        hitboxes.clear();
        sliderW = 0;

        Theme.SquadTheme th = Theme.active();
        JurassicPayConfig cfg = JurassicPayConfig.get();

        // Dim live Minecraft world behind floating popup
        g.fill(0, 0, width, height, 0x88000000);

        // Popup shadow & body
        g.fill(wx + 4, wy + 4, wx + ww + 4, wy + wh + 4, 0x99000000);
        g.fill(wx, wy, wx + ww, wy + wh, Theme.withAlpha(th.bg, cfg.getPopupOpacity()));
        drawBorder(g, wx, wy, ww, wh, th.accent);

        // Header bar
        g.fill(wx + 1, wy + 1, wx + ww - 1, wy + HEADER_H, Theme.mix(th.bg, th.panel, 0.7f));
        g.fill(wx + 1, wy + HEADER_H, wx + ww - 1, wy + HEADER_H + 1, th.accent);

        // Vector circular T-Rex emblem badge (avoids broken MC 1.21.11 blit signature)
        g.fill(wx + 8, wy + 4, wx + 24, wy + 20, 0xFF991B1B);
        g.fill(wx + 10, wy + 6, wx + 22, wy + 18, Theme.AMBER_GOLD);
        g.fill(wx + 12, wy + 8, wx + 20, wy + 16, 0xFF14110F);
        g.fill(wx + 14, wy + 9, wx + 19, wy + 12, Theme.AMBER_GOLD);
        g.fill(wx + 13, wy + 12, wx + 17, wy + 15, Theme.AMBER_GOLD);

        g.drawString(font, "Jurassic Reborn", wx + 29, wy + 8, Theme.AMBER_GOLD, false);

        // Top-right credit (scaled smaller using MC 1.21.11 Matrix3x2fStack) + X close button
        int closeX = wx + ww - 20;
        int closeY = wy + 4;
        boolean closeHover = mouseX >= closeX && mouseX <= closeX + 16 && mouseY >= closeY && mouseY <= closeY + 16;
        drawBtn(g, closeX, closeY, 16, 16, "X", closeHover ? Theme.INGEN_RED : th.panel, closeHover ? 0xFFFFFFFF : Theme.CREAM_TEXT, closeHover ? Theme.INGEN_RED : th.border,
                () -> minecraft.setScreen(parent));

        String credit = "Created by indominrex";
        g.pose().pushMatrix();
        float sc = 0.75f;
        g.pose().translate(closeX - 8 - font.width(credit) * sc, wy + 9);
        g.pose().scale(sc, sc);
        g.drawString(font, credit, 0, 0, th.muted, false);
        g.pose().popMatrix();

        // 7-tab pill bar
        Tab[] tabs = Tab.values();
        int tabY = wy + HEADER_H + 6;
        int tabGap = 4;
        int tabH = 16;
        int totalW = ww - 24;
        int tabW = (totalW - (tabs.length - 1) * tabGap) / tabs.length;
        int tx = wx + 12;
        for (Tab t : tabs) {
            boolean active = (t == activeTab);
            boolean hov = mouseX >= tx && mouseX <= tx + tabW && mouseY >= tabY && mouseY <= tabY + tabH;
            int bg = active ? th.accent : (hov ? Theme.mix(th.panel, th.accent, 0.25f) : th.panel);
            int fg = active ? 0xFF0A1016 : Theme.CREAM_TEXT;
            int bd = active ? th.accent : th.border;
            drawBtn(g, tx, tabY, tabW, tabH, t.label, bg, fg, bd, () -> activeTab = t);
            tx += tabW + tabGap;
        }

        // Content area (strictly above footer strip!)
        int cx = wx + 12;
        int cy = tabY + tabH + 8;
        int cw = ww - 24;
        int ch = (wy + wh - FOOTER_H - 6) - cy;
        int sideW = 104;
        int mainW = cw - sideW - 10;

        switch (activeTab) {
            case MAIN -> renderMainTab(g, cx, cy, mainW, sideW, ch, mouseX, mouseY, th);
            case SAFETY -> renderSafetyTab(g, cx, cy, mainW, sideW, ch, th, cfg);
            case ANIMATIONS -> renderAnimationsTab(g, cx, cy, mainW, sideW, ch, th, cfg);
            case ALERTS -> renderAlertsTab(g, cx, cy, mainW, sideW, ch, th, cfg);
            case LOGS -> renderLogsTab(g, cx, cy, cw, ch, th);
            case STREAM_CHAT -> renderStreamChatTab(g, cx, cy, cw, ch, th);
            case HOTKEYS -> renderHotkeysTab(g, cx, cy, cw, ch, th);
            case SETTINGS -> renderSettingsTab(g, cx, cy, mainW, sideW, ch, th, cfg);
        }

        // Bottom animated Raptor Squad strip (strictly inside footer!)
        if (cfg.showBottomCreatureStrip) {
            int fy = wy + wh - FOOTER_H;
            g.fill(wx + 1, fy, wx + ww - 1, wy + wh - 1, th.stripBg);
            g.fill(wx + 1, fy, wx + ww - 1, fy + 1, Theme.mix(th.bg, th.accent, 0.45f));
            JurassicHud.drawThemeCreatureStrip(g, wx + 1, fy + 1, ww - 2, FOOTER_H - 2, th, true);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderMainTab(GuiGraphics g, int x, int y, int mainW, int sideW, int availH, int mx, int my, Theme.SquadTheme th) {
        ProfitTracker pt = ProfitTracker.get();
        BalanceHistory bh = BalanceHistory.get();
        BigDecimal net = pt.getNetProfit();
        int netCol = net.signum() > 0 ? Theme.JUNGLE_GREEN : (net.signum() < 0 ? Theme.INGEN_RED : Theme.CREAM_TEXT);

        // TODAY summary card
        int sumH = 34;
        g.fill(x, y, x + mainW, y + sumH, th.panel);
        drawBorder(g, x, y, mainW, sumH, th.border);
        g.fill(x, y, x + 3, y + sumH, th.accent);
        g.drawString(font, "TODAY", x + 10, y + 4, th.muted, false);
        g.drawString(font, Money.formatSigned(net), x + 10, y + 14, netCol, true);
        String track = pt.tracking ? "TRACKING" : "PAUSED";
        g.drawString(font, track, x + mainW - font.width(track) - 10, y + 12, pt.tracking ? Theme.JUNGLE_GREEN : Theme.AMBER_GOLD, false);

        // Connected TODAY BALANCE chart
        int chartLabelY = y + sumH + 6;
        g.drawString(font, "TODAY BALANCE", x, chartLabelY, Theme.CREAM_TEXT, false);
        String tag = "Daily graph";
        g.drawString(font, tag, x + mainW - font.width(tag), chartLabelY, th.muted, false);

        int chartY = chartLabelY + 11;
        int btnH = 18;
        int btnY = y + availH - btnH;
        int statsY = btnY - 22;
        int chartH = Math.max(54, statsY - chartY - 14);
        int chartW = mainW - 46;

        g.fill(x, chartY, x + chartW, chartY + chartH, th.sparkBg);
        drawBorder(g, x, chartY, chartW, chartH, th.border);

        // Time gridlines
        String[] times = {"00:00", "06:00", "12:00", "18:00", "24:00"};
        for (int i = 0; i < times.length; i++) {
            int gx = x + Math.round((chartW - 1) * (i / 4f));
            g.fill(gx, chartY + 1, gx + 1, chartY + chartH - 1, Theme.mix(th.sparkBg, 0xFFFFFFFF, 0.06f));
            int lx = i == 4 ? gx - font.width(times[i]) : (i == 0 ? gx : gx - font.width(times[i]) / 2);
            g.drawString(font, times[i], lx, chartY + chartH + 2, th.muted, false);
        }

        // Build chart points anchored at $0 so line is ALWAYS connected
        List<BalanceHistory.Point> raw = bh.points;
        double minV = 0, maxV = 1, curV = net.doubleValue();
        for (BalanceHistory.Point p : raw) {
            minV = Math.min(minV, p.value());
            maxV = Math.max(maxV, p.value());
        }
        minV = Math.min(minV, curV);
        maxV = Math.max(maxV, curV);
        if (Math.abs(maxV - minV) < 1.0) { minV -= 100; maxV += 100; }
        double padV = (maxV - minV) * 0.16;
        minV -= padV;
        maxV += padV;

        int zeroY = chartY + chartH - (int) Math.round(((0 - minV) / (maxV - minV)) * (chartH - 14)) - 7;
        g.fill(x + 1, zeroY, x + chartW - 1, zeroY + 1, Theme.withAlpha(Theme.AMBER_GOLD, 0.40f));

        // Y-axis labels
        g.drawString(font, Money.format(BigDecimal.valueOf(maxV)), x + chartW + 3, chartY + 2, th.muted, false);
        g.drawString(font, Money.format(BigDecimal.valueOf(minV)), x + chartW + 3, chartY + chartH - 9, th.muted, false);

        int lastPx = x + 6;
        int lastPy = zeroY;
        int lineCol = net.signum() < 0 ? Theme.INGEN_RED : th.accent;
        int fillCol = Theme.withAlpha(lineCol, 0.20f);

        if (raw.isEmpty()) {
            // Flat baseline anchored at $0
            drawChartSegment(g, x + 6, zeroY, x + chartW - 16, zeroY, lineCol, fillCol, chartY + chartH - 1);
            lastPx = x + chartW - 16;
            lastPy = zeroY;
        } else {
            int n = raw.size();
            int prevX = x + 6, prevY = zeroY;
            for (int i = 0; i < n; i++) {
                BalanceHistory.Point p = raw.get(i);
                int px = x + 6 + (int) Math.round((i / (double) Math.max(1, n - 1)) * (chartW - 22));
                int py = chartY + chartH - (int) Math.round(((p.value() - minV) / (maxV - minV)) * (chartH - 14)) - 7;
                drawChartSegment(g, prevX, prevY, px, py, lineCol, fillCol, chartY + chartH - 1);
                if (i < n - 1) g.fill(px - 1, py - 1, px + 2, py + 2, Theme.AMBER_GOLD);
                prevX = px;
                prevY = py;
            }
            lastPx = prevX;
            lastPy = prevY;
        }

        // Current balance Y-axis pill
        int pillY = Math.max(chartY, Math.min(chartY + chartH - 11, lastPy - 5));
        g.fill(x + chartW + 2, pillY, x + mainW, pillY + 11, lineCol);
        g.drawString(font, Money.formatSigned(net), x + chartW + 4, pillY + 2, 0xFF0A1016, false);

        // Dynamic dino tracker right on the live tip (T-Rex if >= $0, Triceratops if < $0)
        drawDinoTracker(g, lastPx - 4, lastPy - 12, net.signum() >= 0);

        // 4-stat row
        int colW = mainW / 4;
        drawStat(g, x, statsY, "TOTAL NET", Money.formatSigned(net), netCol, th);
        drawStat(g, x + colW, statsY, "BEST DAY", Money.formatSigned(bh.getBestDay()), Theme.JUNGLE_GREEN, th);
        drawStat(g, x + colW * 2, statsY, "WORST DAY", Money.formatSigned(bh.getWorstDay()), Theme.INGEN_RED, th);
        drawStat(g, x + colW * 3, statsY, "AVG / DAY", Money.formatSigned(bh.getAverageDay()), Theme.AMBER_GOLD, th);

        // Custom dark themed action buttons lifted cleanly above footer!
        int bw = (mainW - 8) / 2;
        drawBtn(g, x, btnY, bw, btnH, pt.tracking ? "PAUSE SESSION" : "START SESSION", th.panel, Theme.CREAM_TEXT, th.accent,
                pt::toggleTracking);
        drawBtn(g, x + bw + 8, btnY, bw, btnH, "RESET TODAY", th.panel, Theme.INGEN_RED, Theme.INGEN_RED, () -> {
            pt.resetDay();
            bh.points.clear();
            bh.save();
            Notices.push("Park profit reset to $0", th.accent);
        });

        // Right-side live 3D player skin card (stops cleanly above footer!)
        int rx = x + mainW + 10;
        drawBtn(g, rx, y, sideW, 18, "HUD Editor", th.panel, th.accentSoft, th.accent,
                () -> minecraft.setScreen(new HudEditorScreen(this)));
        int sy = y + 24;
        int sh = availH - 24;
        g.fill(rx, sy, rx + sideW, sy + sh, th.panel);
        drawBorder(g, rx, sy, sideW, sh, th.border);
        g.fill(rx, sy, rx + 2, sy + sh, th.accent);

        if (minecraft != null && minecraft.player != null) {
            int sc = Math.min(44, Math.max(24, sh / 3));
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                    g, rx + 4, sy + 4, rx + sideW - 4, sy + sh - 18,
                    sc, 0.0625f, mx, my, minecraft.player
            );
            String name = minecraft.player.getName().getString();
            g.drawCenteredString(font, name, rx + sideW / 2, sy + sh - 13, Theme.CREAM_TEXT);
        }
    }

    private void renderSafetyTab(GuiGraphics g, int x, int y, int mainW, int sideW, int availH, Theme.SquadTheme th, JurassicPayConfig cfg) {
        g.drawString(font, "SAFETY / HIGH-VOLTAGE /PAY", x, y, th.accent, false);
        int ry = y + 16;
        ry = toggleRow(g, x, ry, mainW, "High-Voltage /pay Confirm", cfg.confirmPayEnabled, th, () -> { cfg.confirmPayEnabled = !cfg.confirmPayEnabled; cfg.save(); });
        ry = toggleRow(g, x, ry, mainW, "Max Single /pay Cap", cfg.maxSingleCapEnabled, th, () -> { cfg.maxSingleCapEnabled = !cfg.maxSingleCapEnabled; cfg.save(); });
        ry = toggleRow(g, x, ry, mainW, "Duplicate /pay Guard (10s)", cfg.duplicatePayGuard, th, () -> { cfg.duplicatePayGuard = !cfg.duplicatePayGuard; cfg.save(); });
        ry = toggleRow(g, x, ry, mainW, "Confirm Cooldown (1.5s)", cfg.confirmCooldown, th, () -> { cfg.confirmCooldown = !cfg.confirmCooldown; cfg.save(); });

        ry += 6;
        g.drawString(font, "CONFIRM THRESHOLD", x, ry, th.muted, false);
        ry += 11;
        chipRow(g, x, ry, new String[]{"100M", "500M", "1B", "5B", "10B"}, cfg.confirmPayThreshold, th, val -> { cfg.confirmPayThreshold = val; cfg.save(); });

        ry += 24;
        g.drawString(font, "HARD CAP LIMIT", x, ry, th.muted, false);
        ry += 11;
        chipRow(g, x, ry, new String[]{"5B", "10B", "25B", "50B", "OFF"}, cfg.hardCapLimit, th, val -> { cfg.hardCapLimit = val; cfg.save(); });

        // Right-side status panel
        int rx = x + mainW + 10;
        g.fill(rx, y, rx + sideW, y + availH, th.panel);
        drawBorder(g, rx, y, sideW, availH, cfg.confirmPayEnabled ? Theme.JUNGLE_GREEN : Theme.INGEN_RED);
        g.drawCenteredString(font, cfg.confirmPayEnabled ? "FENCE ACTIVE" : "FENCE OFF", rx + sideW / 2, y + 12, cfg.confirmPayEnabled ? Theme.JUNGLE_GREEN : Theme.INGEN_RED);
        g.drawCenteredString(font, "Gate: $" + cfg.confirmPayThreshold, rx + sideW / 2, y + 30, Theme.CREAM_TEXT);
        g.drawCenteredString(font, "Cap: " + cfg.hardCapLimit, rx + sideW / 2, y + 44, th.muted);
        drawBtn(g, rx + 8, y + availH - 26, sideW - 16, 18, "Test Modal", th.bg, th.accentSoft, th.accent, () -> {
            minecraft.setScreen(new ConfirmPayScreen(this, "RexHost", Money.parseCompact("5B"), "pay RexHost 5B"));
        });
    }

    private void renderAnimationsTab(GuiGraphics g, int x, int y, int mainW, int sideW, int availH, Theme.SquadTheme th, JurassicPayConfig cfg) {
        g.drawString(font, "ANIMATIONS & OVERLAYS", x, y, th.accent, false);
        int ry = y + 16;
        ry = toggleRow(g, x, ry, mainW, "Bottom Creature Strip", cfg.showBottomCreatureStrip, th, () -> { cfg.showBottomCreatureStrip = !cfg.showBottomCreatureStrip; cfg.save(); });
        ry = toggleRow(g, x, ry, mainW, "Pay Animation (payment fx)", cfg.payAnimationEnabled, th, () -> { cfg.payAnimationEnabled = !cfg.payAnimationEnabled; cfg.save(); });

        // Combined intensity slider (10M -> 1B+)
        ry += 4;
        g.drawString(font, "PAYOUT INTENSITY (10M → 1B+)", x, ry, th.muted, false);
        ry += 11;
        sliderX = x;
        sliderY = ry;
        sliderW = mainW - 10;
        sliderH = 10;
        g.fill(sliderX, sliderY, sliderX + sliderW, sliderY + sliderH, th.sparkBg);
        drawBorder(g, sliderX, sliderY, sliderW, sliderH, th.border);
        int fillW = Math.round((float) cfg.animationIntensity * (sliderW - 2));
        g.fill(sliderX + 1, sliderY + 1, sliderX + 1 + fillW, sliderY + sliderH - 1, th.accent);
        int knobX = sliderX + fillW;
        g.fill(knobX - 2, sliderY - 2, knobX + 4, sliderY + sliderH + 2, Theme.AMBER_GOLD);

        ry += 18;
        g.drawString(font, "CREATURE SWIM / RUN SPEED", x, ry, th.muted, false);
        ry += 11;
        chipRow(g, x, ry, new String[]{"Slow", "Normal", "Fast", "Turbo"}, cfg.swimSpeed, th, val -> { cfg.swimSpeed = val; cfg.save(); });

        ry += 22;
        g.drawString(font, "POPUP STYLE (500M+ PAYMENTS)", x, ry, th.muted, false);
        ry += 11;
        chipRow(g, x, ry, new String[]{"Slide Down", "Roar Zoom", "Amber Flash", "Minimal"}, cfg.popupStyle, th, val -> { cfg.popupStyle = val; cfg.save(); });

        ry += 22;
        g.drawString(font, "BIG PAYMENT PRESETS", x, ry, th.muted, false);
        ry += 11;
        chipRow(g, x, ry, new String[]{"300M", "400M", "500M", "600M", "750M", "1B+"}, cfg.bigAnimPreset, th, val -> { cfg.bigAnimPreset = val; cfg.save(); });

        // Right-side HUD OVERLAYS panel
        int rx = x + mainW + 10;
        g.fill(rx, y, rx + sideW, y + availH, th.panel);
        drawBorder(g, rx, y, sideW, availH, th.border);
        g.drawCenteredString(font, "HUD OVERLAYS", rx + sideW / 2, y + 8, th.accent);
        int oy = y + 24;
        oy = miniToggle(g, rx + 6, oy, sideW - 12, "Profit HUD", cfg.showProfitHud, th, () -> { cfg.showProfitHud = !cfg.showProfitHud; cfg.save(); });
        oy = miniToggle(g, rx + 6, oy, sideW - 12, "Compact Bar", cfg.compactProfitHud, th, () -> { cfg.compactProfitHud = !cfg.compactProfitHud; cfg.save(); });
        oy = miniToggle(g, rx + 6, oy, sideW - 12, "Streak HUD", cfg.showStreakHud, th, () -> { cfg.showStreakHud = !cfg.showStreakHud; cfg.save(); });
        oy = miniToggle(g, rx + 6, oy, sideW - 12, "Tax HUD", cfg.showTaxHud, th, () -> { cfg.showTaxHud = !cfg.showTaxHud; cfg.save(); });
        drawBtn(g, rx + 8, y + availH - 26, sideW - 16, 18, "Drag Editor", th.bg, th.accentSoft, th.accent,
                () -> minecraft.setScreen(new HudEditorScreen(this)));
    }

    private void renderAlertsTab(GuiGraphics g, int x, int y, int mainW, int sideW, int availH, Theme.SquadTheme th, JurassicPayConfig cfg) {
        g.drawString(font, "ALERTS & SOUND", x, y, th.accent, false);
        int ry = y + 16;
        ry = toggleRow(g, x, ry, mainW, "Big Payment Popup", cfg.popupEnabled, th, () -> { cfg.popupEnabled = !cfg.popupEnabled; cfg.save(); });
        ry = toggleRow(g, x, ry, mainW, "Sound Alerts", cfg.soundEffects, th, () -> { cfg.soundEffects = !cfg.soundEffects; cfg.save(); });
        ry = toggleRow(g, x, ry, mainW, "Toast Notices", cfg.toastNotices, th, () -> { cfg.toastNotices = !cfg.toastNotices; cfg.save(); });
        ry = toggleRow(g, x, ry, mainW, "New Best Streak Alert", cfg.streakAlerts, th, () -> { cfg.streakAlerts = !cfg.streakAlerts; cfg.save(); });

        ry += 6;
        g.drawString(font, "ALERT THRESHOLD", x, ry, th.muted, false);
        ry += 11;
        chipRow(g, x, ry, new String[]{"100M", "500M", "1B", "5B"}, cfg.bigPopupThreshold, th, val -> { cfg.bigPopupThreshold = val; cfg.save(); });

        ry += 24;
        g.drawString(font, "SOUND STYLE", x, ry, th.muted, false);
        ry += 11;
        chipRow(g, x, ry, new String[]{"Amber Chime", "T-Rex Roar", "Electric Fence", "Muted"}, cfg.alertSoundStyle, th, val -> { cfg.alertSoundStyle = val; cfg.save(); });

        // Right-side test alert buttons
        int rx = x + mainW + 10;
        g.fill(rx, y, rx + sideW, y + availH, th.panel);
        drawBorder(g, rx, y, sideW, availH, th.border);
        g.drawCenteredString(font, "TEST ALERTS", rx + sideW / 2, y + 8, th.accent);
        drawBtn(g, rx + 8, y + 26, sideW - 16, 18, "Apex Payout", th.bg, Theme.AMBER_GOLD, Theme.AMBER_GOLD, () -> {
            PaymentPopup.trigger(true, "RexHost", Money.parseCompact("250M"));
            minecraft.setScreen(null);
        });
        drawBtn(g, rx + 8, y + 50, sideW - 16, 18, "500M+ Meteor", th.bg, Theme.INGEN_RED, Theme.INGEN_RED, () -> {
            PaymentPopup.trigger(true, "IndomRex", Money.parseCompact("1B"));
            minecraft.setScreen(null);
        });
        drawBtn(g, rx + 8, y + 74, sideW - 16, 18, "Toast Notice", th.bg, Theme.JUNGLE_GREEN, Theme.JUNGLE_GREEN, () -> {
            Notices.push("Test payout +$50M!", th.accent);
        });
    }

    private void renderSettingsTab(GuiGraphics g, int x, int y, int mainW, int sideW, int availH, Theme.SquadTheme th, JurassicPayConfig cfg) {
        g.drawString(font, "SETTINGS & THEME", x, y, th.accent, false);
        int ry = y + 16;
        ry = toggleRow(g, x, ry, mainW, "Sound Effects", cfg.soundEffects, th, () -> { cfg.soundEffects = !cfg.soundEffects; cfg.save(); });
        ry = toggleRow(g, x, ry, mainW, "Chat Colors", cfg.chatColors, th, () -> { cfg.chatColors = !cfg.chatColors; cfg.save(); });
        ry = toggleRow(g, x, ry, mainW, "Track Sells & Buys", cfg.trackSells, th, () -> {
            boolean nv = !cfg.trackSells;
            cfg.trackSells = nv;
            cfg.trackBuys = nv;
            cfg.save();
        });
        ry = toggleRow(g, x, ry, mainW, "Save Data on Exit", cfg.saveDataOnExit, th, () -> { cfg.saveDataOnExit = !cfg.saveDataOnExit; cfg.save(); });

        // HUD SIZE stepper: [ - ] [ 100% ] [ + ]
        ry += 5;
        g.drawString(font, "HUD SIZE", x, ry + 5, th.muted, false);
        int sx = x + 94;
        drawBtn(g, sx, ry, 22, 16, "-", th.panel, Theme.CREAM_TEXT, th.border, () -> {
            cfg.hudScalePercent = Math.max(50, cfg.hudScalePercent - 10);
            cfg.save();
        });
        g.fill(sx + 26, ry, sx + 74, ry + 16, th.sparkBg);
        drawBorder(g, sx + 26, ry, 48, 16, th.accent);
        { String s = cfg.hudScalePercent + "%"; g.drawString(font, s, sx + 50 - font.width(s) / 2, ry + 5, Theme.CREAM_TEXT, false); }
        drawBtn(g, sx + 78, ry, 22, 16, "+", th.panel, Theme.CREAM_TEXT, th.border, () -> {
            cfg.hudScalePercent = Math.min(150, cfg.hudScalePercent + 10);
            cfg.save();
        });

        // POPUP OPACITY stepper right below HUD SIZE: [ - ] [ 90% ] [ + ]
        ry += 21;
        g.drawString(font, "POPUP OPACITY", x, ry + 5, th.muted, false);
        drawBtn(g, sx, ry, 22, 16, "-", th.panel, Theme.CREAM_TEXT, th.border, () -> {
            cfg.popupOpacityPercent = Math.max(30, cfg.popupOpacityPercent - 10);
            cfg.save();
        });
        g.fill(sx + 26, ry, sx + 74, ry + 16, th.sparkBg);
        drawBorder(g, sx + 26, ry, 48, 16, th.accent);
        { String s = cfg.popupOpacityPercent + "%"; g.drawString(font, s, sx + 50 - font.width(s) / 2, ry + 5, Theme.CREAM_TEXT, false); }
        drawBtn(g, sx + 78, ry, 22, 16, "+", th.panel, Theme.CREAM_TEXT, th.border, () -> {
            cfg.popupOpacityPercent = Math.min(100, cfg.popupOpacityPercent + 10);
            cfg.save();
        });

        // Raptor Squad theme selector
        ry += 23;
        g.drawString(font, "RAPTOR SQUAD THEME", x, ry, th.muted, false);
        ry += 12;
        int tw = (mainW - 18) / 4;
        Theme.SquadTheme[] all = Theme.SquadTheme.values();
        for (int i = 0; i < all.length; i++) {
            Theme.SquadTheme t = all[i];
            boolean sel = (t == th);
            int bx = x + i * (tw + 6);
            drawBtn(g, bx, ry, tw, 20, t.label, sel ? t.accent : t.panel, sel ? 0xFF0A1016 : t.accentSoft, t.accent, () -> {
                cfg.theme = t.id;
                cfg.save();
            });
        }

        // Right-side MOD INFO panel
        int rx = x + mainW + 10;
        g.fill(rx, y, rx + sideW, y + availH, th.panel);
        drawBorder(g, rx, y, sideW, availH, th.border);
        g.drawCenteredString(font, "MOD INFO", rx + sideW / 2, y + 8, th.accent);
        g.drawString(font, "Indo'sPark", rx + 8, y + 26, Theme.CREAM_TEXT, false);
        g.drawString(font, "Version 1.0.0", rx + 8, y + 38, th.muted, false);
        g.drawString(font, "MC 1.21.11", rx + 8, y + 50, th.muted, false);
        g.drawString(font, "By indominrex", rx + 8, y + 62, th.accentSoft, false);
        g.drawString(font, "Theme: " + th.label, rx + 8, y + 74, th.accent, false);

        drawBtn(g, rx + 8, y + availH - 48, sideW - 16, 18, "Open Config", th.bg, Theme.CREAM_TEXT, th.border,
                () -> Util.getPlatform().openPath(FabricLoader.getInstance().getConfigDir()));
        drawBtn(g, rx + 8, y + availH - 26, sideW - 16, 18, "Reset Defaults", th.bg, Theme.INGEN_RED, Theme.INGEN_RED, () -> {
            cfg.resetDefaults();
            Notices.push("Settings reset to defaults", Theme.AMBER_GOLD);
        });
    }

    private void renderStreamChatTab(GuiGraphics g, int x, int y, int totalW, int availH, Theme.SquadTheme th) {
        StreamChatClient sc = StreamChatClient.get();
        GiveawayManager gm = GiveawayManager.get();
        gm.isTimerExpired();

        int gap = 8;
        int rightW = Math.min(196, Math.max(166, (totalW * 38) / 100));
        int leftW = totalW - rightW - gap;

        // === LEFT: STREAM CHAT ===
        g.drawString(font, "STREAM CHAT", x, y, th.accent, false);
        int cy = y + 11;

        // Connection bar
        g.fill(x, cy, x + leftW, cy + 20, th.panel);
        drawBorder(g, x, cy, leftW, 20, th.border);
        boolean isTw = "Twitch".equalsIgnoreCase(sc.platform);
        drawBtn(g, x + 3, cy + 2, 40, 16, "Twitch", isTw ? 0xFF5C2D91 : th.sparkBg, isTw ? 0xFFFFFFFF : th.muted, isTw ? 0xFFA855F7 : th.border,
                () -> sc.platform = "Twitch");
        drawBtn(g, x + 46, cy + 2, 46, 16, "YouTube", !isTw ? 0xFF991B1B : th.sparkBg, !isTw ? 0xFFFFFFFF : th.muted, !isTw ? Theme.INGEN_RED : th.border,
                () -> sc.platform = "YouTube");

        // Channel box (click Paste to load from clipboard)
        int pasteW = 36;
        int connW = 54;
        int chBoxX = x + 96;
        int chBoxW = Math.max(40, leftW - 96 - pasteW - connW - 12);
        g.fill(chBoxX, cy + 2, chBoxX + chBoxW, cy + 18, th.sparkBg);
        drawBorder(g, chBoxX, cy + 2, chBoxW, 16, th.accent);
        String chDisp = "#" + (sc.channel.length() > 12 ? sc.channel.substring(0, 12) : sc.channel);
        g.drawString(font, chDisp, chBoxX + 4, cy + 6, Theme.CREAM_TEXT, false);

        drawBtn(g, chBoxX + chBoxW + 3, cy + 2, pasteW, 16, "Paste", th.sparkBg, th.accentSoft, th.border, () -> {
            String clip = minecraft != null ? minecraft.keyboardHandler.getClipboard() : "";
            if (clip != null && !clip.isBlank()) {
                sc.channel = clip.trim().toLowerCase().replaceAll("^[@#]", "").split("\\s+")[0];
            }
        });
        drawBtn(g, x + leftW - connW - 3, cy + 2, connW, 16, sc.connected ? "Leave" : "Connect",
                sc.connected ? 0xFF450A0A : Theme.mix(th.panel, Theme.JUNGLE_GREEN, 0.25f),
                sc.connected ? Theme.INGEN_RED : Theme.JUNGLE_GREEN,
                sc.connected ? Theme.INGEN_RED : Theme.JUNGLE_GREEN, () -> {
                    if (sc.connected) sc.disconnect();
                    else sc.connect(sc.channel);
                });

        // Live Chat Mirror
        int feedY = cy + 24;
        int feedH = Math.max(70, availH - 72);
        g.fill(x, feedY, x + leftW, feedY + feedH, th.sparkBg);
        drawBorder(g, x, feedY, leftW, feedH, th.border);
        g.drawString(font, sc.statusText, x + 6, feedY + 4, sc.connected ? Theme.JUNGLE_GREEN : th.accent, false);
        drawBtn(g, x + leftW - 58, feedY + 2, 54, 12, "Test !join", th.panel, Theme.AMBER_GOLD, Theme.AMBER_GOLD, sc::addTestJoin);
        g.fill(x + 4, feedY + 16, x + leftW - 4, feedY + 17, th.border);

        int maxRows = Math.max(1, (feedH - 22) / 13);
        int totalMsgs = sc.messages.size();
        int startIdx = Math.max(0, totalMsgs - maxRows);
        int my = feedY + 20;
        for (int i = startIdx; i < totalMsgs; i++) {
            final int delIdx = i;
            StreamChatClient.ChatMsg m = sc.messages.get(i);
            String line = m.user() + ": " + m.text();
            int maxChars = Math.max(16, (leftW - 32) / 5);
            if (line.length() > maxChars) line = line.substring(0, maxChars - 2) + "..";
            g.drawString(font, line, x + 6, my, m.badgeColor() == 0xFF38BDF8 ? th.accentSoft : Theme.CREAM_TEXT, false);
            drawBtn(g, x + leftW - 16, my - 1, 12, 11, "x", th.panel, Theme.INGEN_RED, th.border, () -> sc.removeMessage(delIdx));
            my += 13;
        }

        // Quick filter toggles along bottom of left column
        int togY = feedY + feedH + 6;
        int tw3 = (leftW - 8) / 3;
        drawBtn(g, x, togY, tw3, 16, "Badges: " + (sc.showBadges ? "ON" : "OFF"),
                sc.showBadges ? Theme.mix(th.panel, Theme.JUNGLE_GREEN, 0.22f) : th.panel,
                sc.showBadges ? Theme.JUNGLE_GREEN : th.muted, sc.showBadges ? Theme.JUNGLE_GREEN : th.border,
                () -> sc.showBadges = !sc.showBadges);
        drawBtn(g, x + tw3 + 4, togY, tw3, 16, "Hide !: " + (sc.hideCommands ? "ON" : "OFF"),
                sc.hideCommands ? Theme.mix(th.panel, th.accent, 0.22f) : th.panel,
                sc.hideCommands ? th.accentSoft : th.muted, sc.hideCommands ? th.accent : th.border,
                () -> sc.hideCommands = !sc.hideCommands);
        drawBtn(g, x + (tw3 + 4) * 2, togY, tw3, 16, "Drag HUD", th.panel, Theme.AMBER_GOLD, Theme.AMBER_GOLD,
                () -> minecraft.setScreen(new HudEditorScreen(this)));

        // === RIGHT: GIVEAWAY BOX ===
        int rx = x + leftW + gap;
        g.drawString(font, "GIVEAWAY", rx, y, Theme.AMBER_GOLD, false);
        int gy0 = cy;
        int gh = availH - 12;
        g.fill(rx, gy0, rx + rightW, gy0 + gh, th.panel);
        drawBorder(g, rx, gy0, rightW, gh, th.accent);
        g.fill(rx + 6, gy0, rx + rightW - 6, gy0 + 2, Theme.AMBER_GOLD);

        int pad = 6;
        int halfW = (rightW - pad * 3) / 2;
        int ry = gy0 + 6;

        // Row 1: Game: <mode> (opens 20-game GiveawayArcadeScreen!) | Join: IGN
        String gLabel = gm.selectedGame.title;
        if (gLabel.length() > 11) gLabel = gLabel.substring(0, 10) + ".";
        drawBtn(g, rx + pad, ry, halfW, 18, "Game: " + gLabel, Theme.mix(th.sparkBg, th.accent, 0.22f), th.accentSoft, th.accent,
                () -> minecraft.setScreen(new GiveawayArcadeScreen(this)));
        drawBtn(g, rx + pad * 2 + halfW, ry, halfW, 18, gm.joinByIgn ? "Join: IGN" : "Join: Chat", th.sparkBg, Theme.CREAM_TEXT, th.border,
                () -> gm.joinByIgn = !gm.joinByIgn);
        ry += 22;

        // Row 2: Join word | Prize (with Paste support)
        g.fill(rx + pad, ry, rx + pad + halfW, ry + 16, th.sparkBg);
        drawBorder(g, rx + pad, ry, halfW, 16, th.border);
        g.drawString(font, gm.joinWord + (gm.joinByIgn ? " <ign>" : ""), rx + pad + 4, ry + 4, Theme.CREAM_TEXT, false);

        drawBtn(g, rx + pad * 2 + halfW, ry, halfW, 16, "Prize: " + (gm.prize.isBlank() ? "None" : (gm.prize.length() > 7 ? gm.prize.substring(0, 7) : gm.prize)),
                th.sparkBg, Theme.AMBER_GOLD, th.border, () -> {
                    String clip = minecraft != null ? minecraft.keyboardHandler.getClipboard() : "";
                    if (clip != null && !clip.isBlank()) gm.prize = clip.trim();
                });
        ry += 20;

        // Row 3: Start game | Play / Spin!
        drawBtn(g, rx + pad, ry, halfW, 18, gm.acceptingEntries ? "Stop Entry" : "Start game",
                Theme.mix(th.sparkBg, gm.acceptingEntries ? Theme.INGEN_RED : Theme.JUNGLE_GREEN, 0.24f),
                gm.acceptingEntries ? Theme.INGEN_RED : Theme.JUNGLE_GREEN,
                gm.acceptingEntries ? Theme.INGEN_RED : Theme.JUNGLE_GREEN, () -> {
                    if (gm.acceptingEntries) gm.stopGame();
                    else gm.startGame();
                });
        drawBtn(g, rx + pad * 2 + halfW, ry, halfW, 18, "Play Game",
                Theme.mix(th.sparkBg, Theme.AMBER_GOLD, 0.28f), Theme.AMBER_GOLD, Theme.AMBER_GOLD,
                () -> minecraft.setScreen(new GiveawayGameScreen(this, gm.selectedGame)));
        ry += 22;

        // Row 4: Reroll | Winners: N | Timer: Nm | Clear
        int qW = (rightW - pad * 5) / 4;
        drawBtn(g, rx + pad, ry, qW, 15, "Reroll", th.sparkBg, th.muted, th.border, () -> {
            String w = gm.pickRandomWinner();
            if (!w.isEmpty()) Notices.push("Winner: " + w, Theme.AMBER_GOLD);
        });
        drawBtn(g, rx + pad * 2 + qW, ry, qW, 15, "Win:" + gm.winnersCount, th.sparkBg, Theme.CREAM_TEXT, th.border,
                () -> gm.winnersCount = (gm.winnersCount % 5) + 1);
        drawBtn(g, rx + pad * 3 + qW * 2, ry, qW, 15, gm.getRemainingTimerText(), th.sparkBg, th.accentSoft, th.border,
                () -> gm.timerMinutes = (gm.timerMinutes >= 10) ? 0 : gm.timerMinutes + 1);
        drawBtn(g, rx + pad * 4 + qW * 3, ry, qW, 15, "Clear", th.sparkBg, Theme.INGEN_RED, th.border, gm::clearEntrants);
        ry += 20;

        // Entrants strip with live Minecraft skin heads!
        int entH = Math.max(30, (gy0 + gh - 16) - ry);
        g.fill(rx + pad, ry, rx + rightW - pad, ry + entH, th.sparkBg);
        drawBorder(g, rx + pad, ry, rightW - pad * 2, entH, th.border);
        g.drawString(font, "ENTRANTS (" + gm.entrants.size() + ")", rx + pad + 5, ry + 3, th.accent, false);
        int ex = rx + pad + 6;
        int ey = ry + 15;
        int shown = 0;
        for (String ign : gm.entrants) {
            if (ey + 18 > ry + entH - 2) break;
            gm.drawSkinHead(g, ign, ex, ey, 2);
            ex += 22;
            shown++;
            if (ex + 22 > rx + rightW - pad - 4) {
                ex = rx + pad + 6;
                ey += 20;
            }
            if (shown >= 24) break;
        }

        // Bottom status line
        String st = gm.acceptingEntries ? ("OPEN: " + gm.joinWord + " (" + gm.entrants.size() + ")")
                : (!gm.lastWinner.isEmpty() ? ("Last win: " + gm.lastWinner) : "No game running");
        g.drawString(font, st, rx + pad, gy0 + gh - 12, gm.acceptingEntries ? Theme.JUNGLE_GREEN : Theme.AMBER_GOLD, false);
    }

    private void renderLogsTab(GuiGraphics g, int x, int y, int w, int availH, Theme.SquadTheme th) {
        g.drawString(font, "RECENT PARK LOGS", x, y, th.accent, false);
        List<BalanceHistory.LogEntry> logs = BalanceHistory.get().logs;
        int ly = y + 16;
        if (logs.isEmpty()) {
            g.drawString(font, "No payments or market events logged yet.", x, ly, th.muted, false);
            return;
        }
        for (BalanceHistory.LogEntry e : logs) {
            if (ly + 14 > y + availH) break;
            g.fill(x, ly, x + w, ly + 13, th.panel);
            g.fill(x, ly, x + 3, ly + 13, e.incoming() ? Theme.JUNGLE_GREEN : Theme.INGEN_RED);
            g.drawString(font, e.time() + "  " + e.text(), x + 8, ly + 3, Theme.CREAM_TEXT, false);
            ly += 15;
        }
    }

    private void renderHotkeysTab(GuiGraphics g, int x, int y, int w, int availH, Theme.SquadTheme th) {
        g.drawString(font, "DEFAULT HOTKEYS", x, y, th.accent, false);
        String[] rows = {
            "J  -  Open Jurassic Reborn Dashboard",
            "H  -  Open HUD Drag Editor",
            "P  -  Start / Pause Profit Tracking",
            "R  -  Reset Today's Profit",
            "Up Arrow  -  Hunt Streak +1",
            "Down Arrow  -  Reset Hunt Streak",
        };
        int ry = y + 18;
        for (String r : rows) {
            g.fill(x, ry, x + w, ry + 15, th.panel);
            g.fill(x, ry, x + 2, ry + 15, th.accent);
            g.drawString(font, r, x + 8, ry + 4, Theme.CREAM_TEXT, false);
            ry += 18;
        }
        g.drawString(font, "Rebind keys under Options -> Controls -> Key Binds -> Indo'sPark.", x, ry + 6, th.muted, false);
    }

    private int toggleRow(GuiGraphics g, int x, int y, int w, String label, boolean state, Theme.SquadTheme th, Runnable onToggle) {
        g.fill(x, y, x + w, y + 17, th.panel);
        drawBorder(g, x, y, w, 17, th.border);
        g.drawString(font, label, x + 8, y + 5, Theme.CREAM_TEXT, false);
        int bw = 38;
        drawBtn(g, x + w - bw - 3, y + 2, bw, 13, state ? "ON" : "OFF", state ? Theme.JUNGLE_GREEN : th.bg, state ? 0xFF0A1016 : Theme.INGEN_RED, state ? Theme.JUNGLE_GREEN : th.border, onToggle);
        return y + 20;
    }

    private int miniToggle(GuiGraphics g, int x, int y, int w, String label, boolean state, Theme.SquadTheme th, Runnable onToggle) {
        drawBtn(g, x, y, w, 16, label + ": " + (state ? "ON" : "OFF"), state ? Theme.mix(th.bg, th.accent, 0.25f) : th.bg, state ? th.accentSoft : th.muted, state ? th.accent : th.border, onToggle);
        return y + 19;
    }

    private void chipRow(GuiGraphics g, int x, int y, String[] opts, String active, Theme.SquadTheme th, java.util.function.Consumer<String> onSelect) {
        int cx = x;
        for (String opt : opts) {
            int cw = Math.max(36, font.width(opt) + 12);
            boolean sel = opt.equalsIgnoreCase(active);
            drawBtn(g, cx, y, cw, 16, opt, sel ? th.accent : th.panel, sel ? 0xFF0A1016 : Theme.CREAM_TEXT, sel ? th.accent : th.border, () -> onSelect.accept(opt));
            cx += cw + 4;
        }
    }

    private void drawBtn(GuiGraphics g, int x, int y, int w, int h, String text, int bg, int fg, int border, Runnable action) {
        // Rounded pill shape (smooth stair-stepped corners matching mockups)
        int r = Math.min(5, Math.min(w, h) / 2 - 1);
        drawRoundedPill(g, x, y, w, h, r, bg, border);
        // Disable Minecraft's muddy drop shadow on buttons so text stays razor-sharp!
        int tx = x + (w - font.width(text)) / 2;
        int ty = y + (h - 7) / 2;
        g.drawString(font, text, tx, ty, fg, false);
        hitboxes.add(new HitRect(x, y, w, h, action));
    }

    private void drawRoundedPill(GuiGraphics g, int x, int y, int w, int h, int r, int bg, int border) {
        // Outer border layer
        for (int row = 0; row < h; row++) {
            int inset = cornerInset(row, h, r);
            g.fill(x + inset, y + row, x + w - inset, y + row + 1, border);
        }
        // Inner fill layer (1px inside border)
        for (int row = 1; row < h - 1; row++) {
            int inset = cornerInset(row, h, r) + 1;
            int prev = cornerInset(row - 1, h, r);
            int next = cornerInset(row + 1, h, r);
            int innerInset = Math.max(inset, Math.max(prev + 1, next + 1));
            if (x + w - innerInset > x + innerInset) {
                g.fill(x + innerInset, y + row, x + w - innerInset, y + row + 1, bg);
            }
        }
    }

    private static int cornerInset(int row, int h, int r) {
        if (r <= 0) return 0;
        int dy = -1;
        if (row < r) dy = r - row;
        else if (row >= h - r) dy = row - (h - r - 1);
        if (dy <= 0) return 0;
        return r - (int) Math.floor(Math.sqrt(Math.max(0, r * r - dy * dy)));
    }

    private void drawStat(GuiGraphics g, int x, int y, String label, String value, int col, Theme.SquadTheme th) {
        g.drawString(font, label, x, y, th.muted, false);
        g.drawString(font, value, x, y + 9, col, false);
    }

    private void drawBorder(GuiGraphics g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col);
        g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y, x + 1, y + h, col);
        g.fill(x + w - 1, y, x + w, y + h, col);
    }

    private void drawChartSegment(GuiGraphics g, int x0, int y0, int x1, int y1, int col, int fillCol, int bottomY) {
        int steps = Math.max(1, Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int i = 0; i <= steps; i++) {
            int px = x0 + Math.round((x1 - x0) * (i / (float) steps));
            int py = y0 + Math.round((y1 - y0) * (i / (float) steps));
            if (py < bottomY) g.fill(px, py, px + 1, bottomY, fillCol);
            g.fill(px, py, px + 2, py + 2, col);
        }
    }

    private void drawDinoTracker(GuiGraphics g, int x, int y, boolean up) {
        if (up) {
            // Detailed pixel-art T-Rex (when >= $0)
            int green = Theme.JUNGLE_GREEN, dark = 0xFF15803D, belly = 0xFFBBF7D0, teeth = 0xFFFFFFFF;
            g.fill(x - 6, y + 6, x - 1, y + 8, dark);    // tail
            g.fill(x - 2, y + 5, x + 2, y + 9, green);
            g.fill(x + 1, y + 4, x + 7, y + 9, green);   // torso
            g.fill(x + 2, y + 8, x + 6, y + 10, belly);  // belly
            g.fill(x + 2, y + 3, x + 6, y + 4, dark);    // back ridge
            g.fill(x + 7, y + 6, x + 10, y + 7, Theme.AMBER_GOLD); // tiny arm
            g.fill(x + 5, y, x + 13, y + 4, green);      // big head
            g.fill(x + 6, y, x + 12, y + 1, dark);       // brow
            g.fill(x + 9, y + 1, x + 10, y + 2, 0xFF0A1016); // eye
            g.fill(x + 6, y + 4, x + 12, y + 5, dark);   // lower jaw
            g.fill(x + 9, y + 3, x + 10, y + 4, teeth);  // teeth
            g.fill(x + 11, y + 3, x + 12, y + 4, teeth);
            g.fill(x + 1, y + 9, x + 3, y + 12, dark);   // legs
            g.fill(x + 5, y + 9, x + 7, y + 12, dark);
        } else {
            // Detailed pixel-art Triceratops (when < $0)
            int red = Theme.INGEN_RED, dark = Theme.INGEN_RED_DARK, horn = Theme.CREAM_TEXT, belly = 0xFFFECACA;
            g.fill(x - 7, y + 6, x - 3, y + 8, dark);    // tail
            g.fill(x - 4, y + 4, x + 4, y + 9, red);     // body
            g.fill(x - 3, y + 8, x + 3, y + 10, belly);  // belly
            g.fill(x + 3, y, x + 7, y + 7, dark);        // armored frill
            g.fill(x + 4, y - 1, x + 6, y + 1, Theme.AMBER_GOLD); // frill rim
            g.fill(x + 6, y + 3, x + 12, y + 8, red);    // head
            g.fill(x + 8, y + 4, x + 9, y + 5, 0xFF0A1016); // eye
            g.fill(x + 6, y + 1, x + 10, y + 2, horn);   // upper horns
            g.fill(x + 9, y + 2, x + 13, y + 3, horn);
            g.fill(x + 12, y + 5, x + 14, y + 6, horn);  // nose horn
            g.fill(x - 3, y + 9, x - 1, y + 12, dark);   // four sturdy legs
            g.fill(x + 2, y + 9, x + 4, y + 12, dark);
            g.fill(x + 7, y + 8, x + 9, y + 11, dark);
        }
    }
}
