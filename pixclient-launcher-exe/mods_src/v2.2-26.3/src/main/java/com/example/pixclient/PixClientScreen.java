package com.example.pixclient;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class PixClientScreen extends Screen {
    private int panelTop;
    private int panelHeight;
    private int btnH;
    private int rowStep;
    private int titleY;
    private int sec0HeaderY;
    private int sec0BtnY;
    private int sec1HeaderY;
    private int sec1BtnY;
    private int sec2HeaderY;
    private int sec2BtnY;
    private int sec3HeaderY;
    private int sec3BtnY;
    private int footer1Y;
    private int footer2Y;

    public PixClientScreen() {
        super(Component.literal("PIX CLIENT v2.2"));
    }

    private void computeLayout() {
        boolean compact = this.height < 292;
        this.btnH = compact ? 12 : 15;
        int rowGap = 2;
        this.rowStep = btnH + rowGap;
        int secGap = compact ? 2 : 4;
        int headerToBtn = compact ? 9 : 10;

        int y = compact ? 3 : 5;
        this.titleY = y;
        y += compact ? 9 : 11;

        // Bereich 0: ULTRA PASS (2 Reihen: Self-Fight + Modus | SF-Ziel + Auto-Lava)
        this.sec0HeaderY = y;
        y += headerToBtn;
        this.sec0BtnY = y;
        y += rowStep * 2 - rowGap + secGap;

        // Bereich 1: Premium X-Ray, Auto-Loeschen, Radar & Freecam (2 Reihen)
        this.sec1HeaderY = y;
        y += headerToBtn;
        this.sec1BtnY = y;
        y += rowStep * 2 - rowGap + secGap;

        // Bereich 2: PvP, KillAura & Auto-Heal (4 Reihen)
        this.sec2HeaderY = y;
        y += headerToBtn;
        this.sec2BtnY = y;
        y += rowStep * 4 - rowGap + secGap;

        // Bereich 3: Fliegen (2 Reihen)
        this.sec3HeaderY = y;
        y += headerToBtn;
        this.sec3BtnY = y;
        y += rowStep * 2 - rowGap + (compact ? 3 : 4);

        this.footer1Y = y;
        y += compact ? 9 : 10;
        this.footer2Y = y;
        y += compact ? 10 : 11;

        this.panelHeight = y;
        this.panelTop = Math.max(3, (this.height - this.panelHeight) / 2);
    }

    @Override
    protected void init() {
        computeLayout();

        int cx = this.width / 2;
        int w = 240;
        int half = 118;

        // 0. ULTRA PASS: SELF-FIGHT, MODUS, SF-ZIEL & AUTO-LAVA
        int uTop = panelTop + sec0BtnY;
        this.addRenderableWidget(Button.builder(
            Component.literal(getSelfFightLabel()),
            btn -> {
                PixClientMod.toggleFullSelfFighting();
                btn.setMessage(Component.literal(getSelfFightLabel()));
            }
        ).bounds(cx - w / 2, uTop, half, btnH).build());

        this.addRenderableWidget(Button.builder(
            Component.literal(getSelfFightModeButtonLabel()),
            btn -> {
                PixClientMod.cycleSelfFightMode();
                btn.setMessage(Component.literal(getSelfFightModeButtonLabel()));
            }
        ).bounds(cx + 2, uTop, half, btnH).build());

        this.addRenderableWidget(Button.builder(
            Component.literal(getSelfFightTargetLabel()),
            btn -> {
                PixClientMod.cycleSelfFightTargetMode();
                btn.setMessage(Component.literal(getSelfFightTargetLabel()));
            }
        ).bounds(cx - w / 2, uTop + rowStep, half, btnH).build());

        this.addRenderableWidget(Button.builder(
            Component.literal(getAutoLavaLabel()),
            btn -> {
                PixClientMod.toggleAutoLava();
                btn.setMessage(Component.literal(getAutoLavaLabel()));
            }
        ).bounds(cx + 2, uTop + rowStep, half, btnH).build());

        // 1. PREMIUM X-RAY, AUTO-LOESCHEN, RADAR & FREECAM
        int r1 = panelTop + sec1BtnY;
        this.addRenderableWidget(Button.builder(
            Component.literal(getVisualXrayLabel()),
            btn -> {
                PixClientMod.toggleVisualXray();
                btn.setMessage(Component.literal(getVisualXrayLabel()));
            }
        ).bounds(cx - w / 2, r1, half, btnH).build());

        this.addRenderableWidget(Button.builder(
            Component.literal(getAutoExtinguishLabel()),
            btn -> {
                PixClientMod.toggleAutoExtinguish();
                btn.setMessage(Component.literal(getAutoExtinguishLabel()));
            }
        ).bounds(cx + 2, r1, half, btnH).build());

        this.addRenderableWidget(Button.builder(
            Component.literal(getRadarLabel()),
            btn -> {
                PixClientMod.toggleRadar();
                btn.setMessage(Component.literal(getRadarLabel()));
            }
        ).bounds(cx - w / 2, r1 + rowStep, half, btnH).build());

        this.addRenderableWidget(Button.builder(
            Component.literal(getFreecamLabel()),
            btn -> {
                PixClientMod.toggleFreecam();
                btn.setMessage(Component.literal(getFreecamLabel()));
            }
        ).bounds(cx + 2, r1 + rowStep, half, btnH).build());

        // 2. PVP, KILLAURA & AUTO-HEAL
        int kaTop = panelTop + sec2BtnY;
        this.addRenderableWidget(Button.builder(
            Component.literal("KillAura: " + (PixClientMod.killAuraEnabled ? "§cAN" : "§7AUS")),
            btn -> {
                PixClientMod.killAuraEnabled = !PixClientMod.killAuraEnabled;
                btn.setMessage(Component.literal("KillAura: " + (PixClientMod.killAuraEnabled ? "§cAN" : "§7AUS")));
            }
        ).bounds(cx - w / 2, kaTop, half, btnH).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("Smart-Stealth: " + (PixClientMod.smartAntiCheatMode ? "§aAN" : "§7AUS")),
            btn -> {
                PixClientMod.smartAntiCheatMode = !PixClientMod.smartAntiCheatMode;
                btn.setMessage(Component.literal("Smart-Stealth: " + (PixClientMod.smartAntiCheatMode ? "§aAN" : "§7AUS")));
            }
        ).bounds(cx + 2, kaTop, half, btnH).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("ShieldBreak: " + (PixClientMod.autoShieldBreak ? "§6AN" : "§7AUS")),
            btn -> {
                PixClientMod.autoShieldBreak = !PixClientMod.autoShieldBreak;
                btn.setMessage(Component.literal("ShieldBreak: " + (PixClientMod.autoShieldBreak ? "§6AN" : "§7AUS")));
            }
        ).bounds(cx - w / 2, kaTop + rowStep, half, btnH).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("Crit: §e" + PixClientMod.getCritModeLabel()),
            btn -> {
                PixClientMod.critMode = (PixClientMod.critMode + 1) % 3;
                btn.setMessage(Component.literal("Crit: §e" + PixClientMod.getCritModeLabel()));
            }
        ).bounds(cx + 2, kaTop + rowStep, half, btnH).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("Reichweite: §a" + PixClientMod.KILLAURA_RANGES[PixClientMod.killAuraRangeIndex] + "m"),
            btn -> {
                PixClientMod.killAuraRangeIndex = (PixClientMod.killAuraRangeIndex + 1) % PixClientMod.KILLAURA_RANGES.length;
                btn.setMessage(Component.literal("Reichweite: §a" + PixClientMod.KILLAURA_RANGES[PixClientMod.killAuraRangeIndex] + "m"));
            }
        ).bounds(cx - w / 2, kaTop + rowStep * 2, half, btnH).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("KA-Ziel: §b" + PixClientMod.getTargetModeLabel()),
            btn -> {
                PixClientMod.killAuraTargetMode = (PixClientMod.killAuraTargetMode + 1) % 3;
                btn.setMessage(Component.literal("KA-Ziel: §b" + PixClientMod.getTargetModeLabel()));
            }
        ).bounds(cx + 2, kaTop + rowStep * 2, half, btnH).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("Auto-Sprint: " + (PixClientMod.autoSprintEnabled ? "§aAN" : "§7AUS")),
            btn -> {
                PixClientMod.autoSprintEnabled = !PixClientMod.autoSprintEnabled;
                btn.setMessage(Component.literal("Auto-Sprint: " + (PixClientMod.autoSprintEnabled ? "§aAN" : "§7AUS")));
            }
        ).bounds(cx - w / 2, kaTop + rowStep * 3, half, btnH).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("Auto-Heal: " + (PixClientMod.autoHealEnabled ? "§dAN" : "§7AUS")),
            btn -> {
                PixClientMod.toggleAutoHeal();
                btn.setMessage(Component.literal("Auto-Heal: " + (PixClientMod.autoHealEnabled ? "§dAN" : "§7AUS")));
            }
        ).bounds(cx + 2, kaTop + rowStep * 3, half, btnH).build());

        // 3. FLIEGEN
        int flyTop = panelTop + sec3BtnY;
        this.addRenderableWidget(Button.builder(
            Component.literal("Fliegen: " + (PixClientMod.flyEnabled ? "§aAN" : "§7AUS")),
            btn -> {
                PixClientMod.flyEnabled = !PixClientMod.flyEnabled;
                btn.setMessage(Component.literal("Fliegen: " + (PixClientMod.flyEnabled ? "§aAN" : "§7AUS")));
            }
        ).bounds(cx - w / 2, flyTop, half, btnH).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("Modus: §b" + PixClientMod.getFlyModeLabel()),
            btn -> {
                PixClientMod.cycleFlyMode();
                btn.setMessage(Component.literal("Modus: §b" + PixClientMod.getFlyModeLabel()));
            }
        ).bounds(cx + 2, flyTop, half, btnH).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("Tempo: §e" + PixClientMod.getFlySpeedLabel()),
            btn -> {
                PixClientMod.flySpeedIndex = (PixClientMod.flySpeedIndex + 1) % 3;
                btn.setMessage(Component.literal("Tempo: §e" + PixClientMod.getFlySpeedLabel()));
            }
        ).bounds(cx - w / 2, flyTop + rowStep, half, btnH).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("NoFall: " + (PixClientMod.flyNoFall ? "§aAN" : "§7AUS")),
            btn -> {
                PixClientMod.flyNoFall = !PixClientMod.flyNoFall;
                btn.setMessage(Component.literal("NoFall: " + (PixClientMod.flyNoFall ? "§aAN" : "§7AUS")));
            }
        ).bounds(cx + 2, flyTop + rowStep, half, btnH).build());
    }

    private static String getSelfFightLabel() {
        String keyStr = PixClientMod.toggleSelfFightKey != null
            ? PixClientMod.toggleSelfFightKey.getTranslatedKeyMessage().getString()
            : "R";
        if (!PixClientMod.hasUltraAccessNow()) {
            return "§b[ULTRA] §7Self-Fight";
        }
        return "Self-Fight [" + keyStr + "]: " + (PixClientMod.fullSelfFightingEnabled ? "§bAN" : "§7AUS");
    }

    private static String getSelfFightModeButtonLabel() {
        if (!PixClientMod.hasUltraAccessNow()) {
            return "§b[ULTRA] §7SF-Modus";
        }
        return "SF-Modus: " + PixClientMod.getSelfFightModeLabel();
    }

    private static String getSelfFightTargetLabel() {
        String mode = PixClientMod.getSelfFightTargetModeLabel();
        if (PixClientMod.selfFightTargetMode == 3) {
            String t = PixClientMod.getActiveHuntTargetName();
            if (!t.isEmpty()) {
                String shortName = t.length() > 8 ? t.substring(0, 8) : t;
                return "SF-Ziel: §c" + shortName;
            }
            return "SF-Ziel: §eChat";
        }
        return "SF-Ziel: §b" + mode;
    }

    private static String getAutoLavaLabel() {
        if (!PixClientMod.hasUltraAccessNow()) {
            return "§b[ULTRA] §7Auto-Lava";
        }
        return "Auto-Lava: " + (PixClientMod.autoLavaEnabled ? "§6AN" : "§7AUS");
    }

    private static String getVisualXrayLabel() {
        if (!PixClientMod.isPremiumUnlocked) {
            return "§6[PREM] §7X-Ray [X]";
        }
        return "X-Ray [X]: " + (PixClientMod.visualXrayEnabled ? "§bAN" : "§7AUS");
    }

    private static String getRadarLabel() {
        if (!PixClientMod.isPremiumUnlocked) {
            return "§6[PREMIUM] §7Radar";
        }
        return "Radar (48m): " + (PixClientMod.radarEnabled ? "§dAN" : "§7AUS");
    }

    private static String getFreecamLabel() {
        if (!PixClientMod.isPremiumUnlocked) {
            return "§6[PREMIUM] §7Freecam";
        }
        return "Freecam: " + (PixClientMod.freecamEnabled ? "§eAN" : "§7AUS");
    }

    private static String getAutoExtinguishLabel() {
        if (!PixClientMod.isPremiumUnlocked) {
            return "§6[PREMIUM] §7Loeschen";
        }
        return "Auto-Loeschen: " + (PixClientMod.autoExtinguishEnabled ? "§9AN" : "§7AUS");
    }

    private static void drawBorder(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + 1, color);
        graphics.fill(x, y + height - 1, x + width, y + height, color);
        graphics.fill(x, y, x + 1, y + height, color);
        graphics.fill(x + width - 1, y, x + width, y + height, color);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, this.width, this.height, 0x88000000);
        int cx = this.width / 2;
        int borderColor = PixClientMod.isOwnerUnlocked
            ? 0xFFFF3355
            : (PixClientMod.isUltraUnlocked ? 0xFF22D3EE : (PixClientMod.isPremiumUnlocked ? 0xFFFFAA00 : 0xFFB84DFF));

        graphics.fill(cx - 134, panelTop, cx + 134, panelTop + panelHeight, 0xDD12081F);
        drawBorder(graphics, cx - 134, panelTop, 268, panelHeight, borderColor);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        int cx = this.width / 2;

        String status = PixClientMod.isOwnerUnlocked
            ? "§4§lOWNER"
            : (PixClientMod.isUltraUnlocked ? "§b§lULTRA" : (PixClientMod.isPremiumUnlocked ? "§6PREMIUM" : "§7FREE"));
        graphics.centeredText(this.font, "§5§lPIX §d§lCLIENT §7v2.2 (26.3) [" + status + "§7]", cx, panelTop + titleY, 0xFFFFFFFF);
        String ultraHeader = (!PixClientMod.isUltraUnlocked && PixClientMod.isPremiumUnlocked)
            ? "§b--- Ultra Pass (Test heute: " + PixClientMod.getRemainingTrialFormatted() + ") ---"
            : "§b--- Ultra Pass: Self-Fight, Hunt & Lava ---";
        graphics.centeredText(this.font, ultraHeader, cx, panelTop + sec0HeaderY, 0xFF22D3EE);
        graphics.centeredText(this.font, "§6--- Premium X-Ray, Radar & Freecam ---", cx, panelTop + sec1HeaderY, 0xFFFFAA00);
        graphics.centeredText(this.font, "§c--- PvP, KillAura & Auto-Heal ---", cx, panelTop + sec2HeaderY, 0xFFFF5555);
        graphics.centeredText(this.font, "§a--- Fliegen (Ultra-Stealth = Premium) ---", cx, panelTop + sec3HeaderY, 0xFF55FF55);

        graphics.centeredText(this.font, "§d/hunt §7| §e/team §7| §e/games §7| §e/pix §7| §e/play", cx, panelTop + footer1Y, 0xFFDDDDDD);
        if (PixClientMod.isOwnerUnlocked) {
            graphics.centeredText(this.font, "§4§lOWNER §7(/deaktivieren | /aktivieren)", cx, panelTop + footer2Y, 0xFFFF5555);
        } else if (PixClientMod.isUltraUnlocked) {
            graphics.centeredText(this.font, "§b§lULTRA PASS aktiv! §7(Unbegrenzt)", cx, panelTop + footer2Y, 0xFF22D3EE);
        } else if (PixClientMod.isPremiumUnlocked) {
            graphics.centeredText(this.font, "§6Premium aktiv! §7(Ultra-Test: §b" + PixClientMod.getRemainingTrialFormatted() + "§7)", cx, panelTop + footer2Y, 0xFFFFAA00);
        } else {
            graphics.centeredText(this.font, "§7Upgrade: §e/code <CODE>", cx, panelTop + footer2Y, 0xFFAAAAAA);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
