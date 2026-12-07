package com.example.pixhack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * PixHack v2.1 Team- & Coordinated-Hunt-System (/team create, /team join, /team hunt)
 * Koordiniert mehrere PixHack-Clients ueber das unsichtbare [PH:...]-Protokoll:
 * - Kein Friendly-Fire auf Teammitglieder
 * - Automatische Rollenverteilung (TRAPPER fuer Lava/Cobweb vs. BREAKER/STRIKER fuer ShieldBreak & DPS)
 * - Zangen-Strafing (Links vs. Rechts um das Ziel)
 * - Hit-Staggering (kein Verschwenden von Treffern in hurtTime-Invulnerability)
 * - Live-Callouts (LAVA, WEB, HEAL), damit sich Teammitglieder nicht gegenseitig behindern
 */
public final class PixHackTeam {
    public static String teamName = "";
    public static String teamLeader = "";
    public static String teamHuntTarget = "";
    private static String pendingJoinTeam = "";

    public static final Set<String> TEAM_MEMBERS = new LinkedHashSet<>();
    // exactTeamName -> leaderName
    public static final Map<String, String> KNOWN_TEAMS = new LinkedHashMap<>();

    public static final class MateState {
        public String name;
        public boolean fsfActive;
        public boolean hasLava;
        public boolean hasWeb;
        public boolean hasAxe;
        public boolean healing;
        public long lastSeenMs;
    }

    private static final Map<String, MateState> MATE_STATES = new LinkedHashMap<>();
    private static int syncTickCounter = 0;
    private static long allyTrapAvoidUntilMs = 0L;
    private static long lastActionBroadcastMs = 0L;

    private PixHackTeam() {}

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
        String name = p.getName().getString();
        for (String m : TEAM_MEMBERS) {
            if (m.equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    public static boolean shouldAvoidAllyTrap() {
        return System.currentTimeMillis() < allyTrapAvoidUntilMs;
    }

    public static Set<String> getKnownTeamNames() {
        return KNOWN_TEAMS.keySet();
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
            PixHackMinigames.sendRawProtocol(player, "TLEAVE:" + selfName + ":" + teamName);
        }

        teamName = clean;
        teamLeader = selfName;
        teamHuntTarget = "";
        pendingJoinTeam = "";
        TEAM_MEMBERS.clear();
        TEAM_MEMBERS.add(selfName);
        MATE_STATES.clear();
        KNOWN_TEAMS.put(clean, selfName);

        PixHackMinigames.sendRawProtocol(player, "TCREATE:" + selfName + ":" + clean);
        player.sendSystemMessage(Component.literal("§5§l[TEAM] §aTeam §f" + clean + " §aerstellt! §7(Ersteller: §e" + selfName + "§7)"));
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
            PixHackMinigames.sendRawProtocol(player, "TLEAVE:" + selfName + ":" + teamName);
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

        PixHackMinigames.sendRawProtocol(player, "TJOIN:" + selfName + ":" + clean);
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
        PixHackClient.huntTargetName = clean;
        PixHackClient.selfFightTargetMode = 3; // Automatisch auf Chat/Hunt stellen

        PixHackMinigames.sendRawProtocol(player, "THUNT:" + selfName + ":" + teamName + ":" + clean);
        player.sendSystemMessage(Component.literal("§5§l[TEAM HUNT] §c§lJAGD AUF §f" + clean + " §c§lGESTARTET!"));
        player.sendSystemMessage(Component.literal("§7• Self-Fight Ziel automatisch auf §eChat §7gestellt. Beide Clients teilen Rollen (Flanke, Trap, ShieldBreak & Hit-Sync) automatisch auf!"));
    }

    public static void stopTeamHunt(boolean broadcast) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        boolean wasActive = isTeamHuntActive();
        teamHuntTarget = "";
        if (broadcast && player != null && isInTeam() && isTeamLeader(player.getName().getString())) {
            PixHackMinigames.sendRawProtocol(player, "THUNTOFF:" + player.getName().getString() + ":" + teamName);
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
        PixHackMinigames.sendRawProtocol(player, "TLEAVE:" + player.getName().getString() + ":" + old);
        teamName = "";
        teamLeader = "";
        teamHuntTarget = "";
        pendingJoinTeam = "";
        TEAM_MEMBERS.clear();
        MATE_STATES.clear();
        player.sendSystemMessage(Component.literal("§5[TEAM] §eDu hast Team §f" + old + " §everlassen."));
    }

    public static void printTeamInfo() {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;

        player.sendSystemMessage(Component.literal("§5§l=== PIX HACK TEAM-SYSTEM (/team) ==="));
        if (isInTeam()) {
            String selfName = player.getName().getString();
            String members = String.join(", ", TEAM_MEMBERS);
            String target = isTeamHuntActive() ? ("§c" + teamHuntTarget) : "§7Kein Ziel";
            player.sendSystemMessage(Component.literal("§7• Team: §f" + teamName + " §7(Ersteller: §e" + teamLeader + "§7)"));
            player.sendSystemMessage(Component.literal("§7• Mitglieder: §a" + members));
            player.sendSystemMessage(Component.literal("§7• Aktive Rolle: §b" + getRoleLabel(selfName)));
            player.sendSystemMessage(Component.literal("§7• Jagd-Ziel: " + target));
        } else {
            player.sendSystemMessage(Component.literal("§7• Status: §eKein aktives Team"));
        }
        player.sendSystemMessage(Component.literal("§e/team create <Name> §7- Neues Team erstellen"));
        player.sendSystemMessage(Component.literal("§e/team join <ExakterName> §7- Team beitreten"));
        player.sendSystemMessage(Component.literal("§c/team hunt <Spieler|off> §7- Koordinierte Jagd starten/stoppen (Ersteller)"));
        player.sendSystemMessage(Component.literal("§7/team leave §7- Team verlassen"));
    }

    public static void tick(Minecraft client, LocalPlayer player, boolean hasLava, boolean hasWeb, boolean hasAxe, boolean healing) {
        if (!isInTeam() || player == null) return;

        String selfName = player.getName().getString();
        long now = System.currentTimeMillis();

        // Eigenen Status immer aktuell halten
        MateState self = MATE_STATES.computeIfAbsent(selfName.toLowerCase(Locale.ROOT), k -> new MateState());
        self.name = selfName;
        self.fsfActive = PixHackClient.fullSelfFightingEnabled;
        self.hasLava = hasLava;
        self.hasWeb = hasWeb;
        self.hasAxe = hasAxe;
        self.healing = healing;
        self.lastSeenMs = now;

        // Veraltete Status-Eintraege (> 12s) bereinigen
        MATE_STATES.entrySet().removeIf(e -> !e.getKey().equals(selfName.toLowerCase(Locale.ROOT)) && (now - e.getValue().lastSeenMs) > 12_000L);

        syncTickCounter++;
        if (syncTickCounter >= 35 && (PixHackClient.fullSelfFightingEnabled || isTeamHuntActive())) {
            syncTickCounter = 0;
            String payload = "TSYNC:" + selfName + ":" + teamName + ":"
                + (PixHackClient.fullSelfFightingEnabled ? "1" : "0") + ":"
                + (hasLava ? "1" : "0") + ":"
                + (hasWeb ? "1" : "0") + ":"
                + (hasAxe ? "1" : "0") + ":"
                + (healing ? "1" : "0");
            PixHackMinigames.sendRawProtocol(player, payload);
        }
    }

    public static void broadcastAction(LocalPlayer player, String action) {
        if (!isInTeam() || player == null) return;
        long now = System.currentTimeMillis();
        if (now - lastActionBroadcastMs < 350L) return;
        lastActionBroadcastMs = now;
        PixHackMinigames.sendRawProtocol(player, "TACT:" + player.getName().getString() + ":" + teamName + ":" + action);
    }

    // --- KOORDINIERTE ROLLEN-LOGIK ---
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
     * Entscheidet, ob dieser Client fuer Lava & Cobweb zustaendig ist (TRAPPER).
     * Verhindert doppeltes Platzieren auf denselben Block!
     */
    public static boolean isAssignedTrapper(String selfName) {
        if (!isCoordinatedActive()) return true;
        List<MateState> fighters = getActiveFighters();
        // Bevorzuge Nicht-Ersteller (Partner) mit Lava/Web, sofern nicht am Heilen; sonst ersten mit Lava/Web
        MateState chosen = null;
        for (int i = fighters.size() - 1; i >= 0; i--) {
            MateState st = fighters.get(i);
            if (!st.healing && (st.hasLava || st.hasWeb)) {
                chosen = st;
                break;
            }
        }
        if (chosen == null) return true;
        return chosen.name.equalsIgnoreCase(selfName);
    }

    /**
     * Entscheidet, ob dieser Client primaer fuer ShieldBreak zustaendig ist (BREAKER).
     */
    public static boolean isAssignedBreaker(String selfName) {
        if (!isCoordinatedActive()) return true;
        List<MateState> fighters = getActiveFighters();
        MateState chosen = null;
        for (MateState st : fighters) {
            if (!st.healing && st.hasAxe) {
                chosen = st;
                break;
            }
        }
        if (chosen == null) return true;
        return chosen.name.equalsIgnoreCase(selfName);
    }

    /**
     * Zangen-Strafing: Teammitglied 0 geht links (-1), Teammitglied 1 geht rechts (+1).
     */
    public static int getCoordinatedStrafeDir(String selfName) {
        List<MateState> fighters = getActiveFighters();
        int idx = getMyFighterIndex(selfName, fighters);
        return (idx % 2 == 0) ? -1 : 1;
    }

    /**
     * Hit-Staggering: Verhindert, dass beide Clients im selben Tick in die hurtTime-Invulnerability schlagen.
     */
    public static boolean shouldHoldSwingForCombo(String selfName, LivingEntity target) {
        if (!isCoordinatedActive() || target == null) return false;
        // Wenn Gegner gerade unverwundbar ist (hurtTime > 2), kurz warten bis 0.5s-Timer ablaeuft -> sofort naechster Crit!
        return target.hurtTime > 2;
    }

    public static String getRoleLabel(String selfName) {
        if (!isCoordinatedActive()) {
            return isTeamLeader(selfName) ? "Leader (Solo)" : "Partner (Wartet)";
        }
        boolean trap = isAssignedTrapper(selfName);
        boolean brk = isAssignedBreaker(selfName);
        String side = getCoordinatedStrafeDir(selfName) < 0 ? "Links" : "Rechts";
        if (brk && !trap) return "BREAKER/DPS (" + side + ")";
        if (trap && !brk) return "TRAPPER/FLANK (" + side + ")";
        return "ALLROUND (" + side + ")";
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
                    // Exakter Namensabgleich!
                    if (isTeamLeader(selfName) && teamName.equals(reqTeam)) {
                        if (!isSelf) {
                            TEAM_MEMBERS.add(senderName);
                            player.sendSystemMessage(Component.literal("§5§l[TEAM] §a" + senderName + " §fist deinem Team (§b" + teamName + "§f) beigetreten!"));
                        }
                        String csv = String.join(",", TEAM_MEMBERS);
                        PixHackMinigames.sendRawProtocol(player, "TWELCOME:" + selfName + ":" + teamName + ":" + csv + ":" + teamHuntTarget);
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
                            PixHackClient.huntTargetName = hunt;
                            PixHackClient.selfFightTargetMode = 3;
                        }
                        if (newlyJoined && !isSelf) {
                            player.sendSystemMessage(Component.literal("§5§l[TEAM] §aErfolgreich Team §f" + teamName + " §a(Ersteller: §e" + teamLeader + "§a) beigetreten!"));
                            if (!hunt.isEmpty()) {
                                player.sendSystemMessage(Component.literal("§5[TEAM HUNT] §cAktives Ziel: §f" + hunt + " §7(Self-Fight Ziel auf §eChat §7gestellt)"));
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
                        PixHackClient.huntTargetName = target;
                        PixHackClient.selfFightTargetMode = 3; // Automatisch auf Chat stellen
                        if (!isSelf) {
                            player.sendSystemMessage(Component.literal("§5§l[TEAM HUNT] §e" + senderName + " §chat Team-Jagd auf §f" + target + " §cgestartet!"));
                            player.sendSystemMessage(Component.literal("§7• Aktiviere §bFull Self Fighting §7— dein Client spricht sich automatisch mit §f" + senderName + " §7ab!"));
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
                        st.lastSeenMs = System.currentTimeMillis();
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
                            allyTrapAvoidUntilMs = System.currentTimeMillis() + 1400L;
                        }
                    }
                }
                return true;
            }
        }
        return false;
    }
}
