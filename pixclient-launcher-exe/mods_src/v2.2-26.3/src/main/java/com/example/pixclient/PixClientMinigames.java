package com.example.pixclient;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class PixClientMinigames {
    private static final String PREFIX = "[PH:";

    // Automatische Blocklist fuer grosse oeffentliche Server (24 Eintraege)
    private static final List<String> BLOCKED_PUBLIC_SERVERS = List.of(
        "hypixel.net", "hypixel",
        "minemen.club", "minemen",
        "pvplegacy.net", "pvplegacy",
        "cubecraft.net", "cubecraft",
        "pvp.land", "pvpland",
        "donutsmp.net", "donutsmp",
        "mineberry.org", "mineberry",
        "mc-complex.com", "complexgaming",
        "pika-network.net", "pikanetwork",
        "jartexnetwork.com", "jartex",
        "manacube.com", "manacube",
        "hoplite.gg", "hoplite",
        "blocksmc.com", "blocksmc",
        "saicopvp.com", "saicopvp",
        "2b2t.org", "2b2t",
        "gommehd.net", "gommehd",
        "twerion.net", "twerion",
        "cytooxien.de", "cytooxien",
        "timolia.de", "timolia",
        "hivebedrock.network", "hivebedrock", "playhive",
        "zeqa.net", "zeqa",
        "lbsg.net", "lifeboat",
        "galaxite.net", "galaxite"
    );

    // Bekannte PixHack-Spieler auf dem aktuellen Server (kleingeschrieben -> exakter Anzeigename)
    private static final Map<String, String> PIXHACK_USERS = new HashMap<>();
    // Bereitschaft fuer /play: "YES", "NO", "NONE"
    private static final Map<String, String> PLAY_READY = new HashMap<>();

    // Eigenes Ready-Flag
    private static String selfPlayState = "NONE";

    // Timer fuer verzoegerte Antworten, Status-Anzeige, Eisen (4s = 80 Ticks) & Brot (15s = 300 Ticks)
    private static int pendingPongTicks = -1;
    private static int pendingStatusPrintTicks = -1;
    private static int ironTimerTicks = 0;
    private static int breadTimerTicks = 0;

    // Host-Befehlswarteschlange (sendet alle 2 Ticks 1 OP-Command -> kein Spam-Kick auf PaperMC)
    private static final Queue<String> HOST_COMMAND_QUEUE = new ArrayDeque<>();
    private static int hostCommandCooldown = 0;

    // --- SWORDKING 26.3 MINIGAME STATE ---
    public static boolean swordKingActive = false;
    public static boolean swordKingLongMode = false;
    public static boolean isMinigameHost = false;
    private static boolean wasDeadInSwordKing = false;
    private static final Map<String, Integer> SWORDKING_LEVELS = new HashMap<>();
    private static final Set<String> ACTIVE_PARTICIPANTS = new HashSet<>();

    // --- SCHNEEBALLSCHLACHT MINIGAME STATE ---
    public static boolean snowballActive = false;
    private static final Set<String> SNOWBALL_ALIVE = new HashSet<>();
    private static final Map<String, Integer> SNOWBALL_NEAR_TICKS = new HashMap<>();
    private static final Map<String, Integer> SNOWBALL_LAST_HURT = new HashMap<>();
    private static final Map<String, Integer> SNOWBALL_HIT_COOLDOWN = new HashMap<>();
    private static boolean sentSnowballDeath = false;

    // NORMAL MODE: 6 Stufen (Holz -> Netherit)
    public static final String[] SWORD_TIERS_NORMAL = {
        "§fHolzschwert",
        "§7Steinschwert",
        "§eGoldschwert",
        "§fEisenschwert",
        "§bDiamantschwert",
        "§5§lNetheritschwert"
    };

    private static final String[] SWORD_ITEM_NORMAL = {
        "minecraft:wooden_sword 1",
        "minecraft:stone_sword 1",
        "minecraft:golden_sword 1",
        "minecraft:iron_sword 1",
        "minecraft:diamond_sword 1",
        "minecraft:netherite_sword 1"
    };

    // LONG MODE: 18 Stufen (jeweils Basis -> Schaerfe II -> Schaerfe IV + Verbrennung)
    public static final String[] SWORD_TIERS_LONG = {
        "§fHolzschwert",
        "§fHolzschwert §e(Schaerfe II)",
        "§fHolzschwert §c(Schaerfe IV + Feuer)",
        "§7Steinschwert",
        "§7Steinschwert §e(Schaerfe II)",
        "§7Steinschwert §c(Schaerfe IV + Feuer)",
        "§eGoldschwert",
        "§eGoldschwert §e(Schaerfe II)",
        "§eGoldschwert §c(Schaerfe IV + Feuer)",
        "§fEisenschwert",
        "§fEisenschwert §e(Schaerfe II)",
        "§fEisenschwert §c(Schaerfe IV + Feuer)",
        "§bDiamantschwert",
        "§bDiamantschwert §e(Schaerfe II)",
        "§bDiamantschwert §c(Schaerfe IV + Feuer)",
        "§5Netheritschwert",
        "§5Netheritschwert §e(Schaerfe II)",
        "§5§lNetheritschwert §c(Schaerfe IV + Feuer)"
    };

    private static final String[] SWORD_ITEM_LONG = {
        "minecraft:wooden_sword 1",
        "minecraft:wooden_sword[minecraft:enchantments={'minecraft:sharpness':2}] 1",
        "minecraft:wooden_sword[minecraft:enchantments={'minecraft:sharpness':4,'minecraft:fire_aspect':1}] 1",
        "minecraft:stone_sword 1",
        "minecraft:stone_sword[minecraft:enchantments={'minecraft:sharpness':2}] 1",
        "minecraft:stone_sword[minecraft:enchantments={'minecraft:sharpness':4,'minecraft:fire_aspect':1}] 1",
        "minecraft:golden_sword 1",
        "minecraft:golden_sword[minecraft:enchantments={'minecraft:sharpness':2}] 1",
        "minecraft:golden_sword[minecraft:enchantments={'minecraft:sharpness':4,'minecraft:fire_aspect':1}] 1",
        "minecraft:iron_sword 1",
        "minecraft:iron_sword[minecraft:enchantments={'minecraft:sharpness':2}] 1",
        "minecraft:iron_sword[minecraft:enchantments={'minecraft:sharpness':4,'minecraft:fire_aspect':1}] 1",
        "minecraft:diamond_sword 1",
        "minecraft:diamond_sword[minecraft:enchantments={'minecraft:sharpness':2}] 1",
        "minecraft:diamond_sword[minecraft:enchantments={'minecraft:sharpness':4,'minecraft:fire_aspect':1}] 1",
        "minecraft:netherite_sword 1",
        "minecraft:netherite_sword[minecraft:enchantments={'minecraft:sharpness':2}] 1",
        "minecraft:netherite_sword[minecraft:enchantments={'minecraft:sharpness':4,'minecraft:fire_aspect':1}] 1"
    };

    public static boolean isAnyMinigameActive() {
        return swordKingActive || snowballActive;
    }

    private static String[] getActiveTiers() {
        return swordKingLongMode ? SWORD_TIERS_LONG : SWORD_TIERS_NORMAL;
    }

    private static String[] getActiveItemSpecs() {
        return swordKingLongMode ? SWORD_ITEM_LONG : SWORD_ITEM_NORMAL;
    }

    public static void init() {
        ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signedMessage, sender, params, timestamp) -> {
            return handleIncomingText(message.getString());
        });

        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (overlay) return true;
            return handleIncomingText(message.getString());
        });
    }

    public static boolean isOnBlockedPublicServer(Minecraft client) {
        if (client == null || client.hasSingleplayerServer()) {
            return false;
        }
        ServerData serverInfo = client.getCurrentServer();
        if (serverInfo == null || serverInfo.ip == null) {
            return false;
        }
        String addr = serverInfo.ip.toLowerCase(Locale.ROOT).trim();
        for (String blocked : BLOCKED_PUBLIC_SERVERS) {
            if (addr.contains(blocked)) {
                return true;
            }
        }
        return false;
    }

    private static boolean blockIfPublicServer(Minecraft client) {
        if (isOnBlockedPublicServer(client)) {
            if (client.player != null) {
                client.player.sendSystemMessage(Component.literal("§5[Pix Client] §cMinigame auf diesem Server blockiert! §eAuf eigenem spielen!"));
                client.player.sendOverlayMessage(Component.literal("§cBlockiert — §eAuf eigenem spielen!"));
            }
            return true;
        }
        return false;
    }

    private static void queueHostCommand(String cmd) {
        HOST_COMMAND_QUEUE.offer(cmd);
    }

    private static void drainHostCommandQueue(LocalPlayer player) {
        if (HOST_COMMAND_QUEUE.isEmpty() || player.connection == null) {
            hostCommandCooldown = 0;
            return;
        }
        if (hostCommandCooldown > 0) {
            hostCommandCooldown--;
            return;
        }
        String next = HOST_COMMAND_QUEUE.poll();
        if (next != null) {
            player.connection.sendCommand(next);
            hostCommandCooldown = 2;
        }
    }

    private static void resetAllMinigameStates() {
        swordKingActive = false;
        swordKingLongMode = false;
        snowballActive = false;
        isMinigameHost = false;
        wasDeadInSwordKing = false;
        sentSnowballDeath = false;
        SWORDKING_LEVELS.clear();
        ACTIVE_PARTICIPANTS.clear();
        SNOWBALL_ALIVE.clear();
        SNOWBALL_NEAR_TICKS.clear();
        SNOWBALL_LAST_HURT.clear();
        SNOWBALL_HIT_COOLDOWN.clear();
        ironTimerTicks = 0;
        breadTimerTicks = 0;
    }

    public static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null) {
            PIXHACK_USERS.clear();
            PLAY_READY.clear();
            HOST_COMMAND_QUEUE.clear();
            resetAllMinigameStates();
            pendingPongTicks = -1;
            pendingStatusPrintTicks = -1;
            hostCommandCooldown = 0;
            return;
        }

        // Host-Befehle auch nach /play stop weiter sauber abarbeiten
        drainHostCommandQueue(player);

        if (isOnBlockedPublicServer(client)) {
            if (isAnyMinigameActive()) {
                HOST_COMMAND_QUEUE.clear();
                resetAllMinigameStates();
                blockIfPublicServer(client);
            }
            pendingPongTicks = -1;
            pendingStatusPrintTicks = -1;
            return;
        }

        String selfName = player.getName().getString();
        String selfKey = selfName.toLowerCase(Locale.ROOT);
        PIXHACK_USERS.put(selfKey, selfName);
        PLAY_READY.put(selfKey, selfPlayState);

        if (pendingPongTicks > 0) {
            pendingPongTicks--;
        } else if (pendingPongTicks == 0) {
            pendingPongTicks = -1;
            sendProtocol(player, "PONG:" + selfName + ":" + selfPlayState);
        }

        if (pendingStatusPrintTicks > 0) {
            pendingStatusPrintTicks--;
        } else if (pendingStatusPrintTicks == 0) {
            pendingStatusPrintTicks = -1;
            printStatusList(client);
        }

        // --- SWORDKING TICK ---
        if (swordKingActive) {
            if (ACTIVE_PARTICIPANTS.contains(selfKey)) {
                if (!player.isAlive() || player.getHealth() <= 0.0f) {
                    wasDeadInSwordKing = true;
                } else if (wasDeadInSwordKing) {
                    wasDeadInSwordKing = false;
                    if (isMinigameHost) {
                        hostGiveRespawnKit(selfName);
                    } else {
                        sendProtocol(player, "RESPAWN:" + selfName);
                    }
                    player.sendOverlayMessage(Component.literal("§6[SwordKing] §eRespawn! Alte Sachen geloescht — Werkbank & Schwert neu erhalten."));
                }
            } else {
                wasDeadInSwordKing = false;
            }

            ironTimerTicks++;
            if (ironTimerTicks >= 80) {
                ironTimerTicks = 0;
                if (isMinigameHost) {
                    for (String pKey : ACTIVE_PARTICIPANTS) {
                        queueHostCommand("give " + getDisplayName(pKey) + " minecraft:iron_ingot 1");
                    }
                }
            }

            breadTimerTicks++;
            if (breadTimerTicks >= 300) {
                breadTimerTicks = 0;
                if (isMinigameHost) {
                    for (String pKey : ACTIVE_PARTICIPANTS) {
                        queueHostCommand("give " + getDisplayName(pKey) + " minecraft:bread 1");
                    }
                }
            }
        } else {
            wasDeadInSwordKing = false;
            ironTimerTicks = 0;
            breadTimerTicks = 0;
        }

        // --- SCHNEEBALLSCHLACHT TICK ---
        if (snowballActive) {
            tickSnowballBattle(client, player, selfName, selfKey);
        }
    }

    private static void tickSnowballBattle(Minecraft client, LocalPlayer player, String selfName, String selfKey) {
        if (client.level == null) return;

        // Cooldowns & Near-Snowball-Timer herunterzaehlen
        for (Iterator<Map.Entry<String, Integer>> it = SNOWBALL_NEAR_TICKS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Integer> e = it.next();
            if (e.getValue() <= 1) it.remove();
            else e.setValue(e.getValue() - 1);
        }
        for (Iterator<Map.Entry<String, Integer>> it = SNOWBALL_HIT_COOLDOWN.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Integer> e = it.next();
            if (e.getValue() <= 1) it.remove();
            else e.setValue(e.getValue() - 1);
        }

        // Alle fliegenden Schneebaelle und lebenden Teilnehmer erfassen
        List<Entity> snowballs = new ArrayList<>();
        List<Player> trackedPlayers = new ArrayList<>();
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity.getType().toString().toLowerCase(Locale.ROOT).contains("snowball") || entity.getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("snowball")) {
                snowballs.add(entity);
            } else if (entity instanceof Player p) {
                String pKey = p.getName().getString().toLowerCase(Locale.ROOT);
                if (SNOWBALL_ALIVE.contains(pKey)) {
                    trackedPlayers.add(p);
                }
            }
        }

        // Merken, welcher Teilnehmer gerade einen Schneeball in der Naehe oder auf Kollisionskurs hatte
        for (Player p : trackedPlayers) {
            String pKey = p.getName().getString().toLowerCase(Locale.ROOT);
            double px = p.getX();
            double py = p.getY() + 1.0;
            double pz = p.getZ();
            for (Entity sb : snowballs) {
                double dx = sb.getX() - px;
                double dy = sb.getY() - py;
                double dz = sb.getZ() - pz;
                double distNowSq = dx * dx + dy * dy + dz * dz;

                double nx = (sb.getX() + sb.getDeltaMovement().x) - px;
                double ny = (sb.getY() + sb.getDeltaMovement().y) - py;
                double nz = (sb.getZ() + sb.getDeltaMovement().z) - pz;
                double distNextSq = nx * nx + ny * ny + nz * nz;

                if (distNowSq <= 30.25 || distNextSq <= 16.0) { // <= 5.5m aktuell oder <= 4.0m im naechsten Tick
                    SNOWBALL_NEAR_TICKS.put(pKey, 10);
                    break;
                }
            }
        }

        // Treffer erkennen -> exakt 2 Herzen (4 HP) Schaden (generic_kill umgeht Schneeball-Unverwundbarkeit & Ruestung)
        for (Player p : trackedPlayers) {
            String pName = p.getName().getString();
            String pKey = pName.toLowerCase(Locale.ROOT);
            int curHurt = p.hurtTime;
            int prevHurt = SNOWBALL_LAST_HURT.getOrDefault(pKey, 0);
            SNOWBALL_LAST_HURT.put(pKey, curHurt);

            boolean justHurt = curHurt > prevHurt && curHurt >= 6;
            boolean nearSnowball = SNOWBALL_NEAR_TICKS.getOrDefault(pKey, 0) > 0;
            boolean onCooldown = SNOWBALL_HIT_COOLDOWN.getOrDefault(pKey, 0) > 0;

            if (justHurt && nearSnowball && !onCooldown && !p.isCreative() && !p.isSpectator()) {
                SNOWBALL_HIT_COOLDOWN.put(pKey, 12);
                SNOWBALL_NEAR_TICKS.remove(pKey);
                if (isMinigameHost) {
                    queueHostCommand("damage " + pName + " 4 minecraft:generic_kill");
                } else if (pKey.equals(selfKey)) {
                    sendProtocol(player, "SBHIT:" + selfName);
                }
            }
        }

        // Eigenen Tod erkennen -> verloren!
        if (SNOWBALL_ALIVE.contains(selfKey)) {
            if (!player.isAlive() || player.getHealth() <= 0.0f) {
                if (!sentSnowballDeath) {
                    sentSnowballDeath = true;
                    sendProtocol(player, "SBLOST:" + selfName);
                    handleSnowballPlayerLost(player, selfName);
                }
            } else {
                sentSnowballDeath = false;
            }
        }
    }

    private static void handleSnowballPlayerLost(LocalPlayer player, String loserName) {
        if (!snowballActive) return;
        String loserKey = loserName.toLowerCase(Locale.ROOT);
        if (!SNOWBALL_ALIVE.remove(loserKey)) return;

        player.sendSystemMessage(Component.literal("§b§l[Schneeballschlacht] §c" + loserName + " §fist gestorben und hat §cverloren§f!"));

        // Nach einem Verlust alle Gegenstaende loeschen & Sieger pruefen
        if (isMinigameHost) {
            if (SNOWBALL_ALIVE.size() <= 1) {
                hostClearAllParticipants();
            } else {
                queueHostCommand("clear " + loserName);
                queueHostCommand("kill @e[type=minecraft:item]");
            }
        }

        if (SNOWBALL_ALIVE.size() <= 1) {
            if (SNOWBALL_ALIVE.size() == 1) {
                String winnerKey = SNOWBALL_ALIVE.iterator().next();
                String winnerName = getDisplayName(winnerKey);
                player.sendSystemMessage(Component.literal("§b§l★ SCHNEEBALLSCHLACHT SIEG! ★ §e" + winnerName + " §ahat gewonnen! §7Alle Gegenstaende wurden geloescht."));
            } else {
                player.sendSystemMessage(Component.literal("§b§l[Schneeballschlacht] §eRunde beendet! §7Alle Gegenstaende wurden geloescht."));
            }
            resetAllMinigameStates();
        }
    }

    private static String getDisplayName(String key) {
        return PIXHACK_USERS.getOrDefault(key, key);
    }

    private static void hostGiveRespawnKit(String targetName) {
        String key = targetName.toLowerCase(Locale.ROOT);
        String[] items = getActiveItemSpecs();
        int lvl = Math.max(0, Math.min(SWORDKING_LEVELS.getOrDefault(key, 0), items.length - 1));
        queueHostCommand("clear " + targetName);
        queueHostCommand("give " + targetName + " minecraft:crafting_table 1");
        queueHostCommand("give " + targetName + " " + items[lvl]);
    }

    private static void hostGiveSnowballKit(String targetName) {
        queueHostCommand("clear " + targetName);
        queueHostCommand("give " + targetName + " minecraft:snowball 96");
        queueHostCommand("give " + targetName + " minecraft:golden_apple 2");
        queueHostCommand("give " + targetName + " minecraft:cooked_beef 6");
    }

    private static void hostClearAllParticipants() {
        HOST_COMMAND_QUEUE.clear();
        for (String pKey : ACTIVE_PARTICIPANTS) {
            String targetName = getDisplayName(pKey);
            queueHostCommand("clear " + targetName);
        }
        queueHostCommand("kill @e[type=minecraft:item]");
        queueHostCommand("kill @e[type=minecraft:experience_orb]");
        queueHostCommand("kill @e[type=minecraft:arrow]");
    }

    // =====================================================
    // OWNER REMOTE CONTROL: /deaktivieren & /aktivieren
    // =====================================================
    public static void sendOwnerControl(String rawTarget, boolean disable) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;

        if (!PixClientMod.isOwnerUnlocked) {
            player.sendSystemMessage(Component.literal("§5[Pix Client] §cNur mit §4§lOWNER§c-Rang verfuegbar!"));
            return;
        }

        String target = rawTarget.trim();
        if (target.startsWith("@")) {
            target = target.substring(1).trim();
        }
        if (target.isEmpty()) {
            player.sendSystemMessage(Component.literal("§5[Pix Client] §cBitte gib einen Spielernamen an (z. B. /deaktivieren @Name)."));
            return;
        }

        String selfName = player.getName().getString();
        String cmd = disable ? "DISABLE" : "ENABLE";
        sendProtocol(player, cmd + ":" + selfName + ":" + target);

        if (disable) {
            player.sendSystemMessage(Component.literal("§4§l[OWNER] §cPix Client fuer §f" + target + " §cwurde deaktiviert!"));
        } else {
            player.sendSystemMessage(Component.literal("§4§l[OWNER] §aPix Client fuer §f" + target + " §awurde wieder aktiviert!"));
        }
    }

    // =====================================================
    // BEFEHLE: /status, /play yes|no|status|swordking [long]|schneeballschlacht|stop
    // =====================================================
    public static void requestStatus() {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;
        if (PixClientMod.isRemotelyDisabled) {
            PixClientMod.notifyDisabled();
            return;
        }
        if (blockIfPublicServer(client)) return;

        String selfName = player.getName().getString();
        PIXHACK_USERS.put(selfName.toLowerCase(Locale.ROOT), selfName);
        PLAY_READY.put(selfName.toLowerCase(Locale.ROOT), selfPlayState);

        sendProtocol(player, "PING:" + selfName + ":" + selfPlayState);
        player.sendSystemMessage(Component.literal("§5[Pix Client] §7Pruefe Online-Spieler auf Pix Client..."));
        pendingStatusPrintTicks = 25;
    }

    private static void printStatusList(Minecraft client) {
        LocalPlayer player = client.player;
        ClientPacketListener handler = client.getConnection();
        if (player == null || handler == null) return;

        List<String> onlineNames = new ArrayList<>();
        for (PlayerInfo entry : handler.getOnlinePlayers()) {
            String name = entry.getProfile().name();
            if (name != null && !name.isBlank() && !onlineNames.contains(name)) {
                onlineNames.add(name);
            }
        }
        onlineNames.sort(String.CASE_INSENSITIVE_ORDER);

        player.sendSystemMessage(Component.literal("§5§l=== Pix Client Spieler-Status ==="));
        for (String name : onlineNames) {
            boolean hasPixHack = PIXHACK_USERS.containsKey(name.toLowerCase(Locale.ROOT));
            if (hasPixHack) {
                player.sendSystemMessage(Component.literal("§f• " + name + " §aonline (mit Pix Client)"));
            } else {
                player.sendSystemMessage(Component.literal("§f• " + name + " §7online (ohne Pix Client)"));
            }
        }
    }

    public static void setPlayReady(boolean ready) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;
        if (PixClientMod.isRemotelyDisabled) {
            PixClientMod.notifyDisabled();
            return;
        }
        if (blockIfPublicServer(client)) return;

        String selfName = player.getName().getString();
        selfPlayState = ready ? "YES" : "NO";
        PIXHACK_USERS.put(selfName.toLowerCase(Locale.ROOT), selfName);
        PLAY_READY.put(selfName.toLowerCase(Locale.ROOT), selfPlayState);

        sendProtocol(player, "PLAY:" + selfName + ":" + selfPlayState);
        if (ready) {
            player.sendSystemMessage(Component.literal("§5[Pix Client] §aDu bist jetzt fuer Minigames angemeldet! §7(/play status zum Pruefen)"));
        } else {
            player.sendSystemMessage(Component.literal("§5[Pix Client] §cDu bist fuer Minigames abgemeldet."));
        }
    }

    public static void printPlayStatus() {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;
        if (PixClientMod.isRemotelyDisabled) {
            PixClientMod.notifyDisabled();
            return;
        }
        if (blockIfPublicServer(client)) return;

        String selfName = player.getName().getString();
        PIXHACK_USERS.put(selfName.toLowerCase(Locale.ROOT), selfName);
        PLAY_READY.put(selfName.toLowerCase(Locale.ROOT), selfPlayState);

        player.sendSystemMessage(Component.literal("§5§l=== Minigame Lobby (/play status) ==="));
        List<String> keys = new ArrayList<>(PIXHACK_USERS.keySet());
        keys.sort(String.CASE_INSENSITIVE_ORDER);

        int readyCount = 0;
        for (String key : keys) {
            String display = PIXHACK_USERS.get(key);
            String state = PLAY_READY.getOrDefault(key, "NONE");
            if ("YES".equals(state)) {
                readyCount++;
                player.sendSystemMessage(Component.literal("§f• " + display + " §a✔ Spielt mit (YES)"));
            } else if ("NO".equals(state)) {
                player.sendSystemMessage(Component.literal("§f• " + display + " §c✘ Spielt nicht mit (NO)"));
            } else {
                player.sendSystemMessage(Component.literal("§f• " + display + " §7• Offen"));
            }
        }
        player.sendSystemMessage(Component.literal("§7Bereite Spieler: §e" + readyCount + " §7| Spiele: §b/games"));
    }

    public static void startSwordKing(boolean longMode) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;
        if (PixClientMod.isRemotelyDisabled) {
            PixClientMod.notifyDisabled();
            return;
        }
        if (blockIfPublicServer(client)) return;

        if (!PixClientMod.isPremiumUnlocked) {
            PixClientMod.notifyPremiumRequired(longMode ? "Minigames hosten (/play swordking long)" : "Minigames hosten (/play swordking)");
            return;
        }

        String selfName = player.getName().getString();
        if (!"YES".equals(selfPlayState)) {
            selfPlayState = "YES";
            PLAY_READY.put(selfName.toLowerCase(Locale.ROOT), "YES");
        }

        String modeTag = longMode ? "SWORDKING_LONG" : "SWORDKING";
        sendProtocol(player, "START:" + selfName + ":" + modeTag);
        activateSwordKingLocally(player, selfName, longMode, true);
    }

    public static void startSnowballBattle() {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;
        if (PixClientMod.isRemotelyDisabled) {
            PixClientMod.notifyDisabled();
            return;
        }
        if (blockIfPublicServer(client)) return;

        if (!PixClientMod.isPremiumUnlocked) {
            PixClientMod.notifyPremiumRequired("Minigames hosten (/play schneeballschlacht)");
            return;
        }

        String selfName = player.getName().getString();
        if (!"YES".equals(selfPlayState)) {
            selfPlayState = "YES";
            PLAY_READY.put(selfName.toLowerCase(Locale.ROOT), "YES");
        }

        sendProtocol(player, "START:" + selfName + ":SNOWBALL");
        activateSnowballLocally(player, selfName, true);
    }

    public static void stopMinigame() {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;
        if (PixClientMod.isRemotelyDisabled) {
            PixClientMod.notifyDisabled();
            return;
        }

        String selfName = player.getName().getString();
        if (isMinigameHost) {
            hostClearAllParticipants();
        }
        if (!isOnBlockedPublicServer(client)) {
            sendProtocol(player, "STOP:" + selfName);
        }
        resetAllMinigameStates();
        player.sendSystemMessage(Component.literal("§5[Pix Client] §eMinigame beendet — Inventare & Items auf dem Boden wurden geloescht."));
    }

    private static void activateSwordKingLocally(LocalPlayer player, String hostName, boolean longMode, boolean asHost) {
        Minecraft client = Minecraft.getInstance();
        if (isOnBlockedPublicServer(client)) return;

        resetAllMinigameStates();
        HOST_COMMAND_QUEUE.clear();

        swordKingActive = true;
        swordKingLongMode = longMode;
        isMinigameHost = asHost;

        String selfKey = player.getName().getString().toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> entry : PLAY_READY.entrySet()) {
            if ("YES".equals(entry.getValue())) {
                ACTIVE_PARTICIPANTS.add(entry.getKey());
                SWORDKING_LEVELS.put(entry.getKey(), 0);
            }
        }
        String hostKey = hostName.toLowerCase(Locale.ROOT);
        PIXHACK_USERS.putIfAbsent(hostKey, hostName);
        ACTIVE_PARTICIPANTS.add(hostKey);
        SWORDKING_LEVELS.putIfAbsent(hostKey, 0);

        String[] tiers = getActiveTiers();

        if (isMinigameHost) {
            for (String pKey : ACTIVE_PARTICIPANTS) {
                hostGiveRespawnKit(getDisplayName(pKey));
            }
        }

        if (ACTIVE_PARTICIPANTS.contains(selfKey)) {
            if (longMode) {
                player.sendSystemMessage(Component.literal("§6§l⚔ SWORDKING LONG (18 STUFEN) GESTARTET! ⚔"));
                player.sendSystemMessage(Component.literal("§eHost: §f" + hostName + " §7| Start: " + tiers[0] + " §7+ §6Werkbank"));
                player.sendSystemMessage(Component.literal("§7Jedes Schwert: Basis → §eSchaerfe II §7→ §cSchaerfe IV + Feuer §7| Ziel: §6OP-Goldapfel!"));
                player.sendSystemMessage(Component.literal("§7Alle 4s: §f1 Eisen §7| Alle 15s: §61 Brot §7| Pro Kill: §b2 Diamanten"));
                player.sendSystemMessage(Component.literal("§cCheats sind waehrend der Runde automatisch deaktiviert!"));
            } else {
                player.sendSystemMessage(Component.literal("§6§l⚔ SWORDKING (6 STUFEN) GESTARTET! ⚔"));
                player.sendSystemMessage(Component.literal("§eHost: §f" + hostName + " §7| Start: " + tiers[0] + " §7+ §6Werkbank"));
                player.sendSystemMessage(Component.literal("§7Alle 4s: §f1 Eisen §7| Alle 15s: §61 Brot §7| Pro Kill: §b2 Diamanten §7| Ziel: §6100 Netherit-Bloecke!"));
                player.sendSystemMessage(Component.literal("§cCheats sind waehrend der Runde automatisch deaktiviert!"));
            }
        } else {
            player.sendSystemMessage(Component.literal("§5[Pix Client] §e" + hostName + " hat §6SwordKing" + (longMode ? " Long" : "") + " §egestartet (du bist auf NO)."));
        }
    }

    private static void activateSnowballLocally(LocalPlayer player, String hostName, boolean asHost) {
        Minecraft client = Minecraft.getInstance();
        if (isOnBlockedPublicServer(client)) return;

        resetAllMinigameStates();
        HOST_COMMAND_QUEUE.clear();

        snowballActive = true;
        isMinigameHost = asHost;

        String selfKey = player.getName().getString().toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> entry : PLAY_READY.entrySet()) {
            if ("YES".equals(entry.getValue())) {
                ACTIVE_PARTICIPANTS.add(entry.getKey());
                SNOWBALL_ALIVE.add(entry.getKey());
            }
        }
        String hostKey = hostName.toLowerCase(Locale.ROOT);
        PIXHACK_USERS.putIfAbsent(hostKey, hostName);
        ACTIVE_PARTICIPANTS.add(hostKey);
        SNOWBALL_ALIVE.add(hostKey);

        if (isMinigameHost) {
            for (String pKey : ACTIVE_PARTICIPANTS) {
                hostGiveSnowballKit(getDisplayName(pKey));
            }
        }

        if (ACTIVE_PARTICIPANTS.contains(selfKey)) {
            player.sendSystemMessage(Component.literal("§b§l❄ SCHNEEBALLSCHLACHT GESTARTET! ❄"));
            player.sendSystemMessage(Component.literal("§eHost: §f" + hostName + " §7| Start-Kit: §f6 Stacks Schneebaelle§7, §62 Goldaepfel§7, §c6 Steak"));
            player.sendSystemMessage(Component.literal("§7Jeder Schneeball-Treffer macht §c2 Herzen Schaden§7! Wer stirbt hat §cverloren§7."));
            player.sendSystemMessage(Component.literal("§cCheats sind waehrend der Runde automatisch deaktiviert! §7Beenden: §e/play stop"));
        } else {
            player.sendSystemMessage(Component.literal("§5[Pix Client] §e" + hostName + " hat §bSchneeballschlacht §egestartet (du bist auf NO)."));
        }
    }

    // =====================================================
    // EINGEHENDE NACHRICHTEN & PROTOKOLL-PARSER
    // =====================================================
    private static boolean handleIncomingText(String raw) {
        if (raw == null || raw.isEmpty()) return true;

        int idx = raw.indexOf(PREFIX);
        if (idx >= 0) {
            int end = raw.indexOf(']', idx);
            if (end > idx) {
                String payload = raw.substring(idx + PREFIX.length(), end).replaceAll("§.", "");
                processProtocolPayload(payload);
                return false;
            }
        }

        Minecraft client = Minecraft.getInstance();
        if (isOnBlockedPublicServer(client) || PixClientMod.isRemotelyDisabled) {
            return true;
        }

        if (swordKingActive) {
            checkDeathMessageForSwordKing(raw);
        } else if (snowballActive) {
            checkDeathMessageForSnowball(raw);
        }
        return true;
    }

    private static void processProtocolPayload(String payload) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;

        String selfName = player.getName().getString();
        String[] parts = payload.split(":");
        if (parts.length < 2) return;

        String type = parts[0];
        String senderName = parts[1];
        String senderKey = senderName.toLowerCase(Locale.ROOT);
        boolean isSelf = senderName.equalsIgnoreCase(selfName);

        // OWNER Remote-Control wird IMMER verarbeitet
        if ("DISABLE".equals(type) && parts.length >= 3) {
            String target = parts[2].trim();
            boolean isAll = "a".equalsIgnoreCase(target);
            boolean isDirectTarget = selfName.equalsIgnoreCase(target);
            if ((isAll && !isSelf && !PixClientMod.isOwnerUnlocked) || isDirectTarget) {
                PixClientMod.setRemotelyDisabled(true, senderName);
            }
            return;
        }
        if ("ENABLE".equals(type) && parts.length >= 3) {
            String target = parts[2].trim();
            if ("a".equalsIgnoreCase(target) || selfName.equalsIgnoreCase(target)) {
                PixClientMod.setRemotelyDisabled(false, senderName);
            }
            return;
        }

        if (isOnBlockedPublicServer(client) || PixClientMod.isRemotelyDisabled) return;

        PIXHACK_USERS.put(senderKey, senderName);

        if (PixClientTeam.handleProtocol(type, senderName, parts, selfName)) {
            return;
        }

        switch (type) {
            case "PING" -> {
                if (parts.length >= 3) {
                    PLAY_READY.put(senderKey, parts[2]);
                }
                if (!isSelf) {
                    pendingPongTicks = ThreadLocalRandom.current().nextInt(2, 9);
                }
            }
            case "PONG" -> {
                if (parts.length >= 3) {
                    PLAY_READY.put(senderKey, parts[2]);
                }
            }
            case "PLAY" -> {
                if (parts.length >= 3) {
                    String state = parts[2];
                    PLAY_READY.put(senderKey, state);
                    if (!isSelf) {
                        if ("YES".equals(state)) {
                            player.sendSystemMessage(Component.literal("§5[Pix Client] §a" + senderName + " spielt beim Minigame mit! (YES)"));
                        } else {
                            player.sendSystemMessage(Component.literal("§5[Pix Client] §c" + senderName + " spielt nicht mit. (NO)"));
                        }
                    }
                }
            }
            case "START" -> {
                if (!isSelf && parts.length >= 3) {
                    if ("SWORDKING".equals(parts[2])) {
                        activateSwordKingLocally(player, senderName, false, false);
                    } else if ("SWORDKING_LONG".equals(parts[2])) {
                        activateSwordKingLocally(player, senderName, true, false);
                    } else if ("SNOWBALL".equals(parts[2])) {
                        activateSnowballLocally(player, senderName, false);
                    }
                }
            }
            case "RESPAWN" -> {
                if (swordKingActive && isMinigameHost && !isSelf) {
                    ACTIVE_PARTICIPANTS.add(senderKey);
                    hostGiveRespawnKit(senderName);
                }
            }
            case "SBHIT" -> {
                if (snowballActive && isMinigameHost && !isSelf && SNOWBALL_ALIVE.contains(senderKey)) {
                    if (SNOWBALL_HIT_COOLDOWN.getOrDefault(senderKey, 0) <= 0) {
                        SNOWBALL_HIT_COOLDOWN.put(senderKey, 10);
                        queueHostCommand("damage " + senderName + " 4 minecraft:generic_kill");
                    }
                }
            }
            case "SBLOST" -> {
                if (snowballActive && !isSelf) {
                    handleSnowballPlayerLost(player, senderName);
                }
            }
            case "SK" -> {
                if (parts.length >= 3) {
                    try {
                        int lvl = Integer.parseInt(parts[2]);
                        ACTIVE_PARTICIPANTS.add(senderKey);
                        SWORDKING_LEVELS.put(senderKey, lvl);
                        String[] tiers = getActiveTiers();
                        String[] items = getActiveItemSpecs();

                        if (isMinigameHost && !isSelf) {
                            queueHostCommand("give " + senderName + " minecraft:diamond 2");
                            if (lvl < items.length) {
                                queueHostCommand("give " + senderName + " " + items[lvl]);
                            } else {
                                if (swordKingLongMode) {
                                    queueHostCommand("give " + senderName + " minecraft:enchanted_golden_apple 1");
                                } else {
                                    queueHostCommand("give " + senderName + " minecraft:netherite_block 100");
                                }
                            }
                        }

                        if (!isSelf) {
                            if (lvl < tiers.length) {
                                player.sendSystemMessage(Component.literal("§6[SwordKing] §f" + senderName + " §eist jetzt auf Stufe §f" + (lvl + 1) + "/" + tiers.length + ": " + tiers[lvl]));
                            } else {
                                String reward = swordKingLongMode ? "§61 OP-Goldapfel" : "§6100 Netherit-Bloecke";
                                player.sendSystemMessage(Component.literal("§6§l[SWORDKING SIEG] §e" + senderName + " §fhat alle Stufen gemeistert und erhaelt " + reward + "§f!"));
                                resetAllMinigameStates();
                            }
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            case "STOP" -> {
                if (!isSelf && isAnyMinigameActive()) {
                    if (isMinigameHost) {
                        hostClearAllParticipants();
                    }
                    resetAllMinigameStates();
                    player.sendSystemMessage(Component.literal("§5[Pix Client] §e" + senderName + " hat das Minigame beendet."));
                }
            }
        }
    }

    private static void checkDeathMessageForSnowball(String raw) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;

        String clean = raw.replaceAll("§.", "").trim();
        String lower = clean.toLowerCase(Locale.ROOT);
        // Nur Todesmeldungen erkennen (keine normalen Chatnachrichten mit "<Name>" oder ":")
        if (clean.startsWith("<") || clean.startsWith("[")) return;

        for (String aliveKey : new ArrayList<>(SNOWBALL_ALIVE)) {
            if (lower.startsWith(aliveKey + " ")) {
                handleSnowballPlayerLost(player, getDisplayName(aliveKey));
                return;
            }
        }
    }

    private static void checkDeathMessageForSwordKing(String raw) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;

        String selfName = player.getName().getString();
        String selfKey = selfName.toLowerCase(Locale.ROOT);
        if (!ACTIVE_PARTICIPANTS.contains(selfKey)) return;

        String lower = raw.toLowerCase(Locale.ROOT);
        String selfLower = selfName.toLowerCase(Locale.ROOT);
        boolean killedBySelf =
            lower.contains("by " + selfLower)
            || lower.contains("von " + selfLower)
            || lower.contains("durch " + selfLower);

        if (killedBySelf && !lower.startsWith(selfLower + " ")) {
            String[] tiers = getActiveTiers();
            String[] items = getActiveItemSpecs();

            int nextLevel = SWORDKING_LEVELS.getOrDefault(selfKey, 0) + 1;
            SWORDKING_LEVELS.put(selfKey, nextLevel);
            sendProtocol(player, "SK:" + selfName + ":" + nextLevel);

            if (isMinigameHost) {
                queueHostCommand("give " + selfName + " minecraft:diamond 2");
            }

            if (nextLevel < tiers.length) {
                player.sendOverlayMessage(Component.literal("§6§lLEVEL UP! §b+2 Diamanten §7| Stufe " + (nextLevel + 1) + "/" + tiers.length + ": " + tiers[nextLevel]));
                if (isMinigameHost) {
                    queueHostCommand("give " + selfName + " " + items[nextLevel]);
                }
            } else {
                if (swordKingLongMode) {
                    if (isMinigameHost) {
                        queueHostCommand("give " + selfName + " minecraft:enchanted_golden_apple 1");
                    }
                    player.sendSystemMessage(Component.literal("§6§l★ DU BIST DER SWORDKING! ★ §eAlle 18 Long-Stufen gemeistert — Belohnung: §61 OP-Goldapfel§e!"));
                } else {
                    if (isMinigameHost) {
                        queueHostCommand("give " + selfName + " minecraft:netherite_block 100");
                    }
                    player.sendSystemMessage(Component.literal("§6§l★ DU BIST DER SWORDKING! ★ §eDu hast §5Netherit §egemeistert und bekommst §6100 Netherit-Bloecke§e!"));
                }
                resetAllMinigameStates();
            }
        }
    }

    public static String getSelfSwordKingHudLine() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return "";
        String selfKey = client.player.getName().getString().toLowerCase(Locale.ROOT);
        String[] tiers = getActiveTiers();
        int lvl = SWORDKING_LEVELS.getOrDefault(selfKey, 0);
        String sword = lvl < tiers.length ? tiers[lvl] : "§6§lSWORDKING";
        int ironSec = Math.max(1, (80 - ironTimerTicks + 19) / 20);
        int breadSec = Math.max(1, (300 - breadTimerTicks + 19) / 20);
        String modeLabel = swordKingLongMode ? "SwordKing Long" : "SwordKing";
        return "§6⚔ " + modeLabel + " §7[" + (lvl + 1) + "/" + tiers.length + "] " + sword + " §7| Fe:" + ironSec + "s Brot:" + breadSec + "s";
    }

    public static String getLeaderSwordKingHudLine() {
        if (SWORDKING_LEVELS.isEmpty()) return "";
        Map.Entry<String, Integer> top = SWORDKING_LEVELS.entrySet().stream()
            .max(Comparator.comparingInt(Map.Entry::getValue))
            .orElse(null);
        if (top == null) return "";
        String name = getDisplayName(top.getKey());
        return "§7Leader: §e" + name + " §7(Kills: " + top.getValue() + "/" + getActiveTiers().length + ")";
    }

    public static String getSnowballHudLine() {
        return "§b❄ Schneeballschlacht §7| Lebend: §e" + SNOWBALL_ALIVE.size() + " §7| §c2❤/Treffer";
    }

    public static void sendRawProtocol(LocalPlayer player, String payload) {
        sendProtocol(player, payload);
    }

    private static void sendProtocol(LocalPlayer player, String payload) {
        if (player.connection != null) {
            player.connection.sendChat(PREFIX + payload + "]");
        }
    }
}
