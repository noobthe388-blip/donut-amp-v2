package dev.donutamp.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DonutAmpClient implements ClientModInitializer {
    private static final String MOD_ID = "donutamp";
    private static final Pattern MONEY_PATTERN = Pattern.compile(
            "(?i)\\$\\s*([0-9]+(?:[.,][0-9]+)?)\\s*([kmb])?"
    );

    private static final long LOW_DURATION_MS = 3_000L;
    private static final long MIDDLE_DURATION_MS = 4_500L;
    private static final long FULL_DURATION_MS = 6_000L;

    private static KeyMapping toggleKey;
    private static boolean enabled = true;
    private static Tier lastTier = Tier.UNKNOWN;
    private static Tier activeTier = Tier.NONE;
    private static String activeBalanceText = "";
    private static long cutsceneEndsAt = 0L;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath(MOD_ID, "main")
        );
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.donutamp.toggle",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_Z,
                category
        ));

        ClientTickEvents.END_CLIENT_TICK.register(DonutAmpClient::onClientTick);
        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath(MOD_ID, "cutscene_overlay"),
                DonutAmpClient::renderCutscene
        );
    }

    private static void onClientTick(Minecraft client) {
        while (toggleKey.consumeClick()) {
            enabled = !enabled;
            lastTier = Tier.UNKNOWN;
            if (client.player != null) {
                client.player.sendSystemMessage(Component.literal(
                        "Donut AMP " + (enabled ? "enabled" : "disabled")
                ));
            }
        }

        if (!enabled || client.player == null || client.level == null) {
            lastTier = Tier.UNKNOWN;
            return;
        }

        MoneyMatch money = findMoneyOnSidebar(client);
        if (money == null) {
            lastTier = Tier.UNKNOWN;
            return;
        }

        Tier currentTier = Tier.fromAmount(money.amount());
        if (currentTier != Tier.NONE && currentTier != lastTier) {
            activeTier = currentTier;
            activeBalanceText = money.visibleText();
            long duration = switch (currentTier) {
                case LOW -> LOW_DURATION_MS;
                case MIDDLE -> MIDDLE_DURATION_MS;
                case FULL -> FULL_DURATION_MS;
                default -> 0L;
            };
            cutsceneEndsAt = System.currentTimeMillis() + duration;
        }
        lastTier = currentTier;
    }

    private static MoneyMatch findMoneyOnSidebar(Minecraft client) {
        Scoreboard scoreboard = client.level.getScoreboard();
        Objective sidebar = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (sidebar == null) {
            return null;
        }

        Collection<PlayerScoreEntry> rows = scoreboard.listPlayerScores(sidebar);
        for (PlayerScoreEntry row : rows) {
            if (row.isHidden()) {
                continue;
            }

            MoneyMatch match = parseCandidate(row.owner());
            if (match != null) return match;

            match = parseCandidate(row.ownerName().getString());
            if (match != null) return match;

            if (row.display() != null) {
                match = parseCandidate(row.display().getString());
                if (match != null) return match;
            }

            PlayerTeam team = scoreboard.getPlayersTeam(row.owner());
            if (team != null) {
                String decorated = team.getPlayerPrefix().getString()
                        + row.ownerName().getString()
                        + team.getPlayerSuffix().getString();
                match = parseCandidate(decorated);
                if (match != null) return match;
            }
        }
        return null;
    }

    private static MoneyMatch parseCandidate(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String plain = text.replaceAll("(?i)§[0-9A-FK-OR]", "");
        Matcher matcher = MONEY_PATTERN.matcher(plain);
        if (!matcher.find()) {
            return null;
        }

        try {
            BigDecimal amount = new BigDecimal(matcher.group(1).replace(',', '.'));
            String suffix = matcher.group(2) == null
                    ? ""
                    : matcher.group(2).toLowerCase(Locale.ROOT);
            BigDecimal multiplier = switch (suffix) {
                case "k" -> BigDecimal.valueOf(1_000L);
                case "m" -> BigDecimal.valueOf(1_000_000L);
                case "b" -> BigDecimal.valueOf(1_000_000_000L);
                default -> BigDecimal.ONE;
            };
            return new MoneyMatch(amount.multiply(multiplier).doubleValue(), matcher.group());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static void renderCutscene(GuiGraphicsExtractor graphics) {
        if (!enabled || activeTier == Tier.NONE || System.currentTimeMillis() >= cutsceneEndsAt) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }

        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int centerX = width / 2;
        long remaining = cutsceneEndsAt - System.currentTimeMillis();
        int fadeAlpha = remaining < 650L ? (int) (204 * Math.max(0L, remaining) / 650L) : 204;
        int panel = (fadeAlpha << 24) | 0x101827;
        int accent = 0xFFFFC94A;
        String title;
        String subtitle;

        switch (activeTier) {
            case LOW -> {
                int panelWidth = Math.min(320, width - 24);
                int panelHeight = 76;
                int left = centerX - panelWidth / 2;
                int top = height / 3 - panelHeight / 2;
                graphics.fill(left, top, left + panelWidth, top + panelHeight, panel);
                graphics.fill(left, top, left + 4, top + panelHeight, accent);
                title = "MILLIONAIRE";
                subtitle = "Balance reached " + activeBalanceText;
                graphics.centeredText(client.font, title, centerX, top + 17, 0xFFFFFFFF);
                graphics.centeredText(client.font, subtitle, centerX, top + 43, 0xFFFFD978);
            }
            case MIDDLE -> {
                int panelWidth = Math.min(500, width - 28);
                int panelHeight = 132;
                int left = centerX - panelWidth / 2;
                int top = height / 3 - panelHeight / 2;
                graphics.fill(left, top, left + panelWidth, top + panelHeight, panel);
                graphics.fill(left, top, left + panelWidth, top + 5, accent);
                title = "MILLIONAIRE STATUS";
                subtitle = "You've reached " + activeBalanceText;
                graphics.centeredText(client.font, title, centerX, top + 38, 0xFFFFFFFF);
                graphics.centeredText(client.font, subtitle, centerX, top + 70, 0xFFFFD978);
                graphics.centeredText(client.font, "MIDDLE CUTSCENE", centerX, top + 98, 0xFFB8C7DA);
            }
            case FULL -> {
                graphics.fill(0, 0, width, height, (fadeAlpha << 24) | 0x080E18);
                graphics.fill(0, height / 2 - 3, width, height / 2 + 3, accent);
                graphics.fill(0, height / 2 - 3, width, height / 2 + 3, 0xFFFFC94A);
                title = "DONUT LEGEND";
                subtitle = "You've reached " + activeBalanceText;
                graphics.centeredText(client.font, title, centerX, height / 2 - 38, 0xFFFFFFFF);
                graphics.centeredText(client.font, subtitle, centerX, height / 2 + 22, 0xFFFFD978);
                graphics.centeredText(client.font, "FULL SCREEN CUTSCENE", centerX, height / 2 + 52, 0xFFB8C7DA);
            }
            default -> {
                return;
            }
        }
    }

    private record MoneyMatch(double amount, String visibleText) {
    }

    private enum Tier {
        UNKNOWN,
        NONE,
        LOW,
        MIDDLE,
        FULL;

        private static Tier fromAmount(double amount) {
            if (amount < 1_000_000D) return NONE;
            if (amount < 30_000_000D) return LOW;
            if (amount < 90_000_000D) return MIDDLE;
            return FULL;
        }
    }
}
