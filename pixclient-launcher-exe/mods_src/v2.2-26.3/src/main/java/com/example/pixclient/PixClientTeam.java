package com.example.pixclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pix Client v2.2 Squad- & Multi-Person-Team-Hunt-System (/team create, /team join, /team hunt)
 * Unterstuetzt beliebig viele Spieler (2, 3, 4, 5+) mit tiefer Echtzeit-Absprache ueber [PH:...]:
 * - Live Target Spotter (TSPOT): teilt exakte Ziel-Koordinaten, sodass entfernte Mitglieder direkt zulaufen
 * - Dynamische Rollenverteilung: BREAKER (Schildbruch), LAVA-TRAPPER, WEB-TRAPPER & INTERCEPTOR/STRIKER
 * - 360-Grad Einkreisung: verteilt alle N Spieler gleichmaessig rund um das Ziel (Zange / Dreieck / Quadrat)
 * - Shield-Break Burst (TACT:SHIELD): wenn BREAKER das Schild bricht, rushen alle 2s voll drauf
 * - Exakte Fallen-Koordinaten (TACT:LAVA / TACT:WEB): Teammitglieder umlaufen genau diesen Block
 * - Turn-basiertes Hit-Staggering + Peel/Deckung wenn ein Teammitglied gerade heilt
 */
public final class PixClientTeam {
    public static String teamName = "";
    public static String teamLeader = "";
    public static String teamHuntTarget = "";
    private static String pendingJoinTeam = "";

    public static final Set<String> TEAM_MEMBERS = new LinkedHashSet<>();
    public static final Map<String, String> KNOWN_TEAMS = new LinkedHashMap<>();

    public static final class MateState {
        public String name;
        public boolean fsfActive;
        public boolean hasLava;
        public boolean hasWeb;
        public boolean hasAxe;
        public boolean healing;
        public int health = 20;
        public int distTenths = 999; // Entfernung zum Ziel in 0.1m (z. B. 32 = 3.2m)
        public long lastSeenMs;
    }

    private static final Map<String, MateState> MATE_STATES = new LinkedHashMap<>();
    private static int syncTickCounter = 0;
    private static int spotTickCounter = 0;

    // Live-Koordination aus Team-Callouts
    private static long allyTrapAvoidUntilMs = 0L;
    private static BlockPos lastAllyTrapPos = null;
    private static long shieldBrokenBurstUntilMs = 0L;
    private static long lastActionBroadcastMs = 0L;
    private static int hitTurnCounter = 0;
    private static long lastAllyHitMs = 0L;

    // Geteilte Ziel-Koordinaten vom Team-Spotter (falls Ziel fuer diesen Client ausser Sichtweite ist)
    private static Vec3 sharedTargetPos = null;
    private static long sharedTargetSeenMs = 0L;

    private PixClientTeam() {}

    public static boolean isInTeam() {
        return teamName != null && !teamName.isEmpty();
    }

    public static boolean isTeamLeader(String playerName) {
        return isInTeam() && playerName != null && teamLeader.equalsIgnoreCase(playerName);
    }

    public static boolean isTeamHuntActive() {
        return isInTeam() && teamHuntTarget != null && !teamHuntTarget.isEmpty();
    }

    public static boolean isTeammate(LivingEntity entity) {
        if (!isInTeam() || !(entity instanceof Player p)) return false;
        return isTeammateName(p.getName().getString());
    }

    public static boolean isTeammateName(String name) {
        if (!isInTeam() || name == null) return false;
        for (String m : TEAM_MEMBERS) {
            if (m.equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    public static boolean shouldAvoidAllyTrap() {
        return System.currentTimeMillis() < allyTrapAvoidUntilMs;
    }

    public static BlockPos getActiveAllyTrapPos() {
        return shouldAvoidAllyTrap() ? lastAllyTrapPos : null;
    }

    public static boolean isShieldBurstActive() {
        return System.currentTimeMillis() < shieldBrokenBurstUntilMs;
    }

    public static Vec3 getSharedTargetPos() {
        if (sharedTargetPos == null) return null;
        if (System.currentTimeMillis() - sharedTargetSeenMs > 5000L) {
            sharedTargetPos = null;
            return null;
        }
        return sharedTargetPos;
    }

    public static boolean isAnyAllyHealing(String selfName) {
        long now = System.currentTimeMillis();
        for (MateState st : MATE_STATES.values()) {
            if (st.name != null && !st.name.equalsIgnoreCase(selfName)
                && st.fsfActive && st.healing && (now - st.lastSeenMs) <= 8000L) {
                return true;
            }
        }
        return false;
    }

    public static Set<String> getKnownTeamNames() {
        return KNOWN_TEAMS.keySet();
    }

    public static int getActiveFighterCount() {
        return getActiveFighters().size();
    }

    private static String sanitizeToken(String raw) {
        if (raw == null) return "";
        return raw.trim().replace(":", "").replace("]", "").replace("[", "").replace(",", "");
    }

    public static void createTeam(String rawName) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;

        String clean = sanitizeToken(rawName);
        if (clean.isEmpty()) {
            player.sendSystemMessage(Component.literal("§5[TEAM] §cBitte gib einen gueltigen Team-Namen an: §e/team create <Name>"));
            return;
        }

        String selfName = player.getName().getString();
        if (isInTeam()) {
            PixClientMinigames.sendRawProtocol(player, "TLEAVE:" + selfName + ":" + teamName);
        }

        teamName = clean;
        teamLeader = selfName;
        teamHuntTarget = "";
        pendingJoinTeam = "";
        sharedTargetPos = null;
        TEAM_MEMBERS.clear();
        TEAM_MEMBERS.add(selfName);
        MATE_STATES.clear();
        KNOWN_TEAMS.put(clean, selfName);

        PixClientMinigames.sendRawProtocol(player, "TCREATE:" + selfName + ":" + clean);
        player.sendSystemMessage(Component.literal("§5§l[TEAM] §aTeam §f" + clean + " §aerstellt! §7(Ersteller: §e" + selfName + "§7 | Unbegrenzt viele Mitglieder)"));
        player.sendSystemMessage(Component.literal("§7• Freunde treten exakt bei mit: §e/team join " + clean));
        player.sendSystemMessage(Component.literal("§7• Team-Jagd starten mit: §c/team hunt <Spieler>"));
    }

    public static void joinTeam(String rawName) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;

        String clean = sanitizeToken(rawName);
        if (clean.isEmpty()) {
            player.sendSystemMessage(Component.literal("§5[TEAM] §cNutze: §e/team join <ExakterTeamName>"));
            return;
        }

        String selfName = player.getName().getString();
        if (isInTeam() && !teamName.equals(clean)) {
            PixClientMinigames.sendRawProtocol(player, "TLEAVE:" + selfName + ":" + teamName);
        }

        pendingJoinTeam = clean;
        if (KNOWN_TEAMS.containsKey(clean)) {
            String leader = KNOWN_TEAMS.get(clean);
            teamName = clean;
            teamLeader = leader;
            TEAM_MEMBERS.clear();
            TEAM_MEMBERS.add(leader);
            TEAM_MEMBERS.add(selfName);
            MATE_STATES.clear();
            player.sendSystemMessage(Component.literal("§5§l[TEAM] §aBeitrittsanfrage an Team §f" + clean + " §a(Ersteller: §e" + leader + "§a) gesendet!"));
        } else {
            player.sendSystemMessage(Component.literal("§5[TEAM] §eSuche Team §f" + clean + " §e(exakte Schreibweise)..."));
        }

        PixClientMinigames.sendRawProtocol(player, "TJOIN:" + selfName + ":" + clean);
    }

    public static void startTeamHunt(String rawTarget) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;

        String selfName = player.getName().getString();
        if (!isInTeam()) {
            player.sendSystemMessage(Component.literal("§5[TEAM] §cDu bist in keinem Team! Erstelle eins mit §e/team create <Name>§c."));
            return;
        }
        if (!isTeamLeader(selfName)) {
            player.sendSystemMessage(Component.literal("§5[TEAM] §cNur der Team-Ersteller (§f" + teamLeader + "§c) kann §e/team hunt §cstarten!"));
            return;
        }

        String clean = sanitizeToken(rawTarget);
        if (clean.startsWith("@")) clean = clean.substring(1).trim();
        if (clean.isEmpty()) {
            player.sendSystemMessage(Component.literal("§5[TEAM] §cNutze: §e/team hunt <Spieler> §7oder §e/team hunt off"));
            return;
        }
        if ("off".equalsIgnoreCase(clean)) {
            stopTeamHunt(true);
            return;
        }
        if (clean.equalsIgnoreCase(selfName)) {
            player.sendSystemMessage(Component.literal("§5[TEAM] §cDu kannst dich nicht selbst jagen!"));
            return;
        }

        teamHuntTarget = clean;
        sharedTargetPos = null;
        PixClientMod.huntTargetName = clean;
        PixClientMod.selfFightTargetMode = 3;

        PixClientMinigames.sendRawProtocol(player, "THUNT:" + selfName + ":" + teamName + ":" + clean);
        player.sendSystemMessage(Component.literal("§5§l[TEAM HUNT] §c§lSQUAD-JAGD AUF §f" + clean + " §c§lGESTARTET! §7(" + TEAM_MEMBERS.size() + " Mitglieder)"));
        player.sendSystemMessage(Component.literal("§7• 360°-Einkreisung, Live-Spotter, Rollen (Breaker/Lava/Web/Flank) & Hit-Sync aktiv!"));
    }

    public static void stopTeamHunt(boolean broadcast) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        boolean wasActive = isTeamHuntActive();
        teamHuntTarget = "";
        sharedTargetPos = null;
        if (broadcast && player != null && isInTeam() && isTeamLeader(player.getName().getString())) {
            PixClientMinigames.sendRawProtocol(player, "THUNTOFF:" + player.getName().getString() + ":" + teamName);
        }
        if (wasActive && player != null) {
            player.sendSystemMessage(Component.literal("§5[TEAM] §eTeam-Jagd beendet."));
        }
    }

    public static void leaveTeam() {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;
        if (!isInTeam()) {
            player.sendSystemMessage(Component.literal("§5[TEAM] §7Du bist aktuell in keinem Team."));
            return;
        }
        String old = teamName;
        PixClientMinigames.sendRawProtocol(player, "TLEAVE:" + player.getName().getString() + ":" + old);
        teamName = "";
        teamLeader = "";
        teamHuntTarget = "";
        pendingJoinTeam = "";
        sharedTargetPos = null;
        TEAM_MEMBERS.clear();
        MATE_STATES.clear();
        player.sendSystemMessage(Component.literal("§5[TEAM] §eDu hast Team §f" + old + " §everlassen."));
    }

    public static void printTeamInfo() {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;

        player.sendSystemMessage(Component.literal("§5§l=== PIX CLIENT SQUAD-SYSTEM v2.2 (/team) ==="));
        if (isInTeam()) {
            String selfName = player.getName().getString();
            String members = String.join(", ", TEAM_MEMBERS);
            String target = isTeamHuntActive() ? ("§c" + teamHuntTarget) : "§7Kein Ziel";
            player.sendSystemMessage(Component.literal("§7• Team: §f" + teamName + " §7(Ersteller: §e" + teamLeader + "§7 | §a" + TEAM_MEMBERS.size() + " Mitglieder§7)"));
            player.sendSystemMessage(Component.literal("§7• Mitglieder: §a" + members));
            player.sendSystemMessage(Component.literal("§7• Aktive Kämpfer: §b" + getActiveFighterCount() + " §7| Deine Rolle: §b" + getRoleLabel(selfName)));
            player.sendSystemMessage(Component.literal("§7• Jagd-Ziel: " + target));
        } else {
            player.sendSystemMessage(Component.literal("§7• Status: §eKein aktives Team"));
        }
        player.sendSystemMessage(Component.literal("§e/team create <Name> §7- Neues Team erstellen"));
        player.sendSystemMessage(Component.literal("§e/team join <ExakterName> §7- Team beitreten (beliebig viele Spieler)"));
        player.sendSystemMessage(Component.literal("§c/team hunt <Spieler|off> §7- Squad-Jagd starten/stoppen (Ersteller)"));
        player.sendSystemMessage(Component.literal("§7/team leave §7- Team verlassen"));
    }

    public static void tick(
        Minecraft client, LocalPlayer player,
        boolean hasLava, boolean hasWeb, boolean hasAxe, boolean healing,
        LivingEntity currentTarget
    ) {
        if (!isInTeam() || player == null) return;

        String selfName = player.getName().getString();
        long now = System.currentTimeMillis();
        int distTenths = currentTarget != null ? (int) Math.min(999, Math.round(player.distanceTo(currentTarget) * 10.0)) : 999;
        int hp = Math.max(0, Math.round(player.getHealth()));

        // Eigenen Status immer aktuell halten
        MateState self = MATE_STATES.computeIfAbsent(selfName.toLowerCase(Locale.ROOT), k -> new MateState());
        self.name = selfName;
        self.fsfActive = PixClientMod.fullSelfFightingEnabled;
        self.hasLava = hasLava;
        self.hasWeb = hasWeb;
        self.hasAxe = hasAxe;
        self.healing = healing;
        self.health = hp;
        self.distTenths = distTenths;
        self.lastSeenMs = now;

        // Veraltete Status-Eintraege (> 12s) bereinigen
        MATE_STATES.entrySet().removeIf(e -> !e.getKey().equals(selfName.toLowerCase(Locale.ROOT)) && (now - e.getValue().lastSeenMs) > 12_000L);

        // Status-Sync alle 25 Ticks (1.25s) fuer praezise Multi-Person-Absprache
        syncTickCounter++;
        if (syncTickCounter >= 25 && (PixClientMod.fullSelfFightingEnabled || isTeamHuntActive())) {
            syncTickCounter = 0;
            String payload = "TSYNC:" + selfName + ":" + teamName + ":"
                + (PixClientMod.fullSelfFightingEnabled ? "1" : "0") + ":"
                + (hasLava ? "1" : "0") + ":"
                + (hasWeb ? "1" : "0") + ":"
                + (hasAxe ? "1" : "0") + ":"
                + (healing ? "1" : "0") + ":"
                + hp + ":"
                + distTenths;
            PixClientMinigames.sendRawProtocol(player, payload);
        }

        // Live-Spotter (TSPOT): Wenn dieser Client das Team-Jagdziel sieht, teilt er dessen Position alle 30 Ticks
        spotTickCounter++;
        if (spotTickCounter >= 30 && isTeamHuntActive() && currentTarget != null
            && currentTarget.getName().getString().equalsIgnoreCase(teamHuntTarget)) {
            spotTickCounter = 0;
            int tx = (int) Math.floor(currentTarget.getX());
            int ty = (int) Math.floor(currentTarget.getY());
            int tz = (int) Math.floor(currentTarget.getZ());
            PixClientMinigames.sendRawProtocol(player, "TSPOT:" + selfName + ":" + teamName + ":" + tx + "," + ty + "," + tz);
        }
    }

    public static void broadcastAction(LocalPlayer player, String action) {
        broadcastAction(player, action, null);
    }

    public static void broadcastAction(LocalPlayer player, String action, BlockPos pos) {
        if (!isInTeam() || player == null) return;
        long now = System.currentTimeMillis();
        if (now - lastActionBroadcastMs < 250L && !"SHIELD".equals(action)) return;
        lastActionBroadcastMs = now;
        String extra = pos != null ? (":" + pos.getX() + "," + pos.getY() + "," + pos.getZ()) : "";
        PixClientMinigames.sendRawProtocol(player, "TACT:" + player.getName().getString() + ":" + teamName + ":" + action + extra);
    }

    // --- MULTI-PERSON SQUAD ROLLEN-LOGIK (2, 3, 4, 5+ SPIELER) ---
    private static List<MateState> getActiveFighters() {
        List<MateState> active = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (MateState st : MATE_STATES.values()) {
            if (st.fsfActive && (now - st.lastSeenMs) <= 10_000L) {
                active.add(st);
            }
        }
        // Deterministische Reihenfolge auf allen Clients: Ersteller zuerst, danach alphabetisch
        active.sort((a, b) -> {
            boolean aLead = a.name.equalsIgnoreCase(teamLeader);
            boolean bLead = b.name.equalsIgnoreCase(teamLeader);
            if (aLead != bLead) return aLead ? -1 : 1;
            return a.name.compareToIgnoreCase(b.name);
        });
        return active;
    }

    public static boolean isCoordinatedActive() {
        return isInTeam() && getActiveFighters().size() >= 2;
    }

    private static int getMyFighterIndex(String selfName, List<MateState> fighters) {
        for (int i = 0; i < fighters.size(); i++) {
            if (fighters.get(i).name.equalsIgnoreCase(selfName)) return i;
        }
        return 0;
    }

    /**
     * BREAKER: Der naechste nicht-heilende Spieler mit Axt bricht das Schild des Gegners.
     */
    public static boolean isAssignedBreaker(String selfName) {
        if (!isCoordinatedActive()) return true;
        List<MateState> fighters = getActiveFighters();
        MateState best = null;
        for (MateState st : fighters) {
            if (!st.healing && st.hasAxe) {
                if (best == null || st.distTenths < best.distTenths) {
                    best = st;
                }
            }
        }
        if (best == null) return true;
        return best.name.equalsIgnoreCase(selfName);
    }

    /**
     * LAVA-TRAPPER: Waehlt gezielt EINEN Spieler fuer Auto-Lava (bevorzugt Nicht-Breaker, damit beide Rollen sauber getrennt laufen).
     */
    public static boolean isAssignedLavaTrapper(String selfName) {
        if (!isCoordinatedActive()) return true;
        List<MateState> fighters = getActiveFighters();
        String breaker = getBreakerName(fighters);
        MateState fallback = null;
        for (int i = fighters.size() - 1; i >= 0; i--) {
            MateState st = fighters.get(i);
            if (!st.healing && st.hasLava) {
                if (!st.name.equalsIgnoreCase(breaker)) {
                    return st.name.equalsIgnoreCase(selfName);
                }
                if (fallback == null) fallback = st;
            }
        }
        return fallback == null || fallback.name.equalsIgnoreCase(selfName);
    }

    /**
     * WEB-TRAPPER: Bei 3+ Spielern uebernimmt ein EIGENER Spieler die Spinnweben (getrennt von Lava & Breaker!).
     * Bei 2 Spielern teilt sich der Trapper Lava + Web.
     */
    public static boolean isAssignedWebTrapper(String selfName) {
        if (!isCoordinatedActive()) return true;
        List<MateState> fighters = getActiveFighters();
        String breaker = getBreakerName(fighters);
        String lavaTrapper = getLavaTrapperName(fighters, breaker);

        // 1. Suche Spieler mit Cobweb, der weder Breaker noch Lava-Trapper ist (ideal bei 3+ Spielern!)
        for (MateState st : fighters) {
            if (!st.healing && st.hasWeb
                && !st.name.equalsIgnoreCase(breaker)
                && !st.name.equalsIgnoreCase(lavaTrapper)) {
                return st.name.equalsIgnoreCase(selfName);
            }
        }
        // 2. Sonst Lava-Trapper falls er auch Cobweb hat
        for (MateState st : fighters) {
            if (!st.healing && st.hasWeb && st.name.equalsIgnoreCase(lavaTrapper)) {
                return st.name.equalsIgnoreCase(selfName);
            }
        }
        // 3. Fallback: erster Spieler mit Cobweb
        for (MateState st : fighters) {
            if (!st.healing && st.hasWeb) {
                return st.name.equalsIgnoreCase(selfName);
            }
        }
        return true;
    }

    private static String getBreakerName(List<MateState> fighters) {
        MateState best = null;
        for (MateState st : fighters) {
            if (!st.healing && st.hasAxe) {
                if (best == null || st.distTenths < best.distTenths) best = st;
            }
        }
        return best != null ? best.name : "";
    }

    private static String getLavaTrapperName(List<MateState> fighters, String breaker) {
        MateState fallback = null;
        for (int i = fighters.size() - 1; i >= 0; i--) {
            MateState st = fighters.get(i);
            if (!st.healing && st.hasLava) {
                if (!st.name.equalsIgnoreCase(breaker)) return st.name;
                if (fallback == null) fallback = st;
            }
        }
        return fallback != null ? fallback.name : "";
    }

    /**
     * 360-Grad Einkreisung fuer N Spieler (2 = Zange 180°, 3 = Dreieck 120°, 4 = Quadrat 90°, 5+ = Ring):
     * Berechnet die optimale Angriffs-Position rund um das Ziel + Fluchtweg-Abschneiden fuer den Interceptor!
     */
    public static Vec3 getDesiredSurroundPos(String selfName, LivingEntity target, double desiredRadius) {
        if (!isCoordinatedActive() || target == null) return null;
        List<MateState> fighters = getActiveFighters();
        int n = fighters.size();
        int idx = getMyFighterIndex(selfName, fighters);

        // Ziel-Blickrichtung als Basiswinkel, damit jeder Spieler einen festen Sektor um das Ziel besetzt
        double baseRad = Math.toRadians(target.getYRot() + 90.0);
        double sectorAngle = baseRad + (idx * (2.0 * Math.PI / n));

        // Bei 3+ Spielern schneidet der letzte Flanker zusaetzlich den Fluchtweg (Velocity-Vorhersage) ab!
        double leadX = 0.0;
        double leadZ = 0.0;
        if (n >= 3 && idx == n - 1) {
            Vec3 vel = target.getDeltaMovement();
            leadX = vel.x * 5.0;
            leadZ = vel.z * 5.0;
        }

        double ox = target.getX() + leadX + Math.cos(sectorAngle) * desiredRadius;
        double oz = target.getZ() + leadZ + Math.sin(sectorAngle) * desiredRadius;
        return new Vec3(ox, target.getY(), oz);
    }

    public static int getCoordinatedStrafeDir(String selfName) {
        List<MateState> fighters = getActiveFighters();
        int idx = getMyFighterIndex(selfName, fighters);
        return (idx % 2 == 0) ? -1 : 1;
    }

    /**
     * Verbessertes Multi-Person Hit-Staggering:
     * - Waehrend Shield-Break-Burst: alle schlagen so schnell wie hurtTime es zulaesst
     * - Sonst: vermeidet doppelte Schlaege in dieselben Invulnerability-Frames (hurtTime > 2)
     */
    public static boolean shouldHoldSwingForCombo(String selfName, LivingEntity target) {
        if (!isCoordinatedActive() || target == null) return false;
        if (target.hurtTime > 2) return true;
        // Wenn gerade erst (vor < 120ms) ein anderer Mate getroffen hat und ich nicht dran bin, 1-2 Ticks warten
        if (!isShieldBurstActive() && (System.currentTimeMillis() - lastAllyHitMs) < 110L) {
            List<MateState> fighters = getActiveFighters();
            int n = fighters.size();
            if (n >= 2) {
                int idx = getMyFighterIndex(selfName, fighters);
                if ((hitTurnCounter % n) != idx) {
                    return true;
                }
            }
        }
        return false;
    }

    public static String getRoleLabel(String selfName) {
        if (!isCoordinatedActive()) {
            return isTeamLeader(selfName) ? "Leader (" + TEAM_MEMBERS.size() + "er Team)" : "Partner (Wartet)";
        }
        List<MateState> fighters = getActiveFighters();
        int n = fighters.size();
        int idx = getMyFighterIndex(selfName, fighters);
        boolean brk = isAssignedBreaker(selfName);
        boolean lava = isAssignedLavaTrapper(selfName);
        boolean web = isAssignedWebTrapper(selfName);

        String role;
        if (brk && !lava && !web) role = "BREAKER";
        else if (lava && !web) role = "LAVA";
        else if (web && !lava) role = "WEB";
        else if (lava && web && !brk) role = "TRAPPER";
        else if (n >= 3 && idx == n - 1) role = "INTERCEPT";
        else role = "STRIKER";

        int deg = (idx * 360) / Math.max(1, n);
        return role + " " + deg + "° (" + n + "v1)";
    }

    // --- EINGEHENDE [PH:...]-NACHRICHTEN ---
    public static boolean handleProtocol(String type, String senderName, String[] parts, String selfName) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return false;
        boolean isSelf = senderName.equalsIgnoreCase(selfName);

        switch (type) {
            case "TCREATE" -> {
                if (parts.length >= 3) {
                    String created = parts[2].trim();
                    KNOWN_TEAMS.put(created, senderName);
                    if (!isSelf) {
                        player.sendSystemMessage(Component.literal("§5[TEAM] §f" + senderName + " §7hat Team §b" + created + " §7erstellt (§e/team join " + created + "§7)."));
                    }
                }
                return true;
            }
            case "TJOIN" -> {
                if (parts.length >= 3) {
                    String reqTeam = parts[2].trim();
                    if (isTeamLeader(selfName) && teamName.equals(reqTeam)) {
                        if (!isSelf) {
                            TEAM_MEMBERS.add(senderName);
                            player.sendSystemMessage(Component.literal("§5§l[TEAM] §a" + senderName + " §fist Team §b" + teamName + " §fbeigetreten! §7(" + TEAM_MEMBERS.size() + " Mitglieder)"));
                        }
                        String csv = String.join(",", TEAM_MEMBERS);
                        PixClientMinigames.sendRawProtocol(player, "TWELCOME:" + selfName + ":" + teamName + ":" + csv + ":" + teamHuntTarget);
                    }
                }
                return true;
            }
            case "TWELCOME" -> {
                if (parts.length >= 4) {
                    String tName = parts[2].trim();
                    String csv = parts[3].trim();
                    String hunt = parts.length >= 5 ? parts[4].trim() : "";
                    KNOWN_TEAMS.put(tName, senderName);
                    if (tName.equals(pendingJoinTeam) || tName.equals(teamName)) {
                        boolean newlyJoined = !tName.equals(teamName) || !pendingJoinTeam.isEmpty();
                        teamName = tName;
                        teamLeader = senderName;
                        pendingJoinTeam = "";
                        TEAM_MEMBERS.clear();
                        for (String m : csv.split(",")) {
                            if (!m.isBlank()) TEAM_MEMBERS.add(m.trim());
                        }
                        TEAM_MEMBERS.add(selfName);
                        if (!hunt.isEmpty()) {
                            teamHuntTarget = hunt;
                            PixClientMod.huntTargetName = hunt;
                            PixClientMod.selfFightTargetMode = 3;
                        }
                        if (newlyJoined && !isSelf) {
                            player.sendSystemMessage(Component.literal("§5§l[TEAM] §aTeam §f" + teamName + " §abeigetreten! §7(" + TEAM_MEMBERS.size() + " Mitglieder: §f" + String.join(", ", TEAM_MEMBERS) + "§7)"));
                            if (!hunt.isEmpty()) {
                                player.sendSystemMessage(Component.literal("§5[TEAM HUNT] §cAktives Squad-Ziel: §f" + hunt));
                            }
                        }
                    }
                }
                return true;
            }
            case "THUNT" -> {
                if (parts.length >= 4) {
                    String tName = parts[2].trim();
                    String target = parts[3].trim();
                    if (isInTeam() && teamName.equals(tName) && senderName.equalsIgnoreCase(teamLeader)) {
                        teamHuntTarget = target;
                        sharedTargetPos = null;
                        PixClientMod.huntTargetName = target;
                        PixClientMod.selfFightTargetMode = 3;
                        if (!isSelf) {
                            player.sendSystemMessage(Component.literal("§5§l[TEAM HUNT] §e" + senderName + " §chat Squad-Jagd auf §f" + target + " §cgestartet! §7(" + TEAM_MEMBERS.size() + " Mitglieder)"));
                            player.sendSystemMessage(Component.literal("§7• Aktiviere §bFull Self Fighting §7— dein Client uebernimmt automatisch seine Rolle & Einkreisung!"));
                        }
                    }
                }
                return true;
            }
            case "THUNTOFF" -> {
                if (parts.length >= 3) {
                    String tName = parts[2].trim();
                    if (isInTeam() && teamName.equals(tName)) {
                        teamHuntTarget = "";
                        sharedTargetPos = null;
                        if (!isSelf) {
                            player.sendSystemMessage(Component.literal("§5[TEAM] §e" + senderName + " hat die Team-Jagd beendet."));
                        }
                    }
                }
                return true;
            }
            case "TLEAVE" -> {
                if (parts.length >= 3) {
                    String tName = parts[2].trim();
                    if (isInTeam() && teamName.equals(tName)) {
                        TEAM_MEMBERS.removeIf(m -> m.equalsIgnoreCase(senderName));
                        MATE_STATES.remove(senderName.toLowerCase(Locale.ROOT));
                        if (!isSelf) {
                            player.sendSystemMessage(Component.literal("§5[TEAM] §e" + senderName + " hat das Team verlassen."));
                        }
                        if (senderName.equalsIgnoreCase(teamLeader) && !isSelf) {
                            teamName = "";
                            teamLeader = "";
                            teamHuntTarget = "";
                            sharedTargetPos = null;
                            TEAM_MEMBERS.clear();
                            KNOWN_TEAMS.remove(tName);
                            player.sendSystemMessage(Component.literal("§5[TEAM] §cTeam wurde aufgeloest (Ersteller hat verlassen)."));
                        }
                    }
                }
                return true;
            }
            case "TSYNC" -> {
                if (parts.length >= 8 && !isSelf) {
                    String tName = parts[2].trim();
                    if (isInTeam() && teamName.equals(tName)) {
                        TEAM_MEMBERS.add(senderName);
                        MateState st = MATE_STATES.computeIfAbsent(senderName.toLowerCase(Locale.ROOT), k -> new MateState());
                        st.name = senderName;
                        st.fsfActive = "1".equals(parts[3]);
                        st.hasLava = "1".equals(parts[4]);
                        st.hasWeb = "1".equals(parts[5]);
                        st.hasAxe = "1".equals(parts[6]);
                        st.healing = "1".equals(parts[7]);
                        if (parts.length >= 10) {
                            try {
                                st.health = Integer.parseInt(parts[8]);
                                st.distTenths = Integer.parseInt(parts[9]);
                            } catch (NumberFormatException ignored) {
                            }
                        }
                        st.lastSeenMs = System.currentTimeMillis();
                    }
                }
                return true;
            }
            case "TSPOT" -> {
                if (parts.length >= 4 && !isSelf) {
                    String tName = parts[2].trim();
                    if (isInTeam() && teamName.equals(tName)) {
                        String[] xyz = parts[3].split(",");
                        if (xyz.length == 3) {
                            try {
                                double x = Double.parseDouble(xyz[0]) + 0.5;
                                double y = Double.parseDouble(xyz[1]);
                                double z = Double.parseDouble(xyz[2]) + 0.5;
                                sharedTargetPos = new Vec3(x, y, z);
                                sharedTargetSeenMs = System.currentTimeMillis();
                            } catch (NumberFormatException ignored) {
                            }
                        }
                    }
                }
                return true;
            }
            case "TACT" -> {
                if (parts.length >= 4 && !isSelf) {
                    String tName = parts[2].trim();
                    String action = parts[3].trim();
                    if (isInTeam() && teamName.equals(tName)) {
                        if ("LAVA".equals(action) || "WEB".equals(action)) {
                            allyTrapAvoidUntilMs = System.currentTimeMillis() + 1800L;
                            if (parts.length >= 5) {
                                String[] xyz = parts[4].split(",");
                                if (xyz.length == 3) {
                                    try {
                                        lastAllyTrapPos = new BlockPos(
                                            Integer.parseInt(xyz[0]),
                                            Integer.parseInt(xyz[1]),
                                            Integer.parseInt(xyz[2])
                                        );
                                    } catch (NumberFormatException ignored) {
                                    }
                                }
                            }
                        } else if ("SHIELD".equals(action)) {
                            shieldBrokenBurstUntilMs = System.currentTimeMillis() + 2200L;
                        } else if ("HIT".equals(action)) {
                            hitTurnCounter++;
                            lastAllyHitMs = System.currentTimeMillis();
                        }
                    }
                }
                return true;
            }
        }
        return false;
    }
}
