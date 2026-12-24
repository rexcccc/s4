package com.jurassicpay;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

public class JurassicPayClient implements ClientModInitializer {
    public static final String MOD_ID = "jurassicpay";
    public static boolean allowNextPay = false;

    private static KeyMapping openSettingsKey;
    private static KeyMapping toggleProfitKey;
    private static KeyMapping resetProfitKey;
    private static KeyMapping winStreakKey;
    private static KeyMapping loseStreakKey;
    private static KeyMapping editHudKey;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));

        openSettingsKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.jurassicpay.open_settings", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, cat));
        toggleProfitKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.jurassicpay.toggle_profit", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, cat));
        resetProfitKey  = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.jurassicpay.reset_profit",  InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, cat));
        winStreakKey    = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.jurassicpay.win",           InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UP, cat));
        loseStreakKey   = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.jurassicpay.lose",          InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_DOWN, cat));
        editHudKey      = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.jurassicpay.edit_hud",      InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, cat));

        // Incoming chat tracking + Jurassic formatting
        ClientReceiveMessageEvents.MODIFY_GAME.register((message, overlay) -> {
            if (overlay) return message;
            String raw = message.getString();
            JurassicPayConfig cfg = JurassicPayConfig.get();
            ProfitTracker pt = ProfitTracker.get();

            PaymentParser.Payment pay = PaymentParser.parsePayment(raw);
            if (pay != null) {
                if (pay.incoming()) {
                    pt.addReceived(pay.amount());
                    BalanceHistory.get().addLog(pay.player() + " paid you " + Money.format(pay.amount()), true);
                } else {
                    pt.addSent(pay.amount());
                    BalanceHistory.get().addLog("You paid " + pay.player() + " " + Money.format(pay.amount()), false);
                }
                if (pay.incoming() && cfg.payAnimationEnabled && pay.amount().compareTo(cfg.getBigPopupThresholdValue()) >= 0) {
                    PaymentPopup.trigger(true, pay.player(), pay.amount());
                    playAlertSound(true);
                }
                return cfg.chatColors ? ChatFormat.formatPayment(pay) : message;
            }

            PaymentParser.MarketEvent mkt = PaymentParser.parseMarket(raw);
            if (mkt != null) {
                if (mkt.isSell() && cfg.trackSells) {
                    pt.addSell(mkt.amount());
                    BalanceHistory.get().addLog("Sell +" + Money.format(mkt.amount()), true);
                    if (cfg.toastNotices) Notices.push("Sell +" + Money.format(mkt.amount()), Theme.JUNGLE_GREEN);
                } else if (!mkt.isSell() && cfg.trackBuys) {
                    pt.addBuy(mkt.amount());
                    BalanceHistory.get().addLog("Buy -" + Money.format(mkt.amount()), false);
                    if (cfg.toastNotices) Notices.push("Buy -" + Money.format(mkt.amount()), Theme.INGEN_RED);
                }
            }
            return message;
        });

        // High-voltage /pay confirmation gate
        ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
            if (allowNextPay) {
                allowNextPay = false;
                return true;
            }
            JurassicPayConfig cfg = JurassicPayConfig.get();
            if (!cfg.confirmPayEnabled) return true;
            PaymentParser.PayCmd pc = PaymentParser.parsePayCommand(command);
            if (pc != null && pc.amount().compareTo(cfg.getConfirmPayThresholdValue()) >= 0) {
                Minecraft mc = Minecraft.getInstance();
                mc.execute(() -> mc.setScreen(new ConfirmPayScreen(mc.screen, pc.player(), pc.amount(), command)));
                return false;
            }
            return true;
        });

        // Keybind handling
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (openSettingsKey.consumeClick()) {
                mc.setScreen(new SettingsScreen(mc.screen));
            }
            while (editHudKey.consumeClick()) {
                mc.setScreen(new HudEditorScreen(mc.screen));
            }
            while (toggleProfitKey.consumeClick()) {
                ProfitTracker.get().toggleTracking();
                Notices.push(ProfitTracker.get().tracking ? "Park profit tracking RESUMED" : "Park profit tracking PAUSED", Theme.active().accent);
            }
            while (resetProfitKey.consumeClick()) {
                ProfitTracker.get().resetDay();
                BalanceHistory.get().points.clear();
                BalanceHistory.get().save();
                Notices.push("Park profit reset to $0", Theme.active().accent);
            }
            while (winStreakKey.consumeClick()) {
                ProfitTracker.get().winStreak();
                if (JurassicPayConfig.get().streakAlerts) {
                    Notices.push("Hunt streak: " + ProfitTracker.get().streak, Theme.JUNGLE_GREEN);
                }
            }
            while (loseStreakKey.consumeClick()) {
                ProfitTracker.get().resetStreak();
                Notices.push("Hunt streak reset", Theme.INGEN_RED);
            }
        });

        // HUD elements (MC 1.21.11 Identifier API)
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "hud"),
                JurassicHud::renderAll
        );
        HudElementRegistry.attachElementAfter(
                Identifier.fromNamespaceAndPath(MOD_ID, "hud"),
                Identifier.fromNamespaceAndPath(MOD_ID, "popup"),
                PaymentPopup::render
        );
    }

    public static void playAlertSound(boolean incoming) {
        JurassicPayConfig cfg = JurassicPayConfig.get();
        if (!cfg.soundEffects || "Muted".equalsIgnoreCase(cfg.alertSoundStyle)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.playSound(
                    incoming ? SoundEvents.EXPERIENCE_ORB_PICKUP : SoundEvents.NOTE_BLOCK_BASS.value(),
                    1.0f,
                    incoming ? 1.2f : 0.7f
            );
        }
    }
}
