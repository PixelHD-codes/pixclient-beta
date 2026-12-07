package com.example.pixclient;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

public class PixClientMod implements ClientModInitializer {
    public static final String MOD_ID = "pixclient";

    // --- PIXVAULT-1.8 LIZENZ- & OWNER-SYSTEM (VERSIONSGEBUNDEN AN v1.8.0 + BRUTE-FORCE SCHUTZ) ---
    private static final String LICENSE_SALT = "PixHack#2026$Secret!";
    private static final String LICENSE_HASH = "b287f7d8c7cb9a21674f6629c70cd51d1da5502ea423f901be11f74186849293";
    private static final String OWNER_SALT = "PixHack#Owner2026$Root!";
    private static final String OWNER_HASH = "2a45dff0e3ee8d21de37341a831fcb8ffb1f8151081d585ef4871240c59274df";
    private static final String OWNER2_NAME = "CrgNiklas";
    private static final String OWNER2_SALT = "PixHack#Owner2_2026$Crg!";
    private static final String OWNER2_HASH = "534e6ab65cbdea8c6913844e2cb039497687c7db9e85ea1ffc4412ba0d314234";
    private static String verifiedLicensePlayer = null;
    private static int failedCodeAttempts = 0;
    private static long codeLockoutUntilMs = 0L;
    public static boolean isPremiumUnlocked = false;
    public static boolean isUltraUnlocked = false;
    public static boolean isOwnerUnlocked = false;
    public static boolean isRemotelyDisabled = false;
    public static boolean isSelfDisabled = false; // /pix deaktivieren -> komplett unsichtbar bis /pix aktivieren

    // Premium-Tageslimit fuer Ultra-Features: 10 Minuten pro Tag (600s = 12000 Ticks)
    public static final int ULTRA_DAILY_TRIAL_TICKS = 12000;
    private static String ultraTrialDate = "";
    private static int ultraTrialUsedTicksToday = 0;
    private static int ultraTrialSaveCounter = 0;

    // --- ECHTES VISUAL X-RAY (NUR PREMIUM) ---
    public static boolean visualXrayEnabled = false;
    private static final Set<Block> XRAY_BLOCKS = Set.of(
        Blocks.ANCIENT_DEBRIS,
        Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE,
        Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE,
        Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.NETHER_GOLD_ORE,
        Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE,
        Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE,
        Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE,
        Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE,
        Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE,
        Blocks.NETHER_QUARTZ_ORE,
        Blocks.DIAMOND_BLOCK, Blocks.EMERALD_BLOCK, Blocks.GOLD_BLOCK,
        Blocks.IRON_BLOCK, Blocks.NETHERITE_BLOCK, Blocks.GILDED_BLACKSTONE,
        Blocks.SPAWNER, Blocks.TRIAL_SPAWNER, Blocks.VAULT,
        Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.ENDER_CHEST, Blocks.BARREL,
        Blocks.END_PORTAL_FRAME, Blocks.END_PORTAL, Blocks.NETHER_PORTAL,
        Blocks.BUDDING_AMETHYST, Blocks.AMETHYST_CLUSTER,
        Blocks.LAVA, Blocks.WATER
    );

    // --- FREECAM & 48m ERZ-RADAR (NUR PREMIUM) ---
    public static boolean radarEnabled = false;
    public static boolean freecamEnabled = false;
    private static double freecamOriginX, freecamOriginY, freecamOriginZ;
    private static float freecamOriginYaw, freecamOriginPitch;
    public static String premiumActivatedAt = "";
    private static final int RADAR_RADIUS = 48;
    private static int scanSliceX = -RADAR_RADIUS;
    private static int scanBaseX, scanBaseY, scanBaseZ;
    private static BlockPos scanBestOre = null;
    private static String scanBestLabel = null;
    private static double scanBestDistSq = Double.MAX_VALUE;
    private static int scanBestPrio = 99;

    private static String nearestOreText = "§7Scanne 48m Radius...";
    private static BlockPos nearestOrePos = null;

    // --- PVP & SMART KILLAURA EINSTELLUNGEN ---
    public static boolean killAuraEnabled = false;
    public static boolean smartAntiCheatMode = true;
    public static boolean autoShieldBreak = true;
    public static boolean autoSprintEnabled = true;      // Free PvP Update
    public static boolean autoHealEnabled = false;       // Auto-Heal (nimmt staerkstes Heal-Item aus Hotbar)
    private static int healState = 0;                    // 0 = bereit, 1 = isst/trinkt
    private static int healTicks = 0;
    private static int healCooldown = 0;
    private static int healPrevSlot = -1;
    private static int healTargetSlot = -1;
    private static int healStartCount = 0;
    private static boolean healHoldingUse = false;

    private static int cobwebWaterState = 0;             // 0 = bereit, 1 = warten, 2 = Wasser aufnehmen
    private static int cobwebWaterTimer = 0;
    private static int cobwebRetries = 0;
    private static int cobwebPrevSlot = -1;
    private static BlockPos cobwebWaterPos = null;
    private static int cobwebPlaceState = 0;             // 0 = bereit, 1 = platzieren, 2 = Slot zurueck
    private static int cobwebPlaceCooldown = 0;
    private static int cobwebPlacePrevSlot = -1;
    private static BlockPos cobwebPlaceSupportPos = null;

    public static boolean autoExtinguishEnabled = false; // Premium PvP Update (Wassereimer)
    private static int extinguishState = 0;              // 0 = bereit, 1 = Wasser setzen, 2 = Wasser aufnehmen
    private static int extinguishTimer = 0;
    private static int extinguishRetries = 0;
    private static int extinguishCooldown = 0;
    private static int extinguishPrevSlot = -1;
    private static float extinguishPrevPitch = 0.0f;
    private static BlockPos extinguishWaterPos = null;

    // --- ULTRA PASS PVP: AUTO-LAVA (MERKT SICH EXAKTE POS) & FULL SELF FIGHTING ---
    public static boolean autoLavaEnabled = false;
    private static int lavaState = 0;       // 0 = bereit, 1 = setzen-prep, 2 = brennen (merkt Pos), 3 = einsammeln
    private static int lavaTimer = 0;
    private static int lavaRetries = 0;
    private static int lavaWalkBackTicks = 0;
    private static int lavaCooldown = 0;
    private static int lavaPrevSlot = -1;
    private static BlockPos lavaTargetPos = null;
    private static BlockPos lavaPlacedPos = null;        // Gemerkte Position der platzierten Lava-Quelle

    public static boolean fullSelfFightingEnabled = false;
    public static int selfFightMode = 0;                 // 0 = Normal (Ultra + 10m Premium), 1 = Unauffaellig (NUR Ultra / Owner), 2 = Profi (NUR Ultra / Owner)
    public static int selfFightTargetMode = 0;           // 0 = Alle, 1 = Spieler, 2 = Mobs, 3 = Chat (/hunt & /team hunt)
    public static String huntTargetName = "";            // Ziel aus /hunt on <Name>
    private static boolean fsfControlsHeld = false;
    private static boolean fsfBlockingShield = false;
    private static int fsfStrafeDir = 1;
    private static int fsfStrafeTimer = 0;
    private static int fsfWTapTicks = 0;
    private static int fsfSTapTicks = 0;
    private static int fsfAttackDelay = 0;
    private static LivingEntity fsfCurrentTarget = null;
    private static int fsfLosGraceTicks = 0;

    // Soft-Block-Abbau zum Ziel (z. B. Baum, Blaetter, Zaun, Erde — KEIN Stein/Erz!)
    private static BlockPos pathBreakPos = null;
    private static int pathBreakTicks = 0;
    private static int pathBreakPrevSlot = -1;
    private static int pathBreakSkipCooldown = 0;
    public static int critMode = 0;
    public static int killAuraTargetMode = 0;
    public static int killAuraRangeIndex = 0;
    public static final double[] KILLAURA_RANGES = {3.0, 3.2, 3.6, 4.2};

    // --- FLIEGEN EINSTELLUNGEN (ULTRA-STEALTH NUR PREMIUM) ---
    public static boolean flyEnabled = false;
    public static int flyMode = 1;
    public static int flySpeedIndex = 1;
    public static boolean flyNoFall = true;

    private static int randomAttackDelayTicks = 0;
    private static int restoreSlotAfterShieldBreak = -1;
    private static int flyTicks = 0;
    private static int ultraPulseTick = 0;
    private static double noFallLastY = Double.NaN;
    private static double noFallServerDist = 0.0;
    private static int noFallFlyPulse = 0;

    private static final KeyMapping.Category PIXCLIENT_CATEGORY =
        KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));

    private static KeyMapping openGuiKey;
    private static KeyMapping toggleXrayKey;
    public static KeyMapping toggleSelfFightKey;

    @Override
    public void onInitializeClient() {
        // Lizenz wird beim Spielbeitritt exakt auf den aktuellen Minecraft-Namen geprueft
        PixClientMinigames.init();

        // Client-Befehle: /code, /status (und /satus), /play (yes, no, status, swordking, stop)
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            // /code <CODE>
            dispatcher.register(ClientCommands.literal("code")
                .then(ClientCommands.argument("key", StringArgumentType.greedyString())
                    .executes(ctx -> {
                        String input = StringArgumentType.getString(ctx, "key").trim();
                        redeemCode(input);
                        return 1;
                    })
                )
                .executes(ctx -> {
                    Minecraft client = Minecraft.getInstance();
                    if (client.player != null) {
                        client.player.sendSystemMessage(Component.literal("§5[Pix Client] §7Nutze: §e/code <DEIN_CODE> §7um Premium freizuschalten."));
                    }
                    return 1;
                })
            );

            // OWNER-Befehle: /deaktivieren <@Name|Name|@a> & /aktivieren <@Name|Name|@a> mit Namensvorschlaegen
            dispatcher.register(ClientCommands.literal("deaktivieren")
                .then(ClientCommands.argument("target", StringArgumentType.greedyString())
                    .suggests((ctx, builder) -> suggestOnlinePlayers(builder))
                    .executes(ctx -> {
                        PixClientMinigames.sendOwnerControl(StringArgumentType.getString(ctx, "target"), true);
                        return 1;
                    })
                )
                .executes(ctx -> {
                    Minecraft client = Minecraft.getInstance();
                    if (client.player != null) {
                        client.player.sendSystemMessage(Component.literal("§4[OWNER] §7Nutze: §e/deaktivieren <Name> §7oder §e/deaktivieren @Name"));
                    }
                    return 1;
                })
            );

            dispatcher.register(ClientCommands.literal("aktivieren")
                .then(ClientCommands.argument("target", StringArgumentType.greedyString())
                    .suggests((ctx, builder) -> suggestOnlinePlayers(builder))
                    .executes(ctx -> {
                        PixClientMinigames.sendOwnerControl(StringArgumentType.getString(ctx, "target"), false);
                        return 1;
                    })
                )
                .executes(ctx -> {
                    Minecraft client = Minecraft.getInstance();
                    if (client.player != null) {
                        client.player.sendSystemMessage(Component.literal("§4[OWNER] §7Nutze: §e/aktivieren <Name> §7oder §e/aktivieren @Name"));
                    }
                    return 1;
                })
            );

            // /games - Listet automatisch alle verfuegbaren Minigames auf
            dispatcher.register(ClientCommands.literal("games")
                .executes(ctx -> {
                    if (!isSelfDisabled) {
                        printGamesList();
                    }
                    return 1;
                })
            );

            // /pix - Service Modus & /pix deaktivieren | /pix aktivieren (Komplett-Aus / Tarnmodus)
            dispatcher.register(ClientCommands.literal("pix")
                .then(ClientCommands.literal("deaktivieren").executes(ctx -> {
                    setSelfDisabled(true);
                    return 1;
                }))
                .then(ClientCommands.literal("aktivieren").executes(ctx -> {
                    setSelfDisabled(false);
                    return 1;
                }))
                .executes(ctx -> {
                    if (!isSelfDisabled) {
                        printServiceMode();
                    }
                    return 1;
                })
            );

            // /hunt on <Spieler> | /hunt <Spieler> | /hunt off (mit zuverlaessigen Namensvorschlaegen!)
            dispatcher.register(ClientCommands.literal("hunt")
                .then(ClientCommands.literal("on")
                    .then(ClientCommands.argument("target", StringArgumentType.word())
                        .suggests((ctx, builder) -> suggestHuntTargets(builder, false, false))
                        .executes(ctx -> {
                            setHuntTarget(StringArgumentType.getString(ctx, "target"));
                            return 1;
                        })
                    )
                    .executes(ctx -> {
                        Minecraft client = Minecraft.getInstance();
                        if (client.player != null) {
                            client.player.sendSystemMessage(Component.literal("§5[HUNT] §7Nutze: §e/hunt on <Spielername> §7(und stelle Self-Fight Ziel auf §eChat§7)"));
                        }
                        return 1;
                    })
                )
                .then(ClientCommands.literal("off").executes(ctx -> {
                    stopHunt();
                    return 1;
                }))
                .then(ClientCommands.argument("target", StringArgumentType.word())
                    .suggests((ctx, builder) -> suggestHuntTargets(builder, false, false))
                    .executes(ctx -> {
                        setHuntTarget(StringArgumentType.getString(ctx, "target"));
                        return 1;
                    })
                )
                .executes(ctx -> {
                    Minecraft client = Minecraft.getInstance();
                    if (client.player != null) {
                        String cur = getActiveHuntTargetName();
                        String status = cur.isEmpty() ? "§7Kein aktives Ziel" : ("§c" + cur);
                        client.player.sendSystemMessage(Component.literal("§5§l[HUNT] §7Aktuelles Ziel: " + status + " §7| §e/hunt on <Spieler> §7| §e/hunt off"));
                    }
                    return 1;
                })
            );

            // /team create <Name> | /team join <ExakterName> | /team hunt <Spieler|off> | /team leave | /team info
            dispatcher.register(ClientCommands.literal("team")
                .then(ClientCommands.literal("create")
                    .then(ClientCommands.argument("name", StringArgumentType.word())
                        .suggests((ctx, builder) -> suggestTeamCreateNames(builder))
                        .executes(ctx -> {
                            PixClientTeam.createTeam(StringArgumentType.getString(ctx, "name"));
                            return 1;
                        })
                    )
                )
                .then(ClientCommands.literal("join")
                    .then(ClientCommands.argument("name", StringArgumentType.word())
                        .suggests((ctx, builder) -> suggestTeamJoinNames(builder))
                        .executes(ctx -> {
                            PixClientTeam.joinTeam(StringArgumentType.getString(ctx, "name"));
                            return 1;
                        })
                    )
                )
                .then(ClientCommands.literal("hunt")
                    .then(ClientCommands.literal("off").executes(ctx -> {
                        PixClientTeam.stopTeamHunt(true);
                        return 1;
                    }))
                    .then(ClientCommands.argument("target", StringArgumentType.word())
                        .suggests((ctx, builder) -> suggestHuntTargets(builder, true, true))
                        .executes(ctx -> {
                            PixClientTeam.startTeamHunt(StringArgumentType.getString(ctx, "target"));
                            return 1;
                        })
                    )
                )
                .then(ClientCommands.literal("leave").executes(ctx -> {
                    PixClientTeam.leaveTeam();
                    return 1;
                }))
                .then(ClientCommands.literal("info").executes(ctx -> {
                    PixClientTeam.printTeamInfo();
                    return 1;
                }))
                .executes(ctx -> {
                    PixClientTeam.printTeamInfo();
                    return 1;
                })
            );

            // /status & /satus
            dispatcher.register(ClientCommands.literal("status")
                .executes(ctx -> {
                    PixClientMinigames.requestStatus();
                    return 1;
                })
            );
            dispatcher.register(ClientCommands.literal("satus")
                .executes(ctx -> {
                    PixClientMinigames.requestStatus();
                    return 1;
                })
            );

            // /play yes | no | status | swordking | stop
            dispatcher.register(ClientCommands.literal("play")
                .then(ClientCommands.literal("yes").executes(ctx -> {
                    PixClientMinigames.setPlayReady(true);
                    return 1;
                }))
                .then(ClientCommands.literal("no").executes(ctx -> {
                    PixClientMinigames.setPlayReady(false);
                    return 1;
                }))
                .then(ClientCommands.literal("status").executes(ctx -> {
                    PixClientMinigames.printPlayStatus();
                    return 1;
                }))
                .then(ClientCommands.literal("swordking")
                    .then(ClientCommands.literal("long").executes(ctx -> {
                        PixClientMinigames.startSwordKing(true);
                        return 1;
                    }))
                    .executes(ctx -> {
                        PixClientMinigames.startSwordKing(false);
                        return 1;
                    })
                )
                .then(ClientCommands.literal("schneeballschlacht").executes(ctx -> {
                    PixClientMinigames.startSnowballBattle();
                    return 1;
                }))
                .then(ClientCommands.literal("schneeball").executes(ctx -> {
                    PixClientMinigames.startSnowballBattle();
                    return 1;
                }))
                .then(ClientCommands.literal("stop").executes(ctx -> {
                    PixClientMinigames.stopMinigame();
                    return 1;
                }))
                .executes(ctx -> {
                    Minecraft client = Minecraft.getInstance();
                    if (client.player != null) {
                        client.player.sendSystemMessage(Component.literal("§5§l=== Pix Client Minigames (/play) ==="));
                        client.player.sendSystemMessage(Component.literal("§e/status §7- Zeigt alle Spieler (mit/ohne Pix Client)"));
                        client.player.sendSystemMessage(Component.literal("§e/play yes §7| §e/play no §7- Mitspielen an/aus"));
                        client.player.sendSystemMessage(Component.literal("§e/play status §7- Wer spielt mit?"));
                        client.player.sendSystemMessage(Component.literal("§6/play swordking §7- Hostet SwordKing (6 Stufen) §6[PREMIUM]"));
                        client.player.sendSystemMessage(Component.literal("§6/play swordking long §7- Hostet SwordKing Long (18 Stufen) §6[PREMIUM]"));
                        client.player.sendSystemMessage(Component.literal("§b/play schneeballschlacht §7- Hostet Schneeballschlacht §6[PREMIUM]"));
                        client.player.sendSystemMessage(Component.literal("§c/play stop §7- Beendet laufendes Minigame"));
                    }
                    return 1;
                })
            );
        });

        openGuiKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.pixclient.menu",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_RSHIFT,
            PIXCLIENT_CATEGORY
        ));

        toggleXrayKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.pixclient.xray",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_X,
            PIXCLIENT_CATEGORY
        ));

        toggleSelfFightKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.pixclient.self_fight",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_R,
            PIXCLIENT_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            PixClientMinigames.tick(client);

            while (openGuiKey.consumeClick()) {
                if (client.player != null) {
                    if (areCheatsBlocked()) {
                        notifyCheatsBlocked();
                    } else {
                        client.gui.setScreen(new PixClientScreen());
                    }
                }
            }

            while (toggleXrayKey.consumeClick()) {
                if (client.player != null) {
                    if (areCheatsBlocked()) {
                        notifyCheatsBlocked();
                    } else {
                        toggleVisualXray();
                    }
                }
            }

            while (toggleSelfFightKey.consumeClick()) {
                if (client.player != null) {
                    if (areCheatsBlocked()) {
                        notifyCheatsBlocked();
                    } else {
                        toggleFullSelfFighting();
                    }
                }
            }

            LocalPlayer player = client.player;
            if (player == null || client.level == null || client.gameMode == null) return;

            String exactPlayerName = player.getName().getString();
            if (!exactPlayerName.equals(verifiedLicensePlayer)) {
                verifiedLicensePlayer = exactPlayerName;
                loadPremiumStateFor(exactPlayerName);
            }

            if (areCheatsBlocked()) {
                if (visualXrayEnabled) {
                    visualXrayEnabled = false;
                    player.removeEffect(MobEffects.NIGHT_VISION);
                    reloadWorldChunks(client);
                }
                if (freecamEnabled) {
                    disableFreecam(player);
                }
                if (fullSelfFightingEnabled || fsfControlsHeld) {
                    fullSelfFightingEnabled = false;
                    releaseFsfControls(client);
                }
                if (client.gui.screen() instanceof PixClientScreen) {
                    client.gui.setScreen(null);
                }
                killAuraEnabled = false;
                flyEnabled = false;
                radarEnabled = false;
                stopAutoHeal(client, player);
                autoHealEnabled = false;
                autoExtinguishEnabled = false;
                autoLavaEnabled = false;
                extinguishState = 0;
                lavaState = 0;
                cobwebWaterState = 0;
            cobwebPlaceState = 0;
            lavaPlacedPos = null;
                cobwebPlaceState = 0;
                lavaPlacedPos = null;
                randomAttackDelayTicks = 0;
                flyTicks = 0;
                ultraPulseTick = 0;
                return;
            }

            if (!isPremiumUnlocked) {
                if (visualXrayEnabled) {
                    visualXrayEnabled = false;
                    reloadWorldChunks(client);
                }
                if (freecamEnabled) {
                    disableFreecam(player);
                }
                if (fullSelfFightingEnabled || fsfControlsHeld) {
                    fullSelfFightingEnabled = false;
                    releaseFsfControls(client);
                }
                radarEnabled = false;
                autoExtinguishEnabled = false;
                autoLavaEnabled = false;
                extinguishState = 0;
                lavaState = 0;
                if (flyMode == 2) {
                    flyMode = 1;
                }
            }

            // Team-Status & Rollen-Sync mit Teammitgliedern
            if (!isSelfDisabled) {
                PixClientTeam.tick(
                    client, player,
                    findLavaBucketInHotbar(player) >= 0,
                    findCobwebInHotbar(player) >= 0,
                    findAxeInHotbar(player) >= 0,
                    healState == 1,
                    fsfCurrentTarget
                );
            }

            // Unauffaellig-Modus ist strikt nur fuer Ultra Pass / Owner (nicht fuer Premium!)
            if (!canUseStealthSelfFight() && selfFightMode != 0) {
                selfFightMode = 0;
            }

            // Premium 10-Minuten-Tageslimit fuer Ultra-Features (Auto-Lava & Full Self Fighting Normal)
            if ((autoLavaEnabled || fullSelfFightingEnabled) && !isUltraUnlocked && !isOwnerUnlocked) {
                tickPremiumUltraTrial(client, player);
            }

            if (visualXrayEnabled && !player.hasEffect(MobEffects.NIGHT_VISION)) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600, 0, false, false, false));
            }

            if (restoreSlotAfterShieldBreak >= 0) {
                switchHotbarSlot(player, restoreSlotAfterShieldBreak);
                restoreSlotAfterShieldBreak = -1;
            }

            if (freecamEnabled && isPremiumUnlocked) {
                if (fsfControlsHeld) releaseFsfControls(client);
                if (healHoldingUse) stopAutoHeal(client, player);
                handleFreecam(client, player);
            } else if (fullSelfFightingEnabled && hasUltraAccessNow()) {
                handleFullSelfFighting(client, player);
            } else {
                if (fsfControlsHeld) releaseFsfControls(client);

                // PvP Auto-Sprint (Free)
                if (autoSprintEnabled && client.options.keyUp.isDown() && !player.isShiftKeyDown() && !player.isUsingItem()) {
                    player.setSprinting(true);
                }

                // PvP Auto-Loeschen mit Wassereimer (Premium)
                if (autoExtinguishEnabled && isPremiumUnlocked) {
                    handleAutoExtinguish(client, player);
                } else {
                    extinguishState = 0;
                }

                // PvP Auto-Heal (nimmt staerkstes Heal-Item in der Hotbar)
                boolean healingNow = false;
                if (autoHealEnabled && client.gui.screen() == null && extinguishState == 0) {
                    healingNow = handleAutoHeal(client, player);
                } else if (healHoldingUse || healState != 0) {
                    stopAutoHeal(client, player);
                }

                // PvP Auto-Lava (Ultra / 10m Premium-Test)
                if (autoLavaEnabled && hasUltraAccessNow() && client.gui.screen() == null && extinguishState == 0 && !healingNow) {
                    handleAutoLava(client, player, null);
                } else {
                    lavaState = 0;
                }

                if (killAuraEnabled && client.gui.screen() == null && !player.isUsingItem() && extinguishState == 0 && lavaState == 0 && !healingNow) {
                    handleSmartKillAura(client, player);
                } else {
                    randomAttackDelayTicks = 0;
                }

                if (flyEnabled) {
                    handleFly(client, player);
                } else {
                    flyTicks = 0;
                    ultraPulseTick = 0;
                }
            }

            if (radarEnabled && isPremiumUnlocked) {
                stepOreRadarScan(client, player);
            }

            handleNoFall(client, player);
        });

        // Kompaktes Neon-HUD oben links (inkl. SwordKing Live-Anzeige!)
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "hud"), (drawContext, tickCounter) -> {
            Minecraft client = Minecraft.getInstance();
            LocalPlayer player = client.player;
            if (player == null || isSelfDisabled) return;

            String tierBadge = isRemotelyDisabled
                ? "§c§l[DEAKTIVIERT]"
                : (isOwnerUnlocked ? "§4§l[OWNER]" : (isUltraUnlocked ? "§b§l[ULTRA]" : (isPremiumUnlocked ? "§6[PREMIUM]" : "§7[FREE]")));
            drawContext.text(client.font, "§5§lPIX§d§lCLIENT §7v2.2 (26.3) " + tierBadge, 8, 8, 0xFFFFFFFF, true);
            int y = 20;

            if (PixClientMinigames.swordKingActive) {
                drawContext.text(client.font, PixClientMinigames.getSelfSwordKingHudLine(), 8, y, 0xFFFFFFFF, true);
                y += 10;
                String leader = PixClientMinigames.getLeaderSwordKingHudLine();
                if (!leader.isEmpty()) {
                    drawContext.text(client.font, leader, 8, y, 0xFFFFFFFF, true);
                    y += 12;
                }
            } else if (PixClientMinigames.snowballActive) {
                drawContext.text(client.font, PixClientMinigames.getSnowballHudLine(), 8, y, 0xFFFFFFFF, true);
                y += 12;
            }

            if (visualXrayEnabled && isPremiumUnlocked) {
                drawContext.text(client.font, "§b• Visual X-Ray §7(Volle Sichtweite)", 8, y, 0xFFFFFFFF, true);
                y += 10;
            }
            if (freecamEnabled && isPremiumUnlocked) {
                drawContext.text(client.font, "§e• Freecam §7(Aktiv)", 8, y, 0xFFFFFFFF, true);
                y += 10;
            }
            if (PixClientTeam.isInTeam()) {
                String roleStr = PixClientTeam.getRoleLabel(player.getName().getString());
                String tHunt = PixClientTeam.isTeamHuntActive() ? (" §7-> §c" + PixClientTeam.teamHuntTarget) : "";
                drawContext.text(client.font, "§a• Team: §f" + PixClientTeam.teamName + " §7[" + roleStr + "]" + tHunt, 8, y, 0xFFFFFFFF, true);
                y += 10;
            } else if (!huntTargetName.isEmpty()) {
                drawContext.text(client.font, "§c• Hunt: §f" + huntTargetName + " §7(Ziel: " + getSelfFightTargetModeLabel() + ")", 8, y, 0xFFFFFFFF, true);
                y += 10;
            }
            if (fullSelfFightingEnabled && hasUltraAccessNow()) {
                String modeTag = (selfFightMode == 2 && canUseStealthSelfFight()) ? " §c§l[Profi]" : ((selfFightMode == 1 && canUseStealthSelfFight()) ? " §a[Unauff.]" : " §e[Normal]");
                String tgtInfo = fsfCurrentTarget != null ? (" §7-> §c" + fsfCurrentTarget.getName().getString()) : (" §7(" + getSelfFightTargetModeLabel() + ")");
                String trialInfo = (!isUltraUnlocked && !isOwnerUnlocked) ? (" §e[" + getRemainingTrialFormatted() + "]") : "";
                drawContext.text(client.font, "§b§l• Self-Fight" + modeTag + tgtInfo + trialInfo, 8, y, 0xFFFFFFFF, true);
                y += 10;
            }
            if (autoLavaEnabled && hasUltraAccessNow()) {
                String trialInfo = (!isUltraUnlocked && !fullSelfFightingEnabled) ? (" §e[" + getRemainingTrialFormatted() + "]") : "";
                drawContext.text(client.font, "§6• Auto-Lava" + trialInfo, 8, y, 0xFFFFFFFF, true);
                y += 10;
            }
            if (autoHealEnabled) {
                String hState = healState == 1 ? " §a[Heilt...]" : "";
                drawContext.text(client.font, "§d• Auto-Heal §7(Bestes Item)" + hState, 8, y, 0xFFFFFFFF, true);
                y += 10;
            }
            if (autoExtinguishEnabled && isPremiumUnlocked) {
                drawContext.text(client.font, "§9• Auto-Loeschen §7(Wassereimer)", 8, y, 0xFFFFFFFF, true);
                y += 10;
            }
            if (killAuraEnabled) {
                String shieldTag = autoShieldBreak ? " §6[ShieldBreak]" : "";
                String stealthTag = smartAntiCheatMode ? " §a[Smart]" : "";
                drawContext.text(client.font, "§c• KillAura §7(" + KILLAURA_RANGES[killAuraRangeIndex] + "m)" + stealthTag + shieldTag,
                    8, y, 0xFFFFFFFF, true);
                y += 10;
            }
            if (flyEnabled) {
                drawContext.text(client.font, "§a• Fliegen §7(" + getFlyModeLabel() + ")",
                    8, y, 0xFFFFFFFF, true);
                y += 10;
            }
            if (radarEnabled && isPremiumUnlocked) {
                String arrow = nearestOrePos != null ? getDirectionArrow(player, nearestOrePos) + " " : "";
                drawContext.text(client.font, "§d[Radar 48m] " + arrow + nearestOreText,
                    8, y + 2, 0xFFFFFFFF, true);
            }
        });
    }

    public static void redeemCode(String input) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;

        String exactName = player.getName().getString();
        String cleanInput = input.replaceAll("\\s+", "");

        // 0. Pruefung: Geheimer OWNER-Code (#1)
        String ownerHashed = sha256(OWNER_SALT + cleanInput);
        if (PixVaultCrypto.constantTimeEquals(OWNER_HASH, ownerHashed)) {
            failedCodeAttempts = 0;
            isOwnerUnlocked = true;
            isUltraUnlocked = true;
            isPremiumUnlocked = true;
            isRemotelyDisabled = false;
            verifiedLicensePlayer = exactName;
            savePremiumState(PixVaultCrypto.BOUND_VERSION + ":OWNER:" + OWNER_HASH);
            player.sendSystemMessage(Component.literal("§5§l[PIX CLIENT v2.2] §4§lRANG OWNER AKTIVIERT! §aAlle Ultra- & Premium-Features + §e/deaktivieren @Name §afreigeschaltet."));
            return;
        }

        // 0b. Pruefung: 2. OWNER-Zugang (exklusiv fuer CrgNiklas)
        if (exactName.equalsIgnoreCase(OWNER2_NAME)) {
            String owner2Hashed = sha256(OWNER2_SALT + cleanInput);
            if (PixVaultCrypto.constantTimeEquals(OWNER2_HASH, owner2Hashed)) {
                failedCodeAttempts = 0;
                isOwnerUnlocked = true;
                isUltraUnlocked = true;
                isPremiumUnlocked = true;
                isRemotelyDisabled = false;
                verifiedLicensePlayer = exactName;
                savePremiumState(PixVaultCrypto.BOUND_VERSION + ":OWNER2:" + OWNER2_HASH);
                player.sendSystemMessage(Component.literal("§5§l[PIX CLIENT v2.2] §4§l2. OWNER-ZUGANG AKTIVIERT fuer §f" + exactName + "§4! §aAlle Ultra-, Premium- & Owner-Features sind aktiv."));
                return;
            }
        }

        // Brute-Force-Schutz: nach 3 falschen Versuchen 15 Sekunden Sperre
        long now = System.currentTimeMillis();
        if (now < codeLockoutUntilMs) {
            long sec = Math.max(1, (codeLockoutUntilMs - now + 999) / 1000);
            player.sendSystemMessage(Component.literal("§5[Pix Client] §cZu viele Fehlversuche! Warte noch §e" + sec + "s§c."));
            return;
        }

        // 1. Pruefung: PixVault-2.2-ULTRA 30-Bit Binaercode (Upgrade auch moeglich, wenn Premium schon aktiv ist!)
        String expectedUltra = PixVaultCrypto.deriveUltraCode(exactName);
        if (!expectedUltra.isEmpty() && PixVaultCrypto.constantTimeEquals(expectedUltra, cleanInput)) {
            failedCodeAttempts = 0;
            isUltraUnlocked = true;
            isPremiumUnlocked = true;
            verifiedLicensePlayer = exactName;
            savePremiumState(PixVaultCrypto.deriveLicenseFileToken(exactName, "ULTRA"));
            player.sendSystemMessage(Component.literal("§5§l[PIX CLIENT v2.2] §b§lULTRA PASS FREIGESCHALTET fuer §f" + exactName + "§b! §aAuto-Lava, Full Self Fighting (unbegrenzt) & alle Premium-Features sind aktiv."));
            return;
        }

        if (isUltraUnlocked) {
            player.sendSystemMessage(Component.literal("§b[Pix Client] §aUltra Pass (v" + PixVaultCrypto.BOUND_VERSION + ") ist fuer §f" + exactName + " §abereits aktiv!"));
            return;
        }

        // 2. Pruefung: PixVault-2.2-PREM 30-Bit Binaercode
        String expectedPrem = PixVaultCrypto.derivePremiumCode(exactName);
        if (!expectedPrem.isEmpty() && PixVaultCrypto.constantTimeEquals(expectedPrem, cleanInput)) {
            failedCodeAttempts = 0;
            isPremiumUnlocked = true;
            verifiedLicensePlayer = exactName;
            savePremiumState(PixVaultCrypto.deriveLicenseFileToken(exactName, "PREMIUM"));
            player.sendSystemMessage(Component.literal("§5§l[PIX CLIENT v2.2] §6§lPREMIUM FREIGESCHALTET fuer §f" + exactName + "§6! §aAlle Premium-Features + §b10 Min/Tag Ultra-Test §asind aktiv."));
            return;
        }

        failedCodeAttempts++;
        if (failedCodeAttempts >= 3) {
            failedCodeAttempts = 0;
            codeLockoutUntilMs = now + 15_000L;
            player.sendSystemMessage(Component.literal("§5[Pix Client] §cUngueltiger PixVault-2.2 Code! 3 Fehlversuche -> 15s Sperre."));
        } else {
            player.sendSystemMessage(Component.literal("§5[Pix Client] §cUngueltiger Code fuer §f" + exactName + " §c(v" + PixVaultCrypto.BOUND_VERSION + ")! Codes aus v1.8/v2.0/v2.1 gelten in v2.2 nicht mehr."));
        }
    }

    public static void notifyPremiumRequired(String featureName) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            client.player.sendOverlayMessage(Component.literal("§5[Pix Client] §6" + featureName + " §cist nur mit §6PREMIUM §cverfuegbar! Loese deinen Code mit §e/code <CODE> §cein."));
        }
    }

    private static Path getLicensePath() {
        return FabricLoader.getInstance().getConfigDir().resolve("pixclient_license_v2_2.dat");
    }

    private static Path getUltraTrialPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("pixclient_ultra_trial_v2.dat");
    }

    public static void setRemotelyDisabled(boolean disabled, String ownerName) {
        isRemotelyDisabled = disabled;
        Minecraft client = Minecraft.getInstance();
        if (disabled) {
            killAuraEnabled = false;
            flyEnabled = false;
            radarEnabled = false;
            if (visualXrayEnabled) {
                visualXrayEnabled = false;
                if (client.player != null) client.player.removeEffect(MobEffects.NIGHT_VISION);
                reloadWorldChunks(client);
            }
            if (client.gui.screen() instanceof PixClientScreen) {
                client.gui.setScreen(null);
            }
            if (client.player != null) {
                client.player.sendSystemMessage(Component.literal("§4§l[PIX CLIENT] §cDein Pix Client wurde vom Owner (§f" + ownerName + "§c) deaktiviert!"));
            }
        } else {
            if (client.player != null) {
                client.player.sendSystemMessage(Component.literal("§4§l[PIX CLIENT] §aDein Pix Client wurde vom Owner (§f" + ownerName + "§a) wieder aktiviert!"));
            }
        }
    }

    public static void setSelfDisabled(boolean disabled) {
        isSelfDisabled = disabled;
        Minecraft client = Minecraft.getInstance();
        if (disabled) {
            killAuraEnabled = false;
            flyEnabled = false;
            radarEnabled = false;
            autoHealEnabled = false;
            autoExtinguishEnabled = false;
            autoLavaEnabled = false;
            fullSelfFightingEnabled = false;
            extinguishState = 0;
            lavaState = 0;
            cobwebWaterState = 0;
            cobwebPlaceState = 0;
            lavaPlacedPos = null;
            releaseFsfControls(client);
            stopAutoHeal(client, client.player);
            if (freecamEnabled) {
                disableFreecam(client.player);
            }
            if (visualXrayEnabled) {
                visualXrayEnabled = false;
                if (client.player != null) client.player.removeEffect(MobEffects.NIGHT_VISION);
                reloadWorldChunks(client);
            }
            if (client.gui.screen() instanceof PixClientScreen) {
                client.gui.setScreen(null);
            }
            saveUltraTrialState();
        } else {
            if (client.player != null) {
                client.player.sendSystemMessage(Component.literal("§5§l[PIX CLIENT] §aPix Client wurde wieder aktiviert!"));
            }
        }
    }

    public static boolean areCheatsBlocked() {
        return isSelfDisabled || isRemotelyDisabled || PixClientMinigames.isAnyMinigameActive();
    }

    public static void notifyCheatsBlocked() {
        if (isSelfDisabled) return; // Komplett stumm, solange /pix deaktivieren aktiv ist
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            if (isRemotelyDisabled) {
                client.player.sendOverlayMessage(Component.literal("§4§l[PIX CLIENT] §cAlle Funktionen wurden vom Owner deaktiviert!"));
            } else if (PixClientMinigames.isAnyMinigameActive()) {
                client.player.sendOverlayMessage(Component.literal("§6§l[Minigame] §cCheats sind waehrend eines aktiven Spiels deaktiviert!"));
            }
        }
    }

    public static void notifyDisabled() {
        notifyCheatsBlocked();
    }

    private static CompletableFuture<Suggestions> suggestOnlinePlayers(SuggestionsBuilder builder) {
        return suggestOnlinePlayers(builder, true);
    }

    private static CompletableFuture<Suggestions> suggestOnlinePlayers(SuggestionsBuilder builder, boolean includeAllSelector) {
        Minecraft client = Minecraft.getInstance();
        ClientPacketListener handler = client.getConnection();
        String selfName = client.player != null ? client.player.getName().getString() : "";
        String remaining = builder.getRemaining().toLowerCase(Locale.ROOT);
        boolean withAt = remaining.startsWith("@");

        if (includeAllSelector && "@a".startsWith(remaining)) {
            builder.suggest("@a");
        }
        if (handler != null) {
            for (PlayerInfo entry : handler.getOnlinePlayers()) {
                String name = entry.getProfile().name();
                if (name == null || name.isBlank()) continue;
                if (!includeAllSelector && name.equalsIgnoreCase(selfName)) continue;
                String candidate = withAt ? ("@" + name) : name;
                if (candidate.toLowerCase(Locale.ROOT).startsWith(remaining)) {
                    builder.suggest(candidate);
                }
            }
        }
        return builder.buildFuture();
    }

    private static CompletableFuture<Suggestions> suggestHuntTargets(
        SuggestionsBuilder builder, boolean excludeTeammates, boolean includeOff
    ) {
        Minecraft client = Minecraft.getInstance();
        ClientPacketListener handler = client.getConnection();
        String selfName = client.player != null ? client.player.getName().getString() : "";
        String remaining = builder.getRemaining().toLowerCase(Locale.ROOT);
        boolean withAt = remaining.startsWith("@");

        if (includeOff && !withAt && "off".startsWith(remaining)) {
            builder.suggest("off");
        }

        Set<String> candidates = new LinkedHashSet<>();
        if (handler != null) {
            for (PlayerInfo entry : handler.getOnlinePlayers()) {
                String name = entry.getProfile().name();
                if (name != null && !name.isBlank()) {
                    candidates.add(name);
                }
            }
        }
        if (client.level != null) {
            for (Player worldPlayer : client.level.players()) {
                String name = worldPlayer.getName().getString();
                if (name != null && !name.isBlank()) {
                    candidates.add(name);
                }
            }
        }

        int addedOthers = 0;
        for (String name : candidates) {
            if (name.equalsIgnoreCase(selfName)) continue;
            if (excludeTeammates && PixClientTeam.isTeammateName(name)) continue;
            String sug = withAt ? ("@" + name) : name;
            if (sug.toLowerCase(Locale.ROOT).startsWith(remaining)) {
                builder.suggest(sug);
                addedOthers++;
            }
        }

        // Fallback fuer Singleplayer / Solo-Test: eigenen Namen vorschlagen, damit Tab-Vorschlaege immer sichtbar sind
        if (addedOthers == 0 && !selfName.isBlank()) {
            String sug = withAt ? ("@" + selfName) : selfName;
            if (sug.toLowerCase(Locale.ROOT).startsWith(remaining)) {
                builder.suggest(sug);
            }
        }
        return builder.buildFuture();
    }

    private static CompletableFuture<Suggestions> suggestTeamCreateNames(SuggestionsBuilder builder) {
        Minecraft client = Minecraft.getInstance();
        ClientPacketListener handler = client.getConnection();
        String remaining = builder.getRemaining().toLowerCase(Locale.ROOT);
        if (client.player != null) {
            String own = "Team_" + client.player.getName().getString();
            if (own.toLowerCase(Locale.ROOT).startsWith(remaining)) {
                builder.suggest(own);
            }
        }
        if (handler != null) {
            for (PlayerInfo entry : handler.getOnlinePlayers()) {
                String name = entry.getProfile().name();
                if (name != null && !name.isBlank() && name.toLowerCase(Locale.ROOT).startsWith(remaining)) {
                    builder.suggest(name);
                }
            }
        }
        return builder.buildFuture();
    }

    private static CompletableFuture<Suggestions> suggestTeamJoinNames(SuggestionsBuilder builder) {
        Minecraft client = Minecraft.getInstance();
        ClientPacketListener handler = client.getConnection();
        String remaining = builder.getRemaining().toLowerCase(Locale.ROOT);
        for (String team : PixClientTeam.getKnownTeamNames()) {
            if (team.toLowerCase(Locale.ROOT).startsWith(remaining)) {
                builder.suggest(team);
            }
        }
        if (handler != null) {
            for (PlayerInfo entry : handler.getOnlinePlayers()) {
                String name = entry.getProfile().name();
                if (name != null && !name.isBlank() && name.toLowerCase(Locale.ROOT).startsWith(remaining)) {
                    builder.suggest(name);
                }
            }
        }
        return builder.buildFuture();
    }

    public static String getActiveHuntTargetName() {
        if (PixClientTeam.isTeamHuntActive()) {
            return PixClientTeam.teamHuntTarget;
        }
        return huntTargetName != null ? huntTargetName : "";
    }

    public static void setHuntTarget(String rawTarget) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;
        String clean = rawTarget == null ? "" : rawTarget.trim();
        if (clean.startsWith("@")) clean = clean.substring(1).trim();
        if (clean.isEmpty()) {
            player.sendSystemMessage(Component.literal("§5[HUNT] §cBitte gib einen Spielernamen an: §e/hunt on <Spieler>"));
            return;
        }
        if (clean.equalsIgnoreCase(player.getName().getString())) {
            player.sendSystemMessage(Component.literal("§5[HUNT] §cDu kannst dich nicht selbst als Jagdziel setzen!"));
            return;
        }
        huntTargetName = clean;
        player.sendSystemMessage(Component.literal("§5§l[HUNT] §cJagdziel gesetzt auf: §f" + clean + " §7— Stelle im Pix Client-Menue bei Self-Fight das Ziel auf §eChat§7!"));
    }

    public static void stopHunt() {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        huntTargetName = "";
        if (PixClientTeam.isTeamHuntActive()) {
            PixClientTeam.stopTeamHunt(true);
        }
        if (player != null) {
            player.sendSystemMessage(Component.literal("§5[HUNT] §eJagd deaktiviert (§7/hunt off§e)."));
        }
    }

    public static void cycleSelfFightTargetMode() {
        selfFightTargetMode = (selfFightTargetMode + 1) % 4;
    }

    public static String getSelfFightTargetModeLabel() {
        return switch (selfFightTargetMode) {
            case 1 -> "Spieler";
            case 2 -> "Mobs";
            case 3 -> "Chat";
            default -> "Alle";
        };
    }

    private static String formatCurrentDateTime() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")) + " Uhr";
    }

    private static void loadPremiumStateFor(String exactName) {
        isPremiumUnlocked = false;
        isUltraUnlocked = false;
        isOwnerUnlocked = false;
        premiumActivatedAt = "";
        loadUltraTrialState();
        try {
            Path p = getLicensePath();
            if (!Files.exists(p)) {
                Path legacy = FabricLoader.getInstance().getConfigDir().resolve("pixhack_license_v2_2.dat");
                if (Files.exists(legacy)) {
                    p = legacy;
                }
            }
            if (Files.exists(p)) {
                String content = Files.readString(p, StandardCharsets.UTF_8).trim();
                String[] lines = content.split("\\R");
                String savedToken = lines.length > 0 ? lines[0].trim() : "";
                String savedDate = "";
                if (lines.length > 1 && lines[1].trim().startsWith("ACTIVATED:")) {
                    savedDate = lines[1].trim().substring("ACTIVATED:".length()).trim();
                } else {
                    Instant modTime = Files.getLastModifiedTime(p).toInstant();
                    savedDate = LocalDateTime.ofInstant(modTime, ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")) + " Uhr";
                }

                // Strikt an Version 2.2.0 gebunden
                if (!savedToken.startsWith(PixVaultCrypto.BOUND_VERSION + ":")) {
                    return;
                }
                String expectedOwnerToken = PixVaultCrypto.BOUND_VERSION + ":OWNER:" + OWNER_HASH;
                if (PixVaultCrypto.constantTimeEquals(expectedOwnerToken, savedToken)) {
                    isOwnerUnlocked = true;
                    isUltraUnlocked = true;
                    isPremiumUnlocked = true;
                    premiumActivatedAt = savedDate;
                    return;
                }
                String expectedOwner2Token = PixVaultCrypto.BOUND_VERSION + ":OWNER2:" + OWNER2_HASH;
                if (exactName.equalsIgnoreCase(OWNER2_NAME) && PixVaultCrypto.constantTimeEquals(expectedOwner2Token, savedToken)) {
                    isOwnerUnlocked = true;
                    isUltraUnlocked = true;
                    isPremiumUnlocked = true;
                    premiumActivatedAt = savedDate;
                    return;
                }
                String expectedUltraToken = PixVaultCrypto.deriveLicenseFileToken(exactName, "ULTRA");
                if (PixVaultCrypto.constantTimeEquals(expectedUltraToken, savedToken)) {
                    isUltraUnlocked = true;
                    isPremiumUnlocked = true;
                    premiumActivatedAt = savedDate;
                    return;
                }
                String expectedPremToken = PixVaultCrypto.deriveLicenseFileToken(exactName, "PREMIUM");
                if (PixVaultCrypto.constantTimeEquals(expectedPremToken, savedToken)) {
                    isPremiumUnlocked = true;
                    premiumActivatedAt = savedDate;
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void loadUltraTrialState() {
        String today = LocalDate.now().toString();
        ultraTrialDate = today;
        ultraTrialUsedTicksToday = 0;
        try {
            Path p = getUltraTrialPath();
            if (Files.exists(p)) {
                String raw = Files.readString(p, StandardCharsets.UTF_8).trim();
                String[] parts = raw.split(":");
                if (parts.length == 2 && today.equals(parts[0])) {
                    ultraTrialUsedTicksToday = Math.max(0, Integer.parseInt(parts[1]));
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void saveUltraTrialState() {
        try {
            String today = LocalDate.now().toString();
            ultraTrialDate = today;
            Files.writeString(getUltraTrialPath(), today + ":" + ultraTrialUsedTicksToday, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    public static boolean hasUltraAccessNow() {
        if (isUltraUnlocked || isOwnerUnlocked) return true;
        if (!isPremiumUnlocked) return false;
        String today = LocalDate.now().toString();
        if (!today.equals(ultraTrialDate)) {
            ultraTrialDate = today;
            ultraTrialUsedTicksToday = 0;
            saveUltraTrialState();
        }
        return ultraTrialUsedTicksToday < ULTRA_DAILY_TRIAL_TICKS;
    }

    public static String getRemainingTrialFormatted() {
        int remTicks = Math.max(0, ULTRA_DAILY_TRIAL_TICKS - ultraTrialUsedTicksToday);
        int totalSec = (remTicks + 19) / 20;
        int min = totalSec / 60;
        int sec = totalSec % 60;
        return String.format("%d:%02d", min, sec);
    }

    private static void tickPremiumUltraTrial(Minecraft client, LocalPlayer player) {
        String today = LocalDate.now().toString();
        if (!today.equals(ultraTrialDate)) {
            ultraTrialDate = today;
            ultraTrialUsedTicksToday = 0;
        }
        ultraTrialUsedTicksToday++;
        ultraTrialSaveCounter++;
        if (ultraTrialSaveCounter >= 100) {
            ultraTrialSaveCounter = 0;
            saveUltraTrialState();
        }
        if (ultraTrialUsedTicksToday >= ULTRA_DAILY_TRIAL_TICKS) {
            saveUltraTrialState();
            autoLavaEnabled = false;
            fullSelfFightingEnabled = false;
            lavaState = 0;
            releaseFsfControls(client);
            player.sendSystemMessage(Component.literal("§5[Pix Client] §cDein 10-Minuten Premium-Tageslimit fuer Ultra-Features ist aufgebraucht! Hol dir den §b§lULTRA PASS §cfuer unbegrenzte Nutzung."));
            player.sendOverlayMessage(Component.literal("§c10m Tageslimit erreicht — §bULTRA PASS §cerforderlich!"));
        }
    }

    public static void notifyUltraRequired(String featureName) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            if (isPremiumUnlocked && !isUltraUnlocked) {
                client.player.sendOverlayMessage(Component.literal("§5[Pix Client] §cDein 10-Minuten Premium-Tageslimit fuer §b" + featureName + " §cist heute aufgebraucht! Upgrade auf §b§lULTRA PASS§c."));
            } else {
                client.player.sendOverlayMessage(Component.literal("§5[Pix Client] §b" + featureName + " §cist nur mit §b§lULTRA PASS §c(oder 10 Min/Tag mit §6PREMIUM§c) nutzbar!"));
            }
        }
    }

    private static void savePremiumState(String token) {
        try {
            premiumActivatedAt = formatCurrentDateTime();
            String payload = token + "\nACTIVATED:" + premiumActivatedAt;
            Files.writeString(getLicensePath(), payload, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    public static void printGamesList() {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;
        player.sendSystemMessage(Component.literal("§5§l=== PIX CLIENT Minigames (/games) ==="));
        player.sendSystemMessage(Component.literal("§61. SwordKing (Normal - 6 Stufen) §7→ §b/play swordking §6[PREMIUM-Host]"));
        player.sendSystemMessage(Component.literal("   §7Holz bis Netherit | Ziel: §6100 Netherit-Bloecke §7| 4s Eisen & 15s Brot"));
        player.sendSystemMessage(Component.literal("§62. SwordKing Long (18 Stufen) §7→ §b/play swordking long §6[PREMIUM-Host]"));
        player.sendSystemMessage(Component.literal("   §7Je 2 Zwischenstufen (Schaerfe II / IV + Feuer) | Ziel: §6OP-Goldapfel"));
        player.sendSystemMessage(Component.literal("§b3. Schneeballschlacht §7→ §b/play schneeballschlacht §6[PREMIUM-Host]"));
        player.sendSystemMessage(Component.literal("   §76 Stacks Schneebaelle (§c2 Herzen/Treffer§7), 2 Goldaepfel, 6 Steak | Tod = Verloren"));
        player.sendSystemMessage(Component.literal("§7Lobby-Befehle: §e/status §7| §e/play yes §7| §e/play no §7| §e/play status §7| §c/play stop"));
    }

    public static void printServiceMode() {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;

        String exactName = player.getName().getString();
        String paket = isOwnerUnlocked
            ? "§4§lOWNER §7(inkl. §bULTRA §7& §6PREMIUM§7)"
            : (isUltraUnlocked ? "§b§lULTRA PASS §7(inkl. §6PREMIUM§7)" : (isPremiumUnlocked ? "§6§lPREMIUM" : "§7FREE"));

        player.sendSystemMessage(Component.literal("§5§l=== PIX CLIENT v2.2 [SERVICE MODUS] ==="));
        player.sendSystemMessage(Component.literal("§7• Version: §fPIX CLIENT v" + PixVaultCrypto.BOUND_VERSION + " §7(Minecraft 26.3 Fabric)"));
        player.sendSystemMessage(Component.literal("§7• Account: §f" + exactName));
        player.sendSystemMessage(Component.literal("§7• Paket: " + paket));
        if (isPremiumUnlocked) {
            String when = (premiumActivatedAt != null && !premiumActivatedAt.isEmpty()) ? premiumActivatedAt : "Unbekannt";
            player.sendSystemMessage(Component.literal("§7• Freigeschaltet am: §a" + when));
            if (!isUltraUnlocked) {
                player.sendSystemMessage(Component.literal("§7• Ultra-Testzeit heute: §b" + getRemainingTrialFormatted() + " §7von 10:00 Min"));
            }
        } else {
            player.sendSystemMessage(Component.literal("§7• Freischaltung: §eNoch kein Paket §7(/code <CODE>)"));
        }
        player.sendSystemMessage(Component.literal("§7• Lizenz-System: §dPixVault-2.2 §a(Aktiv)"));
    }

    // =====================================================
    // FREECAM (PREMIUM — ERSETZT OP-SUCHT FILTER)
    // =====================================================
    public static void toggleFreecam() {
        if (!isPremiumUnlocked) {
            notifyPremiumRequired("Freecam");
            return;
        }
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;

        if (!freecamEnabled) {
            freecamOriginX = player.getX();
            freecamOriginY = player.getY();
            freecamOriginZ = player.getZ();
            freecamOriginYaw = player.getYRot();
            freecamOriginPitch = player.getXRot();
            freecamEnabled = true;
            player.noPhysics = true;
            player.setDeltaMovement(0.0, 0.0, 0.0);
            player.sendOverlayMessage(Component.literal("§5[Pix Client] §eFreecam aktiviert! §7Dein Koerper bleibt sicher am Startpunkt."));
        } else {
            disableFreecam(player);
            player.sendOverlayMessage(Component.literal("§5[Pix Client] §7Freecam deaktiviert."));
        }
    }

    public static void disableFreecam(LocalPlayer player) {
        freecamEnabled = false;
        if (player != null) {
            player.noPhysics = false;
            player.setDeltaMovement(0.0, 0.0, 0.0);
            player.setPos(freecamOriginX, freecamOriginY, freecamOriginZ);
            player.setYRot(freecamOriginYaw);
            player.setXRot(freecamOriginPitch);
            player.fallDistance = 0.0f;
        }
    }

    private static void handleFreecam(Minecraft client, LocalPlayer player) {
        player.noPhysics = true;
        player.fallDistance = 0.0f;

        double forward = 0.0;
        double strafe = 0.0;
        if (client.options.keyUp.isDown()) forward += 1.0;
        if (client.options.keyDown.isDown()) forward -= 1.0;
        if (client.options.keyLeft.isDown()) strafe += 1.0;
        if (client.options.keyRight.isDown()) strafe -= 1.0;

        double len = Math.hypot(forward, strafe);
        if (len > 0.0) {
            forward /= len;
            strafe /= len;
        }

        double speed = 0.72;
        double vy = 0.0;
        if (client.options.keyJump.isDown()) vy = speed;
        else if (client.options.keyShift.isDown()) vy = -speed;

        float yawRad = (float) Math.toRadians(player.getYRot());
        double vx = (-Math.sin(yawRad) * forward + Math.cos(yawRad) * strafe) * speed;
        double vz = (Math.cos(yawRad) * forward + Math.sin(yawRad) * strafe) * speed;
        player.setDeltaMovement(vx, vy, vz);
    }

    // =====================================================
    // PVP AUTO-LOESCHEN MIT WASSEREIMER (PREMIUM)
    // =====================================================
    public static void toggleAutoExtinguish() {
        if (!isPremiumUnlocked) {
            notifyPremiumRequired("Auto-Loeschen (Wassereimer)");
            return;
        }
        autoExtinguishEnabled = !autoExtinguishEnabled;
        if (!autoExtinguishEnabled) {
            extinguishState = 0;
        }
    }

    private static int findWaterBucketInHotbar(LocalPlayer player) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(Items.WATER_BUCKET)) {
                return i;
            }
        }
        return -1;
    }


    private static java.lang.reflect.Method cachedSwingMethod = null;
    private static Object cachedSwingAnim = null;
    private static int cachedSwingArity = -1;
    private static boolean swingMethodResolved = false;

    private static Object resolveDefaultSwingAnim(Class<?> animClass) {
        try {
            // 1. Bevorzugt statisches Feld "DEFAULT" (z. B. SwingAnimation.DEFAULT)
            Object fallbackField = null;
            for (java.lang.reflect.Field f : animClass.getFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) && animClass.isAssignableFrom(f.getType())) {
                    Object val = f.get(null);
                    if (val == null) continue;
                    String fn = f.getName().toUpperCase(Locale.ROOT);
                    if (fn.equals("DEFAULT") || fn.equals("WHACK")) {
                        return val;
                    }
                    if (fallbackField == null && !fn.equals("NONE")) {
                        fallbackField = val;
                    }
                }
            }
            if (fallbackField != null) return fallbackField;

            // 2. Falls Enum: WHACK / DEFAULT bevorzugen, sonst ersten Nicht-NONE Eintrag
            if (animClass.isEnum()) {
                Object[] constants = animClass.getEnumConstants();
                if (constants != null && constants.length > 0) {
                    Object nonNone = null;
                    for (Object c : constants) {
                        String cn = c.toString().toUpperCase(Locale.ROOT);
                        if (cn.equals("WHACK") || cn.equals("DEFAULT")) return c;
                        if (nonNone == null && !cn.equals("NONE")) nonNone = c;
                    }
                    return nonNone != null ? nonNone : constants[0];
                }
            }

            // 3. Fallback: Record/Konstruktor (Enum, int) wie SwingAnimation(SwingAnimationType, int)
            for (java.lang.reflect.Constructor<?> ctor : animClass.getConstructors()) {
                Class<?>[] pts = ctor.getParameterTypes();
                if (pts.length == 2 && pts[0].isEnum() && pts[1] == int.class) {
                    Object enumArg = resolveDefaultSwingAnim(pts[0]);
                    if (enumArg != null) {
                        return ctor.newInstance(enumArg, 6);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static void swingMainHand(LocalPlayer player) {
        if (player == null) return;
        try {
            if (!swingMethodResolved) {
                swingMethodResolved = true;
                for (java.lang.reflect.Method m : player.getClass().getMethods()) {
                    if (!m.getName().equals("swing")) continue;
                    Class<?>[] pts = m.getParameterTypes();
                    if (pts.length == 3 && pts[0] == InteractionHand.class && pts[2] == boolean.class) {
                        Object anim = resolveDefaultSwingAnim(pts[1]);
                        if (anim != null) {
                            cachedSwingMethod = m;
                            cachedSwingAnim = anim;
                            cachedSwingArity = 3;
                            break;
                        }
                    } else if (pts.length == 1 && pts[0] == InteractionHand.class) {
                        cachedSwingMethod = m;
                        cachedSwingArity = 1;
                    } else if (pts.length == 2 && pts[0] == InteractionHand.class && pts[1] == boolean.class && cachedSwingMethod == null) {
                        cachedSwingMethod = m;
                        cachedSwingArity = 2;
                    }
                }
            }
            if (cachedSwingMethod != null) {
                if (cachedSwingArity == 3) {
                    cachedSwingMethod.invoke(player, InteractionHand.MAIN_HAND, cachedSwingAnim, false);
                } else if (cachedSwingArity == 2) {
                    cachedSwingMethod.invoke(player, InteractionHand.MAIN_HAND, false);
                } else if (cachedSwingArity == 1) {
                    cachedSwingMethod.invoke(player, InteractionHand.MAIN_HAND);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void sendRotationSync(LocalPlayer player) {
        if (player != null && player.connection != null) {
            player.connection.send(
                new ServerboundMovePlayerPacket.Rot(player.getYRot(), player.getXRot(), player.onGround(), player.horizontalCollision)
            );
        }
    }

    private static BlockPos findNearestFluidSource(Minecraft client, LocalPlayer player, Block fluidBlock, BlockPos hintPos, double maxDist) {
        if (client.level == null || player == null) return null;
        double maxDistSq = maxDist * maxDist;
        double eyeX = player.getX();
        double eyeY = player.getEyeY();
        double eyeZ = player.getZ();

        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        BlockPos[] centers = hintPos != null ? new BlockPos[]{hintPos, player.blockPosition()} : new BlockPos[]{player.blockPosition()};
        BlockPos.MutableBlockPos mut = new BlockPos.MutableBlockPos();

        for (BlockPos center : centers) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dy = -2; dy <= 2; dy++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        mut.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                        BlockState st = client.level.getBlockState(mut);
                        if (st.getBlock() == fluidBlock && st.getFluidState().isSource()) {
                            double cx = mut.getX() + 0.5 - eyeX;
                            double cy = mut.getY() + 0.45 - eyeY;
                            double cz = mut.getZ() + 0.5 - eyeZ;
                            double dSq = cx * cx + cy * cy + cz * cz;
                            if (dSq <= maxDistSq && dSq < bestDistSq) {
                                bestDistSq = dSq;
                                best = mut.immutable();
                            }
                        }
                    }
                }
            }
            if (best != null) return best;
        }
        return null;
    }

    private static void finishExtinguish(LocalPlayer player) {
        player.setXRot(extinguishPrevPitch);
        if (extinguishPrevSlot >= 0) {
            switchHotbarSlot(player, extinguishPrevSlot);
        }
        extinguishState = 0;
        extinguishRetries = 0;
        extinguishPrevSlot = -1;
        extinguishWaterPos = null;
        extinguishCooldown = 20;
    }

    private static void handleAutoExtinguish(Minecraft client, LocalPlayer player) {
        if (client.gameMode == null || client.level == null) return;

        if (extinguishCooldown > 0) {
            extinguishCooldown--;
        }

        if (extinguishState == 0) {
            if (extinguishCooldown > 0) return;
            if (!player.isOnFire() || player.isInWater() || !player.onGround()) return;

            int waterSlot = findWaterBucketInHotbar(player);
            if (waterSlot < 0) return;

            extinguishPrevSlot = player.getInventory().getSelectedSlot();
            extinguishPrevPitch = player.getXRot();
            extinguishWaterPos = player.blockPosition();
            switchHotbarSlot(player, waterSlot);
            player.setXRot(90.0f);
            sendRotationSync(player);
            extinguishState = 1;
            extinguishTimer = 1;
            extinguishRetries = 0;
            return;
        }

        if (extinguishTimer > 0) {
            if (extinguishState == 1) {
                player.setXRot(90.0f);
            } else if (extinguishState == 2 && extinguishWaterPos != null) {
                BlockPos src = findNearestFluidSource(client, player, Blocks.WATER, extinguishWaterPos, 4.5);
                if (src != null) {
                    aimAtPos(player, src.getX() + 0.5, src.getY() + 0.45, src.getZ() + 0.5);
                }
            }
            extinguishTimer--;
            return;
        }

        if (extinguishState == 1) {
            // Wasser unter die Fuesse setzen
            player.setXRot(90.0f);
            sendRotationSync(player);
            if (player.getMainHandItem().is(Items.WATER_BUCKET)) {
                client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                swingMainHand(player);
            }
            extinguishWaterPos = player.blockPosition();
            extinguishState = 2;
            extinguishTimer = 5; // 250ms warten, bis Feuer sicher aus ist
            extinguishRetries = 0;
        } else if (extinguishState == 2) {
            // Pruefen, ob Eimer schon wieder voll ist oder keine Wasserquelle mehr existiert
            int emptySlot = findEmptyBucketInHotbar(player);
            if (emptySlot < 0 || extinguishRetries >= 4) {
                finishExtinguish(player);
                return;
            }
            BlockPos src = findNearestFluidSource(client, player, Blocks.WATER, extinguishWaterPos, 4.5);
            if (src == null) {
                finishExtinguish(player);
                return;
            }
            extinguishWaterPos = src;
            switchHotbarSlot(player, emptySlot);
            aimAtPos(player, src.getX() + 0.5, src.getY() + 0.45, src.getZ() + 0.5);
            sendRotationSync(player);
            if (player.getMainHandItem().is(Items.BUCKET)) {
                client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                swingMainHand(player);
            }
            extinguishRetries++;
            extinguishTimer = 2; // 2 Ticks warten und pruefen, ob Wasser sicher aufgenommen wurde
        }
    }

    private static String sha256(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    // =====================================================
    // AUTO-LAVA (ULTRA PASS / 10 MIN/TAG PREMIUM)
    // =====================================================
    public static void toggleAutoLava() {
        if (!autoLavaEnabled && !hasUltraAccessNow()) {
            notifyUltraRequired("Auto-Lava");
            return;
        }
        autoLavaEnabled = !autoLavaEnabled;
        if (!autoLavaEnabled) {
            lavaState = 0;
            saveUltraTrialState();
        }
    }

    private static int findLavaBucketInHotbar(LocalPlayer player) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(Items.LAVA_BUCKET)) {
                return i;
            }
        }
        return -1;
    }

    private static int findSwordInHotbar(LocalPlayer player) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(ItemTags.SWORDS)) {
                return i;
            }
        }
        return -1;
    }

    private static void aimAtPos(LocalPlayer player, double tx, double ty, double tz) {
        double dx = tx - player.getX();
        double dy = ty - player.getEyeY();
        double dz = tz - player.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) (-Math.toDegrees(Math.atan2(dy, horiz)));
        player.setYRot(yaw);
        player.setXRot(Mth.clamp(pitch, -90.0f, 90.0f));
    }

    private static void finishLava(LocalPlayer player, int cooldown) {
        if (lavaPrevSlot >= 0 && player != null) {
            switchHotbarSlot(player, lavaPrevSlot);
        }
        lavaState = 0;
        lavaTimer = 0;
        lavaRetries = 0;
        lavaWalkBackTicks = 0;
        lavaPrevSlot = -1;
        lavaTargetPos = null;
        lavaPlacedPos = null;
        lavaCooldown = cooldown;
    }

    private static BlockPos confirmLavaSourceNear(Minecraft client, BlockPos hint) {
        if (client.level == null || hint == null) return null;
        BlockState direct = client.level.getBlockState(hint);
        if (direct.getBlock() == Blocks.LAVA && direct.getFluidState().isSource()) {
            return hint;
        }
        BlockPos.MutableBlockPos mut = new BlockPos.MutableBlockPos();
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    mut.set(hint.getX() + dx, hint.getY() + dy, hint.getZ() + dz);
                    BlockState st = client.level.getBlockState(mut);
                    if (st.getBlock() == Blocks.LAVA && st.getFluidState().isSource()) {
                        return mut.immutable();
                    }
                }
            }
        }
        return null;
    }

    private static boolean handleAutoLava(Minecraft client, LocalPlayer player, LivingEntity forcedTarget) {
        if (client.gameMode == null || client.level == null) return false;

        if (lavaCooldown > 0) {
            lavaCooldown--;
        }

        if (lavaState == 0) {
            if (lavaCooldown > 0) return false;
            int lavaSlot = findLavaBucketInHotbar(player);
            if (lavaSlot < 0) return false;

            LivingEntity target = forcedTarget != null
                ? forcedTarget
                : findSmartTarget(client, player, 4.6, killAuraTargetMode, true);
            if (target == null || target.isOnFire() || target.isInWater()) return false;

            double dist = player.distanceTo(target);
            if (dist < 1.9 || dist > 4.4) return false;

            BlockPos tPos = target.blockPosition();
            // Pruefen, ob unter dem Gegner ein fester Block liegt (auch bei kleinem Sprung)
            BlockPos groundPos = tPos.below();
            if (client.level.isEmptyBlock(groundPos) && !client.level.isEmptyBlock(groundPos.below())) {
                tPos = groundPos;
                groundPos = tPos.below();
            }
            if (client.level.isEmptyBlock(groundPos)) return false;

            lavaTargetPos = tPos;
            lavaPlacedPos = tPos;
            lavaPrevSlot = player.getInventory().getSelectedSlot();
            switchHotbarSlot(player, lavaSlot);
            aimAtPos(player, groundPos.getX() + 0.5, groundPos.getY() + 1.0, groundPos.getZ() + 0.5);
            sendRotationSync(player);
            lavaState = 1;
            lavaTimer = 1;
            lavaRetries = 0;
            lavaWalkBackTicks = 0;
            return true;
        }

        if (lavaState == 1) {
            if (lavaTargetPos != null) {
                BlockPos groundPos = lavaTargetPos.below();
                aimAtPos(player, groundPos.getX() + 0.5, groundPos.getY() + 1.0, groundPos.getZ() + 0.5);
            }
            if (lavaTimer > 0) {
                sendRotationSync(player);
                lavaTimer--;
                return true;
            }
            sendRotationSync(player);
            if (player.getMainHandItem().is(Items.LAVA_BUCKET)) {
                client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                swingMainHand(player);
                PixClientTeam.broadcastAction(player, "LAVA", lavaTargetPos);
            }
            // Exakte Zielposition merken & sofort zurueck aufs Schwert waehrend Gegner brennt
            lavaPlacedPos = lavaTargetPos;
            if (lavaPrevSlot >= 0) {
                switchHotbarSlot(player, lavaPrevSlot);
            }
            lavaState = 2;
            lavaTimer = 14;
            lavaRetries = 0;
            lavaWalkBackTicks = 0;
            return false;
        }

        if (lavaState == 2) {
            // Nach 1-2 Ticks echte Server-Position der gesetzten Lava-Quelle bestaetigen & merken
            if (lavaPlacedPos != null) {
                BlockPos confirmed = confirmLavaSourceNear(client, lavaPlacedPos);
                if (confirmed != null) {
                    lavaPlacedPos = confirmed;
                }
            }
            if (lavaTimer > 0) {
                lavaTimer--;
                return false;
            }
            lavaState = 3;
            lavaTimer = 1; // 1 Tick Rotation-Sync vor dem ersten Aufsammeln
            lavaRetries = 0;
            lavaWalkBackTicks = 0;
        }

        if (lavaState == 3) {
            // Wenn Lavaeimer schon wieder voll ist -> fertig!
            if (findLavaBucketInHotbar(player) >= 0) {
                finishLava(player, 65);
                return false;
            }
            int emptySlot = findEmptyBucketInHotbar(player);
            if (emptySlot < 0 || lavaRetries >= 5 || lavaWalkBackTicks >= 35) {
                finishLava(player, 65);
                return false;
            }

            // Zuerst an der exakt gemerkten Position pruefen, sonst naechste Quelle suchen
            BlockPos src = confirmLavaSourceNear(client, lavaPlacedPos);
            if (src == null) {
                src = findNearestFluidSource(client, player, Blocks.LAVA, lavaPlacedPos, 5.0);
            }
            if (src == null) {
                finishLava(player, 40);
                return false;
            }
            lavaPlacedPos = src;

            double dx = (src.getX() + 0.5) - player.getX();
            double dy = (src.getY() + 0.45) - player.getEyeY();
            double dz = (src.getZ() + 0.5) - player.getZ();
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);

            // Falls der Bot im Kampf etwas zu weit weggestraft ist -> kurz zur gemerkten Lava zuruecklaufen!
            if (dist > 4.2) {
                if (dist > 9.0 || !fullSelfFightingEnabled) {
                    finishLava(player, 45);
                    return false;
                }
                aimAtPos(player, src.getX() + 0.5, src.getY() + 0.45, src.getZ() + 0.5);
                fsfControlsHeld = true;
                client.options.keyUp.setDown(true);
                client.options.keyDown.setDown(false);
                client.options.keyLeft.setDown(false);
                client.options.keyRight.setDown(false);
                client.options.keyJump.setDown(player.horizontalCollision && player.onGround());
                lavaWalkBackTicks++;
                lavaTimer = 1;
                return true;
            }

            // In Reichweite: kurz stillstehen, leeren Eimer waehlen, exakt auf gemerkte Lava zielen & aufsammeln
            if (fsfControlsHeld) {
                releaseFsfControls(client);
            }
            switchHotbarSlot(player, emptySlot);
            aimAtPos(player, src.getX() + 0.5, src.getY() + 0.45, src.getZ() + 0.5);

            if (lavaTimer > 0) {
                sendRotationSync(player);
                lavaTimer--;
                return true;
            }

            sendRotationSync(player);
            if (player.getMainHandItem().is(Items.BUCKET)) {
                client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                swingMainHand(player);
            }
            lavaRetries++;
            lavaTimer = 2; // 2 Ticks warten & pruefen ob Lavaeimer wieder voll ist
            return true;
        }
        return false;
    }

    private static int findEmptyBucketInHotbar(LocalPlayer player) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(Items.BUCKET)) {
                return i;
            }
        }
        return -1;
    }

    // =====================================================
    // FULL SELF FIGHTING (ULTRA PASS / 10 MIN/TAG PREMIUM)
    // Steuert Spieler selbst: PvP-Movement, Strafing, W-Tap,
    // Crits, Auto-Water, Auto-Lava & Auto-ShieldBreak!
    // =====================================================
    // =====================================================
    // AUTO-HEAL (WAEHLT IMMER DAS STAERKSTE HEAL-ITEM IN DER HOTBAR)
    // =====================================================
    public static void toggleAutoHeal() {
        autoHealEnabled = !autoHealEnabled;
        if (!autoHealEnabled) {
            Minecraft client = Minecraft.getInstance();
            stopAutoHeal(client, client.player);
        }
    }

    private static int getHealItemScore(ItemStack stack, boolean hungry) {
        if (stack == null || stack.isEmpty()) return 0;
        if (stack.is(Items.ENCHANTED_GOLDEN_APPLE)) return 100;
        if (stack.is(Items.SPLASH_POTION)) {
            String n = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
            if (n.contains("heal") || n.contains("heil")) return 94;
            if (n.contains("regen")) return 86;
            return 0;
        }
        if (stack.is(Items.GOLDEN_APPLE)) return 90;
        if (stack.is(Items.POTION)) {
            String n = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
            if (n.contains("heal") || n.contains("heil")) return 82;
            if (n.contains("regen")) return 78;
            return 0;
        }
        if (!hungry) return 0;
        if (stack.is(Items.SUSPICIOUS_STEW) || stack.is(Items.RABBIT_STEW)
            || stack.is(Items.MUSHROOM_STEW) || stack.is(Items.BEETROOT_SOUP)) return 70;
        if (stack.is(Items.GOLDEN_CARROT)) return 65;
        if (stack.is(Items.COOKED_BEEF) || stack.is(Items.COOKED_PORKCHOP)) return 62;
        if (stack.is(Items.COOKED_MUTTON) || stack.is(Items.COOKED_SALMON)) return 56;
        if (stack.is(Items.COOKED_CHICKEN) || stack.is(Items.COOKED_COD)
            || stack.is(Items.BAKED_POTATO) || stack.is(Items.BREAD)) return 50;
        if (stack.is(Items.COOKED_RABBIT) || stack.is(Items.PUMPKIN_PIE) || stack.is(Items.HONEY_BOTTLE)) return 44;
        if (stack.is(Items.APPLE) || stack.is(Items.CARROT) || stack.is(Items.MELON_SLICE)
            || stack.is(Items.SWEET_BERRIES) || stack.is(Items.GLOW_BERRIES)
            || stack.is(Items.COOKIE) || stack.is(Items.DRIED_KELP)) return 32;
        return 0;
    }

    private static int findBestHealSlot(LocalPlayer player) {
        boolean hungry = player.getFoodData().getFoodLevel() < 20;
        int bestSlot = -1;
        int bestScore = 0;
        for (int i = 0; i < 9; i++) {
            int score = getHealItemScore(player.getInventory().getItem(i), hungry);
            if (score > bestScore) {
                bestScore = score;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    private static void stopAutoHeal(Minecraft client, LocalPlayer player) {
        if (healHoldingUse && client != null && client.options != null) {
            client.options.keyUse.setDown(false);
        }
        healHoldingUse = false;
        if (healPrevSlot >= 0 && player != null) {
            switchHotbarSlot(player, healPrevSlot);
        }
        healState = 0;
        healTicks = 0;
        healPrevSlot = -1;
        healTargetSlot = -1;
        healStartCount = 0;
    }

    private static boolean handleAutoHeal(Minecraft client, LocalPlayer player) {
        if (client.gameMode == null) return false;

        if (healCooldown > 0) {
            healCooldown--;
        }

        if (healState == 1) {
            healTicks++;
            ItemStack cur = healTargetSlot >= 0 ? player.getInventory().getItem(healTargetSlot) : ItemStack.EMPTY;
            boolean consumed = cur.isEmpty() || cur.getCount() < healStartCount;
            if (consumed || healTicks >= 42 || (player.getHealth() >= 19.0f && healTicks >= 10)) {
                stopAutoHeal(client, player);
                healCooldown = 16;
                return false;
            }
            if (player.getInventory().getSelectedSlot() != healTargetSlot) {
                switchHotbarSlot(player, healTargetSlot);
            }
            client.options.keyUse.setDown(true);
            healHoldingUse = true;
            return true;
        }

        if (healCooldown > 0) return false;
        if (player.getHealth() > 13.0f) return false;

        int bestSlot = findBestHealSlot(player);
        if (bestSlot < 0) return false;

        ItemStack bestStack = player.getInventory().getItem(bestSlot);
        if (bestStack.is(Items.SPLASH_POTION)) {
            int prev = player.getInventory().getSelectedSlot();
            float prevPitch = player.getXRot();
            switchHotbarSlot(player, bestSlot);
            player.setXRot(88.0f);
            client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
            swingMainHand(player);
            player.setXRot(prevPitch);
            switchHotbarSlot(player, prev);
            healCooldown = 18;
            return true;
        }

        healPrevSlot = player.getInventory().getSelectedSlot();
        healTargetSlot = bestSlot;
        healStartCount = bestStack.getCount();
        healState = 1;
        healTicks = 0;
        switchHotbarSlot(player, bestSlot);
        client.options.keyUse.setDown(true);
        healHoldingUse = true;
        return true;
    }

    // =====================================================
    // ANTI-COBWEB (ERKENNT SPINNWEBEN & BEFREIT SICH AUTOMATISCH)
    // =====================================================
    private static int findShearsInHotbar(LocalPlayer player) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(Items.SHEARS)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isCobwebAhead(Minecraft client, LocalPlayer player) {
        if (client.level == null) return false;
        float yawRad = (float) Math.toRadians(player.getYRot());
        double fx = player.getX() - Math.sin(yawRad) * 1.15;
        double fz = player.getZ() + Math.cos(yawRad) * 1.15;
        BlockPos frontFeet = BlockPos.containing(fx, player.getY(), fz);
        return client.level.getBlockState(frontFeet).getBlock() == Blocks.COBWEB
            || client.level.getBlockState(frontFeet.above()).getBlock() == Blocks.COBWEB;
    }

    private static void finishCobwebWater(LocalPlayer player) {
        if (cobwebPrevSlot >= 0 && player != null) {
            switchHotbarSlot(player, cobwebPrevSlot);
        }
        cobwebWaterState = 0;
        cobwebWaterTimer = 0;
        cobwebRetries = 0;
        cobwebPrevSlot = -1;
        cobwebWaterPos = null;
    }

    private static boolean handleAntiCobweb(Minecraft client, LocalPlayer player) {
        if (client.level == null || client.gameMode == null) return false;

        if (cobwebWaterState == 1) {
            if (cobwebWaterTimer > 0) {
                cobwebWaterTimer--;
                return true;
            }
            cobwebWaterState = 2;
            cobwebWaterTimer = 0;
            cobwebRetries = 0;
        }

        if (cobwebWaterState == 2) {
            int emptySlot = findEmptyBucketInHotbar(player);
            if (emptySlot < 0 || cobwebRetries >= 4) {
                finishCobwebWater(player);
                return false;
            }
            BlockPos src = findNearestFluidSource(client, player, Blocks.WATER, cobwebWaterPos, 4.5);
            if (src == null) {
                finishCobwebWater(player);
                return false;
            }
            cobwebWaterPos = src;
            switchHotbarSlot(player, emptySlot);
            aimAtPos(player, src.getX() + 0.5, src.getY() + 0.45, src.getZ() + 0.5);

            if (cobwebWaterTimer > 0) {
                sendRotationSync(player);
                cobwebWaterTimer--;
                return true;
            }

            sendRotationSync(player);
            if (player.getMainHandItem().is(Items.BUCKET)) {
                client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                swingMainHand(player);
            }
            cobwebRetries++;
            cobwebWaterTimer = 2;
            return true;
        }

        BlockPos feetPos = player.blockPosition();
        BlockPos headPos = feetPos.above();
        BlockPos webPos = null;
        if (client.level.getBlockState(feetPos).getBlock() == Blocks.COBWEB) {
            webPos = feetPos;
        } else if (client.level.getBlockState(headPos).getBlock() == Blocks.COBWEB) {
            webPos = headPos;
        }
        if (webPos == null) return false;

        // 1. Beste Methode: Wassereimer spuelt Cobweb sofort weg!
        int waterSlot = findWaterBucketInHotbar(player);
        if (waterSlot >= 0) {
            cobwebPrevSlot = player.getInventory().getSelectedSlot();
            cobwebWaterPos = webPos;
            switchHotbarSlot(player, waterSlot);
            aimAtPos(player, webPos.getX() + 0.5, webPos.getY() + 0.2, webPos.getZ() + 0.5);
            sendRotationSync(player);
            client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
            swingMainHand(player);
            cobwebWaterState = 1;
            cobwebWaterTimer = 4;
            cobwebRetries = 0;
            return true;
        }

        // 2. Fallback: Mit Schere oder Schwert Cobweb sofort zerschlagen & herausspringen
        int toolSlot = findShearsInHotbar(player);
        if (toolSlot < 0) toolSlot = findSwordInHotbar(player);
        if (toolSlot >= 0 && player.getInventory().getSelectedSlot() != toolSlot) {
            switchHotbarSlot(player, toolSlot);
        }
        aimAtPos(player, webPos.getX() + 0.5, webPos.getY() + 0.5, webPos.getZ() + 0.5);
        client.gameMode.continueDestroyBlock(webPos, Direction.UP);
        swingMainHand(player);
        client.options.keyJump.setDown(true);
        return true;
    }

    private static int findCobwebInHotbar(LocalPlayer player) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(Items.COBWEB)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isSolidSupportBlock(Minecraft client, BlockPos pos) {
        if (client.level == null || pos == null) return false;
        BlockState st = client.level.getBlockState(pos);
        return !client.level.isEmptyBlock(pos) && st.getFluidState().isEmpty() && st.getBlock() != Blocks.COBWEB;
    }

    private static BlockPos findCobwebSupportPos(Minecraft client, LocalPlayer player, LivingEntity target) {
        if (client.level == null || target == null) return null;
        // Wenn Ziel bereits in einem Spinnweben steckt, keins verschwenden
        BlockPos curPos = target.blockPosition();
        if (client.level.getBlockState(curPos).getBlock() == Blocks.COBWEB
            || client.level.getBlockState(curPos.above()).getBlock() == Blocks.COBWEB) {
            return null;
        }

        // Leichte Bewegungsvorhersage (ca. 3 Ticks voraus), Fallback auf aktuelle Position
        Vec3 vel = target.getDeltaMovement();
        BlockPos predPos = BlockPos.containing(target.getX() + vel.x * 3.0, target.getY(), target.getZ() + vel.z * 3.0);
        BlockPos[] candidates = predPos.equals(curPos) ? new BlockPos[]{curPos} : new BlockPos[]{predPos, curPos};

        BlockPos playerPos = player.blockPosition();
        for (BlockPos c : candidates) {
            BlockPos placePos = c;
            BlockPos supportPos = placePos.below();
            // Falls Ziel gerade springt (1 Block ueber Boden): direkt auf den Boden darunter zielen
            if (client.level.isEmptyBlock(supportPos) && isSolidSupportBlock(client, supportPos.below())) {
                placePos = supportPos;
                supportPos = placePos.below();
            }
            if (placePos.equals(playerPos) || placePos.equals(playerPos.above())) continue;
            if (!client.level.isEmptyBlock(placePos)) continue;
            if (!isSolidSupportBlock(client, supportPos)) continue;

            double dx = (supportPos.getX() + 0.5) - player.getX();
            double dy = (supportPos.getY() + 1.0) - player.getEyeY();
            double dz = (supportPos.getZ() + 0.5) - player.getZ();
            double eyeDist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (eyeDist >= 1.7 && eyeDist <= 4.35) {
                return supportPos;
            }
        }
        return null;
    }

    private static boolean handleAutoCobwebPlace(Minecraft client, LocalPlayer player, LivingEntity target, boolean stealth) {
        if (cobwebPlaceCooldown > 0) {
            cobwebPlaceCooldown--;
        }
        if (client.gameMode == null || client.level == null) {
            cobwebPlaceState = 0;
            return false;
        }

        // Schritt 2: Slot 1 Tick nach dem Platzieren wieder auf Schwert zurueckstellen
        if (cobwebPlaceState == 2) {
            if (cobwebPlacePrevSlot >= 0) {
                switchHotbarSlot(player, cobwebPlacePrevSlot);
            }
            cobwebPlaceState = 0;
            cobwebPlacePrevSlot = -1;
            cobwebPlaceSupportPos = null;
            cobwebPlaceCooldown = stealth ? 75 : 55;
            return false;
        }

        // Schritt 1: Nach 1 Tick Vorbereitung (Slot + Rotation am Server bestaetigt) sauber platzieren
        if (cobwebPlaceState == 1) {
            int webSlot = findCobwebInHotbar(player);
            if (webSlot < 0 || cobwebPlaceSupportPos == null || !client.level.isEmptyBlock(cobwebPlaceSupportPos.above())) {
                if (cobwebPlacePrevSlot >= 0) switchHotbarSlot(player, cobwebPlacePrevSlot);
                cobwebPlaceState = 0;
                cobwebPlacePrevSlot = -1;
                cobwebPlaceSupportPos = null;
                return false;
            }
            if (player.getInventory().getSelectedSlot() != webSlot) {
                switchHotbarSlot(player, webSlot);
            }
            Vec3 hitVec = new Vec3(
                cobwebPlaceSupportPos.getX() + 0.5,
                cobwebPlaceSupportPos.getY() + 1.0,
                cobwebPlaceSupportPos.getZ() + 0.5
            );
            aimAtPos(player, hitVec.x, hitVec.y, hitVec.z);
            sendRotationSync(player);
            BlockHitResult hit = new BlockHitResult(hitVec, Direction.UP, cobwebPlaceSupportPos, false);
            client.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
            swingMainHand(player);
            PixClientTeam.broadcastAction(player, "WEB", cobwebPlaceSupportPos != null ? cobwebPlaceSupportPos.above() : null);
            cobwebPlaceState = 2;
            return true;
        }

        // Schritt 0: Ziel & Platz pruefen, auf Spinnweben wechseln und 1 Tick vorbereiten
        if (cobwebPlaceCooldown > 0 || target == null) return false;
        int webSlot = findCobwebInHotbar(player);
        if (webSlot < 0) return false;

        double dist = player.distanceTo(target);
        if (dist < 1.85 || dist > 4.4) return false;
        if (stealth && getYawAngleTo(player, target) > 28.0f) return false;

        BlockPos supportPos = findCobwebSupportPos(client, player, target);
        if (supportPos == null) return false;

        cobwebPlacePrevSlot = player.getInventory().getSelectedSlot();
        cobwebPlaceSupportPos = supportPos;
        switchHotbarSlot(player, webSlot);
        aimAtPos(player, supportPos.getX() + 0.5, supportPos.getY() + 1.0, supportPos.getZ() + 0.5);
        sendRotationSync(player);
        cobwebPlaceState = 1;
        return true;
    }

    public static boolean canUseStealthSelfFight() {
        return isUltraUnlocked || isOwnerUnlocked;
    }

    public static boolean isProfiSelfFight() {
        return selfFightMode == 2 && canUseStealthSelfFight();
    }

    public static void cycleSelfFightMode() {
        Minecraft client = Minecraft.getInstance();
        if (selfFightMode == 0) {
            if (!canUseStealthSelfFight()) {
                if (client.player != null) {
                    client.player.sendOverlayMessage(
                        Component.literal("§5[Pix Client] §aUnauffaellig §7& §c§lProfi §csind nur mit §b§lULTRA PASS §cverfuegbar (nicht fuer Premium)!")
                    );
                }
                return;
            }
            selfFightMode = 1;
        } else if (selfFightMode == 1) {
            selfFightMode = canUseStealthSelfFight() ? 2 : 0;
        } else {
            selfFightMode = 0;
        }
    }

    public static String getSelfFightModeLabel() {
        if (selfFightMode == 2 && canUseStealthSelfFight()) {
            return "§c§lProfi";
        }
        if (selfFightMode == 1 && canUseStealthSelfFight()) {
            return "§aUnauff.";
        }
        return "§eNormal";
    }

    public static void toggleFullSelfFighting() {
        Minecraft client = Minecraft.getInstance();
        if (!fullSelfFightingEnabled && !hasUltraAccessNow()) {
            notifyUltraRequired("Full Self Fighting");
            return;
        }
        if (!canUseStealthSelfFight() && selfFightMode != 0) {
            selfFightMode = 0;
        }
        fullSelfFightingEnabled = !fullSelfFightingEnabled;
        if (!fullSelfFightingEnabled) {
            releaseFsfControls(client);
            stopAutoHeal(client, client.player);
            saveUltraTrialState();
            if (client.player != null) {
                client.player.sendOverlayMessage(Component.literal("§5[Pix Client] §7Full Self Fighting §cdeaktiviert."));
            }
        } else {
            // Automatisch ALLE Assistenzsysteme einschalten!
            autoHealEnabled = true;
            autoSprintEnabled = true;
            autoShieldBreak = true;
            if (isPremiumUnlocked) {
                autoExtinguishEnabled = true;
            }
            if (hasUltraAccessNow()) {
                autoLavaEnabled = true;
            }
            fsfStrafeTimer = 0;
            fsfWTapTicks = 0;
            fsfAttackDelay = 0;
            if (client.player != null) {
                String modeName = (selfFightMode == 2 && canUseStealthSelfFight()) ? "§c§lProfi" : ((selfFightMode == 1 && canUseStealthSelfFight()) ? "§aUnauffaellig" : "§eNormal");
                String info = canUseStealthSelfFight() ? "§b[ULTRA]" : "§e[Test: " + getRemainingTrialFormatted() + "]";
                client.player.sendOverlayMessage(
                    Component.literal("§5[Pix Client] §b§lSelf-Fight AN (" + modeName + "§b) " + info + " §7— Alle Assistenten aktiv!")
                );
            }
        }
    }

    public static void releaseFsfControls(Minecraft client) {
        if (client != null && client.options != null) {
            client.options.keyUp.setDown(false);
            client.options.keyDown.setDown(false);
            client.options.keyLeft.setDown(false);
            client.options.keyRight.setDown(false);
            client.options.keyJump.setDown(false);
        }
        if (fsfBlockingShield && client != null && client.options != null && !healHoldingUse) {
            client.options.keyUse.setDown(false);
        }
        fsfBlockingShield = false;
        fsfControlsHeld = false;
        fsfCurrentTarget = null;
        fsfLosGraceTicks = 0;
        resetPathBreaking(client != null ? client.player : null);
    }

    // =====================================================
    // SOFT-BLOCK-ABBAU ZUM ZIEL (BAUM, BLAETTER, HOLZ, ZAUN, ERDE — KEIN STEIN/ERZ!)
    // =====================================================
    private static int findShovelInHotbar(LocalPlayer player) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(ItemTags.SHOVELS)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isBreakablePathBlock(BlockState state) {
        if (state == null || state.isAir() || !state.getFluidState().isEmpty()) return false;
        // Sicherheits-Sperre: Niemals Stein, Bruchstein, Tiefenschiefer, Erze, Ziegel oder Obsidian abbauen!
        if (state.is(BlockTags.MINEABLE_WITH_PICKAXE)) return false;

        if (state.is(BlockTags.LOGS)
            || state.is(BlockTags.LEAVES)
            || state.is(BlockTags.PLANKS)
            || state.is(BlockTags.FENCES)
            || state.is(BlockTags.FENCE_GATES)
            || state.is(BlockTags.WOODEN_DOORS)
            || state.is(BlockTags.WOODEN_TRAPDOORS)
            || state.is(BlockTags.DIRT)
            || state.is(BlockTags.SAND)
            || state.is(BlockTags.WOOL)) {
            return true;
        }
        Block b = state.getBlock();
        return b == Blocks.GRAVEL
            || b == Blocks.SNOW
            || b == Blocks.SNOW_BLOCK
            || b == Blocks.CLAY
            || b == Blocks.BAMBOO
            || b == Blocks.SWEET_BERRY_BUSH
            || b == Blocks.VINE
            || b == Blocks.COBWEB
            || b == Blocks.GLASS
            || b == Blocks.GLASS_PANE
            || b == Blocks.CACTUS
            || b == Blocks.SUGAR_CANE
            || b == Blocks.HAY_BLOCK
            || b == Blocks.MELON
            || b == Blocks.PUMPKIN
            || b == Blocks.CARVED_PUMPKIN;
    }

    private static int findBestToolForPathBlock(LocalPlayer player, BlockState state) {
        if (state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS) || state.is(BlockTags.FENCES)
            || state.is(BlockTags.FENCE_GATES) || state.is(BlockTags.WOODEN_DOORS)
            || state.is(BlockTags.WOODEN_TRAPDOORS) || state.getBlock() == Blocks.MELON
            || state.getBlock() == Blocks.PUMPKIN) {
            int axe = findAxeInHotbar(player);
            if (axe >= 0) return axe;
        }
        if (state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.getBlock() == Blocks.GRAVEL
            || state.getBlock() == Blocks.SNOW || state.getBlock() == Blocks.SNOW_BLOCK
            || state.getBlock() == Blocks.CLAY) {
            int shovel = findShovelInHotbar(player);
            if (shovel >= 0) return shovel;
        }
        if (state.is(BlockTags.LEAVES) || state.is(BlockTags.WOOL) || state.getBlock() == Blocks.COBWEB
            || state.getBlock() == Blocks.VINE) {
            int shears = findShearsInHotbar(player);
            if (shears >= 0) return shears;
            int sword = findSwordInHotbar(player);
            if (sword >= 0) return sword;
        }
        return -1;
    }

    private static void resetPathBreaking(LocalPlayer player) {
        if (pathBreakPrevSlot >= 0 && player != null) {
            switchHotbarSlot(player, pathBreakPrevSlot);
        }
        pathBreakPos = null;
        pathBreakTicks = 0;
        pathBreakPrevSlot = -1;
    }

    private static BlockPos findBlockingSoftBlock(Minecraft client, LocalPlayer player, double goalX, double goalZ) {
        if (client.level == null) return null;
        double dx = goalX - player.getX();
        double dz = goalZ - player.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);
        if (horiz < 0.4) return null;
        double ux = dx / horiz;
        double uz = dz / horiz;

        BlockPos pFeet = player.blockPosition();
        // Pruefe Bloecke 0.9m und 1.55m vor dem Spieler in Richtung Ziel (Kopfhoehe zuerst, dann Fusshoehe)
        double[] steps = {0.92, 1.55};
        for (double s : steps) {
            BlockPos frontFeet = BlockPos.containing(player.getX() + ux * s, player.getY() + 0.2, player.getZ() + uz * s);
            if (frontFeet.equals(pFeet)) continue;
            BlockPos frontHead = frontFeet.above();
            BlockState headSt = client.level.getBlockState(frontHead);
            BlockState feetSt = client.level.getBlockState(frontFeet);

            // Wenn auf Kopfhoehe ein weicher Block (z. B. Baumstamm/Blaetter) den Weg blockiert -> abbauen
            if (isBreakablePathBlock(headSt)) {
                return frontHead;
            }
            // Auf Fusshoehe nur abbauen, wenn wir nicht einfach darueber springen koennen (also darueber auch zu ist) oder direkt kollidieren
            if (isBreakablePathBlock(feetSt)) {
                boolean aboveBlocked = !client.level.isEmptyBlock(frontHead) || !client.level.isEmptyBlock(pFeet.above(2));
                if (aboveBlocked || player.horizontalCollision || feetSt.is(BlockTags.FENCES) || feetSt.is(BlockTags.LOGS)) {
                    return frontFeet;
                }
            }
        }
        return null;
    }

    private static boolean handlePathBlockBreaking(Minecraft client, LocalPlayer player, double goalX, double goalZ, double goalDist) {
        if (client.level == null || client.gameMode == null) return false;
        if (pathBreakSkipCooldown > 0) {
            pathBreakSkipCooldown--;
            return false;
        }

        // Im direkten Nahkampf (<= 3.1m) hat PvP Vorrang
        if (goalDist <= 3.1) {
            if (pathBreakPos != null) resetPathBreaking(player);
            return false;
        }

        if (pathBreakPos != null) {
            BlockState curSt = client.level.getBlockState(pathBreakPos);
            double bDist = Math.sqrt(player.distanceToSqr(pathBreakPos.getX() + 0.5, pathBreakPos.getY() + 0.5, pathBreakPos.getZ() + 0.5));
            if (curSt.isAir() || !isBreakablePathBlock(curSt) || bDist > 4.2 || pathBreakTicks >= 55) {
                if (pathBreakTicks >= 55) {
                    pathBreakSkipCooldown = 25; // Geschuetzter Block -> kurz ueberspringen & umlaufen
                }
                resetPathBreaking(player);
                return false;
            }
        } else {
            BlockPos candidate = findBlockingSoftBlock(client, player, goalX, goalZ);
            if (candidate == null) return false;
            pathBreakPos = candidate;
            pathBreakTicks = 0;
            pathBreakPrevSlot = player.getInventory().getSelectedSlot();
        }

        BlockState st = client.level.getBlockState(pathBreakPos);
        int toolSlot = findBestToolForPathBlock(player, st);
        if (toolSlot >= 0 && player.getInventory().getSelectedSlot() != toolSlot) {
            switchHotbarSlot(player, toolSlot);
        }

        aimAtPos(player, pathBreakPos.getX() + 0.5, pathBreakPos.getY() + 0.5, pathBreakPos.getZ() + 0.5);
        sendRotationSync(player);
        Direction face = Direction.getApproximateNearest(
            player.getX() - (pathBreakPos.getX() + 0.5),
            player.getEyeY() - (pathBreakPos.getY() + 0.5),
            player.getZ() - (pathBreakPos.getZ() + 0.5)
        );
        client.gameMode.continueDestroyBlock(pathBreakPos, face);
        swingMainHand(player);
        pathBreakTicks++;

        // Leicht vorwaerts gedrueckt halten, damit man sofort durch die geschlagene Luecke laeuft
        fsfControlsHeld = true;
        client.options.keyUp.setDown(true);
        client.options.keyDown.setDown(false);
        client.options.keyLeft.setDown(false);
        client.options.keyRight.setDown(false);
        client.options.keyJump.setDown(false);
        return true;
    }

    private static boolean isLavaAhead(Minecraft client, LocalPlayer player) {
        if (client.level == null) return false;
        float yawRad = (float) Math.toRadians(player.getYRot());
        double fx = player.getX() - Math.sin(yawRad) * 1.25;
        double fz = player.getZ() + Math.cos(yawRad) * 1.25;
        BlockPos front = BlockPos.containing(fx, player.getY(), fz);
        return client.level.getBlockState(front).getBlock() == Blocks.LAVA
            || client.level.getBlockState(front.below()).getBlock() == Blocks.LAVA;
    }

    private static double getHitboxDistance(LocalPlayer player, LivingEntity target) {
        AABB box = target.getBoundingBox();
        double eyeX = player.getX();
        double eyeY = player.getEyeY();
        double eyeZ = player.getZ();
        double cx = Mth.clamp(eyeX, box.minX, box.maxX);
        double cy = Mth.clamp(eyeY, box.minY, box.maxY);
        double cz = Mth.clamp(eyeZ, box.minZ, box.maxZ);
        double dx = cx - eyeX;
        double dy = cy - eyeY;
        double dz = cz - eyeZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static void aimPredictiveAt(LocalPlayer player, LivingEntity target, float smooth, float jitter, double leadTicks) {
        AABB box = target.getBoundingBox();
        Vec3 vel = target.getDeltaMovement();
        // Punkt exakt innerhalb der Hitbox anvisieren (kein Vorbeizielen bei engen Trades)
        double tx = Mth.clamp(player.getX(), box.minX + 0.08, box.maxX - 0.08);
        double tz = Mth.clamp(player.getZ(), box.minZ + 0.08, box.maxZ - 0.08);
        double centerX = (box.minX + box.maxX) * 0.5;
        double centerZ = (box.minZ + box.maxZ) * 0.5;
        tx = Mth.lerp(0.65, tx, centerX) + vel.x * leadTicks;
        tz = Mth.lerp(0.65, tz, centerZ) + vel.z * leadTicks;
        double ty = Mth.clamp(player.getEyeY() - 0.15, box.minY + target.getBbHeight() * 0.45, box.maxY - 0.12);

        double dx = tx - player.getX();
        double dy = ty - player.getEyeY();
        double dz = tz - player.getZ();
        double horizDist = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float targetPitch = (float) -Math.toDegrees(Math.atan2(dy, horizDist));

        if (jitter > 0.0f) {
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            targetYaw += (float) ((rng.nextDouble() - 0.5) * jitter * 2.0);
            targetPitch += (float) ((rng.nextDouble() - 0.5) * jitter * 1.4);
        }

        float yawDiff = Mth.wrapDegrees(targetYaw - player.getYRot());
        float pitchDiff = targetPitch - player.getXRot();

        // Unauffaellig: fluessige, schnelle menschliche Drehung (34 Grad/Tick) statt traegem Nachziehen
        float maxStep = (selfFightMode == 1 && canUseStealthSelfFight()) ? 34.0f : 90.0f;
        float yawStep = Mth.clamp(yawDiff * smooth, -maxStep, maxStep);
        float pitchStep = Mth.clamp(pitchDiff * smooth, -maxStep, maxStep);

        player.setYRot(player.getYRot() + yawStep);
        player.setXRot(Mth.clamp(player.getXRot() + pitchStep, -90.0f, 90.0f));
    }

    private static void setFsfShieldBlock(Minecraft client, boolean block) {
        if (block) {
            if (!healHoldingUse) {
                client.options.keyUse.setDown(true);
                fsfBlockingShield = true;
            }
        } else if (fsfBlockingShield) {
            if (!healHoldingUse) {
                client.options.keyUse.setDown(false);
            }
            fsfBlockingShield = false;
        }
    }

    private static boolean isTargetFacingUs(LocalPlayer player, LivingEntity target) {
        double dx = player.getX() - target.getX();
        double dz = player.getZ() - target.getZ();
        float yawToUs = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        return Math.abs(Mth.wrapDegrees(yawToUs - target.getYRot())) <= 48.0f;
    }

    private static boolean isTargetRetreating(LocalPlayer player, LivingEntity target) {
        double dx = target.getX() - player.getX();
        double dz = target.getZ() - player.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);
        if (horiz < 0.25) return false;
        Vec3 tVel = target.getDeltaMovement();
        // Positives Skalarprodukt = Gegner bewegt sich aktiv von uns weg
        double awaySpeed = (tVel.x * (dx / horiz)) + (tVel.z * (dz / horiz));
        return awaySpeed > 0.06;
    }

    private static void handleFullSelfFighting(Minecraft client, LocalPlayer player) {
        if (client.gui.screen() != null) {
            releaseFsfControls(client);
            if (healHoldingUse) stopAutoHeal(client, player);
            return;
        }

        boolean stealth = (selfFightMode == 1 && canUseStealthSelfFight());
        boolean profi = (selfFightMode == 2 && canUseStealthSelfFight());

        // 1. Integriertes Auto-Water (Feuer loeschen + MLG-Schutz inkl. automatischem Aufsammeln)
        if (player.isOnFire() || extinguishState != 0) {
            setFsfShieldBlock(client, false);
            handleAutoExtinguish(client, player);
            if (extinguishState != 0) {
                releaseFsfControls(client);
                return;
            }
        } else if (!flyNoFall && player.fallDistance > 3.5f && findWaterBucketInHotbar(player) >= 0) {
            int wSlot = findWaterBucketInHotbar(player);
            if (wSlot >= 0) {
                setFsfShieldBlock(client, false);
                extinguishPrevSlot = player.getInventory().getSelectedSlot();
                extinguishPrevPitch = player.getXRot();
                switchHotbarSlot(player, wSlot);
                player.setXRot(90.0f);
                sendRotationSync(player);
                if (client.gameMode != null) {
                    client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                    swingMainHand(player);
                }
                extinguishWaterPos = player.blockPosition();
                extinguishState = 2;
                extinguishTimer = 4;
                extinguishRetries = 0;
                releaseFsfControls(client);
                return;
            }
        }

        // 2. Integriertes Anti-Cobweb (sofort aus Spinnweben befreien + Wasser wieder aufsammeln)
        if (handleAntiCobweb(client, player)) {
            setFsfShieldBlock(client, false);
            if (cobwebWaterState != 0) {
                releaseFsfControls(client);
            }
            return;
        }

        // 3. Laufendes Lava-Aufsammeln & Cobweb-Platzieren IMMER sauber zu Ende fuehren
        if (lavaState == 1 || lavaState == 3) {
            setFsfShieldBlock(client, false);
            if (handleAutoLava(client, player, null)) {
                if (lavaState == 1) releaseFsfControls(client);
                return;
            }
        }
        if (cobwebPlaceState != 0) {
            setFsfShieldBlock(client, false);
            if (handleAutoCobwebPlace(client, player, null, stealth)) {
                return;
            }
        }

        // 4. Integriertes Auto-Heal (nimmt automatisch staerkstes Heal-Item in der Hotbar)
        boolean healingNow = handleAutoHeal(client, player);
        if (healingNow) {
            fsfBlockingShield = false;
        }

        // 5. Ziel suchen nach Full-Self-Fighting-Zielmodus (0=Alle, 1=Spieler, 2=Mobs, 3=Chat [/hunt & /team hunt])
        double searchRange = (selfFightTargetMode == 3) ? (stealth ? 28.0 : 48.0) : (stealth ? 14.0 : (profi ? 22.0 : 18.0));
        LivingEntity prevTarget = fsfCurrentTarget;
        LivingEntity target = findSelfFightTarget(client, player, searchRange, stealth && selfFightTargetMode != 3);

        // Unauffaellig LOS-Toleranz (1s): verhindert Stottern/Stehenbleiben, wenn Gegner kurz hinter einem Baum/Gras ist
        if (target == null && stealth && prevTarget != null && prevTarget.isAlive()
            && player.distanceTo(prevTarget) <= searchRange && fsfLosGraceTicks > 0) {
            target = prevTarget;
            fsfLosGraceTicks--;
        } else if (target != null) {
            fsfLosGraceTicks = 20;
        }

        fsfCurrentTarget = target;
        if (target == null) {
            if (lavaState == 2) {
                handleAutoLava(client, player, null);
            }
            // Team-Spotter: Wenn ein Teammitglied das Jagdziel sieht, direkt zu den geteilten Koordinaten laufen (inkl. Baum/Blaetter abbauen)!
            Vec3 spotted = (selfFightTargetMode == 3) ? PixClientTeam.getSharedTargetPos() : null;
            if (spotted != null) {
                double sDist = Math.sqrt(player.distanceToSqr(spotted.x, spotted.y, spotted.z));
                if (sDist > 2.5 && sDist < 96.0) {
                    setFsfShieldBlock(client, false);
                    if (handlePathBlockBreaking(client, player, spotted.x, spotted.z, sDist)) {
                        return;
                    }
                    aimAtPos(player, spotted.x, spotted.y + 1.0, spotted.z);
                    fsfControlsHeld = true;
                    client.options.keyUp.setDown(true);
                    client.options.keyDown.setDown(false);
                    client.options.keyLeft.setDown(false);
                    client.options.keyRight.setDown(false);
                    client.options.keyJump.setDown((player.horizontalCollision && player.onGround()) || player.isInWater());
                    player.setSprinting(true);
                    return;
                }
            }
            releaseFsfControls(client);
            return;
        }

        String selfName = player.getName().getString();
        boolean teamCoord = PixClientTeam.isCoordinatedActive();
        boolean iAmLavaTrapper = PixClientTeam.isAssignedLavaTrapper(selfName);
        boolean iAmWebTrapper = PixClientTeam.isAssignedWebTrapper(selfName);
        boolean iAmBreaker = PixClientTeam.isAssignedBreaker(selfName);
        boolean allyHealing = teamCoord && PixClientTeam.isAnyAllyHealing(selfName);
        boolean shieldBurst = teamCoord && PixClientTeam.isShieldBurstActive();

        // Waehrend des Essens/Heilens defensiv Abstand halten & strafen, aber nicht angreifen
        if (healingNow) {
            if (pathBreakPos != null) resetPathBreaking(player);
            aimHumanizedAt(player, target, stealth ? 0.34f : 0.50f, stealth ? 0.50f : 0.20f);
            fsfControlsHeld = true;
            client.options.keyUp.setDown(false);
            client.options.keyDown.setDown(player.distanceTo(target) < 5.5);
            client.options.keyLeft.setDown(fsfStrafeDir < 0);
            client.options.keyRight.setDown(fsfStrafeDir > 0);
            client.options.keyJump.setDown(player.horizontalCollision && player.onGround());
            return;
        }

        double dist = player.distanceTo(target);
        double boxDist = getHitboxDistance(player, target);

        // 5b. Weg-Freiraeumen: Wenn weiche Bloecke (Baum, Blaetter, Zaun, Erde — KEIN Stein!) den Weg blockieren -> abbauen
        if (boxDist > 3.05 && lavaState == 0 && cobwebPlaceState == 0) {
            setFsfShieldBlock(client, false);
            if (handlePathBlockBreaking(client, player, target.getX(), target.getZ(), boxDist)) {
                return;
            }
        } else if (pathBreakPos != null) {
            resetPathBreaking(player);
        }

        // 6. Integriertes Auto-Lava (im Multi-Person-Team nur der zugewiesene LAVA-TRAPPER)
        if (lavaState != 0 || (iAmLavaTrapper && (!stealth || getYawAngleTo(player, target) <= 28.0f))) {
            if (handleAutoLava(client, player, target)) {
                setFsfShieldBlock(client, false);
                if (lavaState == 1) releaseFsfControls(client);
                return;
            }
        }

        // 6b. Integriertes Auto-Cobweb-Platzieren (im 3+-Team eigener WEB-TRAPPER, getrennt von Lava!)
        if (lavaState == 0 && iAmWebTrapper && handleAutoCobwebPlace(client, player, target, stealth)) {
            setFsfShieldBlock(client, false);
            return;
        }

        // 6c. Praezises Hitbox-Aiming fuer ALLE 3 Modi (Normal, Unauffaellig & Profi — kein Vorbeizielen!)
        float aimSmooth = profi ? 0.90f : (stealth ? 0.50f : 0.78f);
        float aimJitter = profi ? 0.06f : (stealth ? 0.42f : 0.12f);
        double leadTicks = profi ? (boxDist > 3.0 ? 0.85 : 0.30) : (stealth ? (boxDist > 3.0 ? 0.60 : 0.20) : (boxDist > 3.0 ? 0.75 : 0.25));
        aimPredictiveAt(player, target, aimSmooth, aimJitter, leadTicks);

        float yawErr = getYawAngleTo(player, target);
        fsfControlsHeld = true;

        // 7. Dynamisches PvP-Movement — Bogenlauf in ALLEN 3 Modi komplett behoben!
        if (player.hurtTime >= 8 && boxDist < 2.00) {
            fsfStrafeDir = (fsfStrafeDir == 0) ? (ThreadLocalRandom.current().nextBoolean() ? 1 : -1) : -fsfStrafeDir;
            fsfSTapTicks = profi ? 2 : 1;
        }

        BlockPos allyTrap = PixClientTeam.getActiveAllyTrapPos();
        boolean nearAllyTrap = allyTrap != null && player.distanceToSqr(allyTrap.getX() + 0.5, allyTrap.getY() + 0.5, allyTrap.getZ() + 0.5) < 6.25;
        double trapBuffer = (nearAllyTrap || (allyTrap == null && PixClientTeam.shouldAvoidAllyTrap())) ? 0.70 : 0.0;
        double peelAdjust = (allyHealing || shieldBurst) ? -0.20 : 0.0;

        // Enger Hitbox-Sweetspot fuer alle 3 Modi -> Gegner gleitet nie aus der Reichweite!
        double idealFar = (profi ? 2.60 : (stealth ? 2.50 : 2.55)) + trapBuffer + peelAdjust;
        double idealNear = (profi ? 1.75 : (stealth ? 1.80 : 1.75)) + trapBuffer;

        boolean webAhead = isCobwebAhead(client, player);
        boolean lavaAhead = isLavaAhead(client, player);
        boolean targetRetreating = isTargetRetreating(player, target);
        boolean targetInWeb = client.level != null && (
            client.level.getBlockState(target.blockPosition()).getBlock() == Blocks.COBWEB
            || client.level.getBlockState(target.blockPosition().above()).getBlock() == Blocks.COBWEB
        );

        if (teamCoord && dist <= 7.5 && !webAhead && !lavaAhead) {
            // 360-Grad Einkreisung fuer 2, 3, 4, 5+ Teammitglieder!
            Vec3 desired = PixClientTeam.getDesiredSurroundPos(selfName, target, (idealNear + idealFar) * 0.5);
            if (desired != null) {
                double toDx = desired.x - player.getX();
                double toDz = desired.z - player.getZ();
                double toDist = Math.sqrt(toDx * toDx + toDz * toDz);
                if (toDist > 0.45) {
                    float moveYaw = (float) (Math.toDegrees(Math.atan2(toDz, toDx)) - 90.0);
                    float rel = Mth.wrapDegrees(moveYaw - player.getYRot());
                    client.options.keyUp.setDown(Math.abs(rel) < 105.0f && fsfWTapTicks <= 0);
                    client.options.keyDown.setDown(Math.abs(rel) > 125.0f || fsfSTapTicks > 0);
                    client.options.keyLeft.setDown(rel < -18.0f);
                    client.options.keyRight.setDown(rel > 18.0f);
                    player.setSprinting(Math.abs(rel) < 70.0f && fsfWTapTicks <= 0);
                } else {
                    fsfStrafeDir = PixClientTeam.getCoordinatedStrafeDir(selfName);
                    client.options.keyUp.setDown(boxDist > idealFar && fsfWTapTicks <= 0);
                    client.options.keyDown.setDown(boxDist < idealNear || fsfSTapTicks > 0);
                    client.options.keyLeft.setDown(fsfStrafeDir < 0);
                    client.options.keyRight.setDown(fsfStrafeDir > 0);
                    player.setSprinting(boxDist > idealNear && fsfWTapTicks <= 0);
                }
                if (fsfWTapTicks > 0) fsfWTapTicks--;
                if (fsfSTapTicks > 0) fsfSTapTicks--;
            }
        } else {
            // 1v1 SINGLE FIGHT MOVEMENT (ALLE 3 MODI: Normal, Unauffaellig & Profi):
            // 1. Bei Abstand > 2.60m oder fliehendem Gegner -> 100% GERADEAUS sprinten (KEIN Bogen!)
            // 2. Seitwaerts-Strafing NUR wenn man wirklich nah dran ist & sauber auf das Ziel schaut!
            fsfStrafeTimer--;
            if (fsfStrafeTimer <= 0) {
                if (profi) {
                    // Profi: scharfe Counter-Strafes gegen die seitliche Gegnerbewegung (5-10 Ticks)
                    Vec3 tVel = target.getDeltaMovement();
                    double yawRad = Math.toRadians(player.getYRot());
                    double rightX = -Math.cos(yawRad);
                    double rightZ = -Math.sin(yawRad);
                    double lateral = tVel.x * rightX + tVel.z * rightZ;
                    if (Math.abs(lateral) > 0.04) {
                        fsfStrafeDir = lateral > 0 ? -1 : 1;
                    } else {
                        int roll = ThreadLocalRandom.current().nextInt(5);
                        fsfStrafeDir = (roll == 0) ? 0 : (roll <= 2 ? -1 : 1);
                    }
                    fsfStrafeTimer = ThreadLocalRandom.current().nextInt(5, 11);
                } else if (stealth) {
                    // Unauffaellig: natuerliche Mischung aus geradem Druck (50%) & kurzen seitlichen Ausweichschritten
                    int roll = ThreadLocalRandom.current().nextInt(4);
                    fsfStrafeDir = (roll < 2) ? 0 : (roll == 2 ? -1 : 1);
                    fsfStrafeTimer = ThreadLocalRandom.current().nextInt(8, 16);
                } else {
                    // Normal: direkter Druck + saubere kurze Strafes ohne weite Boegen
                    int roll = ThreadLocalRandom.current().nextInt(4);
                    fsfStrafeDir = (roll == 0) ? 0 : (roll <= 2 ? -1 : 1);
                    fsfStrafeTimer = ThreadLocalRandom.current().nextInt(6, 13);
                }
            }

            if (lavaAhead || webAhead) {
                int dodgeDir = fsfStrafeDir != 0 ? fsfStrafeDir : 1;
                client.options.keyUp.setDown(!lavaAhead);
                client.options.keyDown.setDown(lavaAhead && boxDist < 3.2);
                client.options.keyLeft.setDown(dodgeDir < 0);
                client.options.keyRight.setDown(dodgeDir > 0);
                client.options.keyJump.setDown(player.onGround());
                player.setSprinting(!lavaAhead);
            } else if (fsfSTapTicks > 0) {
                fsfSTapTicks--;
                client.options.keyUp.setDown(false);
                client.options.keyDown.setDown(true);
                player.setSprinting(false);
            } else if (fsfWTapTicks > 0) {
                fsfWTapTicks--;
                client.options.keyUp.setDown(false);
                client.options.keyDown.setDown(false);
                player.setSprinting(false);
            } else if (boxDist > idealFar || targetRetreating) {
                // Immer vollen Vorwaertsdruck, sobald Gegner ueber Sweetspot oder auf der Flucht ist!
                client.options.keyUp.setDown(true);
                client.options.keyDown.setDown(false);
                player.setSprinting(true);
            } else if (boxDist < idealNear) {
                client.options.keyUp.setDown(false);
                client.options.keyDown.setDown(true);
                player.setSprinting(false);
            } else {
                // Im Sweetspot ab 2.05m vorwaerts halten, damit seitliches Strafen nie aus der Reach schiebt!
                client.options.keyUp.setDown(boxDist > (2.05 + trapBuffer));
                client.options.keyDown.setDown(false);
                player.setSprinting(true);
            }

            if (!webAhead && !lavaAhead) {
                // KEIN Strafen wenn Gegner weglaeuft, ausserhalb Nahdistanz oder Blickwinkel noch nicht sauber sitzt!
                double maxStrafeDist = profi ? 2.70 : (stealth ? 2.50 : 2.60);
                boolean allowStrafe = boxDist <= maxStrafeDist
                    && fsfStrafeDir != 0
                    && !targetInWeb
                    && !targetRetreating
                    && yawErr <= 22.0f;
                if (allowStrafe) {
                    client.options.keyLeft.setDown(fsfStrafeDir < 0);
                    client.options.keyRight.setDown(fsfStrafeDir > 0);
                } else {
                    client.options.keyLeft.setDown(false);
                    client.options.keyRight.setDown(false);
                }
            }
        }

        // 7b. Profi Offhand-Schild-Timing: blockt Gegenschlaege waehrend eigener Cooldown laedt (nicht gegen Axt!)
        float charge = player.getAttackStrengthScale(0.0f);
        if (profi && player.getOffhandItem().is(Items.SHIELD) && !target.getMainHandItem().is(ItemTags.AXES)) {
            boolean shouldBlock = boxDist <= 3.30 && charge < 0.50f && isTargetFacingUs(player, target) && target.hurtTime <= 4 && !targetInWeb;
            setFsfShieldBlock(client, shouldBlock);
        } else {
            setFsfShieldBlock(client, false);
        }

        // 7c. Smartes Sprung- & Crit-Timing fuer ALLE 3 Modi (springt NICHT bei fliehendem Gegner!)
        if (!webAhead && !lavaAhead) {
            boolean obstacleAhead = player.horizontalCollision && player.onGround();
            boolean critJump;
            if (profi) {
                boolean goodCritMoment = targetInWeb || target.isOnFire() || target.hurtTime > 0
                    || target.getHealth() <= 10.0f || !isTargetFacingUs(player, target) || boxDist <= 2.45;
                critJump = player.onGround() && boxDist <= 2.65 && boxDist >= 1.60
                    && !targetRetreating
                    && !fsfBlockingShield
                    && (player.getHealth() > 7.5f || shieldBurst || targetInWeb)
                    && charge >= 0.62f && charge <= 0.86f
                    && !target.isBlocking()
                    && goodCritMoment;
            } else if (stealth) {
                critJump = player.onGround() && boxDist <= 2.45 && boxDist >= 1.75
                    && !targetRetreating
                    && (player.getHealth() > 10.0f || shieldBurst)
                    && charge >= 0.72f && charge <= 0.86f
                    && !target.isBlocking()
                    && ThreadLocalRandom.current().nextInt(3) == 0;
            } else {
                // Normal: saubere Crit-Jumps nur wenn Gegner sicher in Reichweite ist
                critJump = player.onGround() && boxDist <= 2.55 && boxDist >= 1.70
                    && !targetRetreating
                    && (player.getHealth() > 8.5f || shieldBurst || targetInWeb)
                    && charge >= 0.68f && charge <= 0.86f
                    && !target.isBlocking();
            }
            client.options.keyJump.setDown(obstacleAhead || critJump || player.isInWater());
        }

        // 8. Kampf-Aktionen (gemessen an echter Hitbox-Reichweite -> hohe Trefferquote in ALLEN 3 Modi!)
        double attackReach = profi ? 2.98 : (stealth ? 2.92 : 2.96);
        if (boxDist <= attackReach && client.gameMode != null) {
            if (stealth && yawErr > 26.0f) {
                return;
            }

            // Schild sofort senken, wenn ein Schlag moeglich ist
            if (fsfBlockingShield && (charge >= 0.55f || target.isBlocking())) {
                setFsfShieldBlock(client, false);
            }

            // Integrierter Auto-ShieldBreak (im Team vorrangig durch den BREAKER -> SHIELD-BURST!)
            if (target.isBlocking() && iAmBreaker) {
                int axeSlot = findAxeInHotbar(player);
                if (axeSlot >= 0) {
                    if (stealth && fsfAttackDelay > 0) {
                        fsfAttackDelay--;
                        return;
                    }
                    int cur = player.getInventory().getSelectedSlot();
                    if (cur != axeSlot) {
                        restoreSlotAfterShieldBreak = cur;
                        switchHotbarSlot(player, axeSlot);
                    }
                    if (!stealth) {
                        sendRotationSync(player);
                    }
                    client.gameMode.attack(player, target);
                    swingMainHand(player);
                    PixClientTeam.broadcastAction(player, "SHIELD");
                    if (stealth) {
                        fsfAttackDelay = ThreadLocalRandom.current().nextInt(1, 3);
                    }
                    return;
                }
            }

            // Automatisch auf Schwert wechseln, falls vorhanden
            int swordSlot = findSwordInHotbar(player);
            if (swordSlot >= 0 && player.getInventory().getSelectedSlot() != swordSlot && restoreSlotAfterShieldBreak < 0) {
                switchHotbarSlot(player, swordSlot);
            }

            if (fsfAttackDelay > 0) {
                fsfAttackDelay--;
                return;
            }

            // Team-Hit-Staggering: keinen Schlag in die Unverwundbarkeit (hurtTime) verschwenden!
            if (PixClientTeam.shouldHoldSwingForCombo(selfName, target)) {
                return;
            }

            // In ALLEN 3 Modi keinen Schlag in aktive hurtTime (> 2) verschwenden -> jeder Treffer zaehlt!
            if (target.hurtTime > 2) {
                return;
            }

            boolean isFallingCrit = !player.onGround() && player.getDeltaMovement().y < -0.04 && !player.isInWater() && !player.onClimbable();
            float minCharge = profi ? (isFallingCrit ? 0.88f : 0.93f) : (stealth ? (isFallingCrit ? 0.91f : 0.95f) : (isFallingCrit ? 0.89f : 0.92f));

            if (charge >= minCharge) {
                // Nur kurz auf Fall-Crit warten, wenn Gegner sicher nah bleibt (<= 2.60m) — sonst SOFORT schlagen!
                if (!player.onGround() && player.getDeltaMovement().y > 0.02 && player.getDeltaMovement().y < 0.24 && boxDist <= 2.60 && !targetRetreating) {
                    return;
                }
                // In ALLEN 3 Modi beim Fall-Crit kurz Sprint aus, damit Minecraft immer den 1.5x Crit ausloest!
                if (isFallingCrit && player.isSprinting()) {
                    player.setSprinting(false);
                }
                // In Normal & Profi Rotation explizit synchronisieren; in Unauffaellig ohne Extra-Paket (Anti-Cheat-sicher)
                if (!stealth) {
                    sendRotationSync(player);
                }
                client.gameMode.attack(player, target);
                swingMainHand(player);
                PixClientTeam.broadcastAction(player, "HIT");

                // Sprint-Reset W-Tap nach Bodentreffern fuer starken Knockback & Trefferserie
                if (profi) {
                    fsfWTapTicks = (!isFallingCrit && !targetInWeb && !targetRetreating) ? 2 : 0;
                    fsfAttackDelay = 0;
                } else if (stealth) {
                    fsfWTapTicks = (!isFallingCrit && !targetInWeb && !targetRetreating) ? 2 : 0;
                    fsfAttackDelay = ThreadLocalRandom.current().nextInt(0, 3);
                } else {
                    fsfWTapTicks = (!isFallingCrit && !targetInWeb && !targetRetreating) ? 2 : 0;
                    fsfAttackDelay = 0;
                }
            }
        }
    }
    public static boolean isXrayVisibleBlock(Block block) {
        return XRAY_BLOCKS.contains(block);
    }

    public static void toggleVisualXray() {
        if (!isPremiumUnlocked) {
            notifyPremiumRequired("Visual X-Ray");
            return;
        }
        visualXrayEnabled = !visualXrayEnabled;
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            if (visualXrayEnabled) {
                client.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600, 0, false, false, false));
            } else {
                client.player.removeEffect(MobEffects.NIGHT_VISION);
            }
        }
        reloadWorldChunks(client);
    }


    private static void reloadWorldChunks(Minecraft client) {
        if (client == null || client.levelRenderer == null) return;
        try {
            for (String methodName : new String[]{"allChanged", "rebuildAll", "needsUpdate"}) {
                try {
                    java.lang.reflect.Method m = client.levelRenderer.getClass().getMethod(methodName);
                    m.invoke(client.levelRenderer);
                    return;
                } catch (NoSuchMethodException ignored) {
                }
            }
            if (client.player != null) {
                java.lang.reflect.Method dirtyMethod = null;
                for (java.lang.reflect.Method m : client.levelRenderer.getClass().getMethods()) {
                    if (m.getName().equals("setSectionDirty") && m.getParameterCount() == 3) {
                        dirtyMethod = m;
                        break;
                    }
                }
                if (dirtyMethod != null) {
                    int px = client.player.blockPosition().getX() >> 4;
                    int py = client.player.blockPosition().getY() >> 4;
                    int pz = client.player.blockPosition().getZ() >> 4;
                    for (int dx = -6; dx <= 6; dx++) {
                        for (int dz = -6; dz <= 6; dz++) {
                            for (int dy = -3; dy <= 3; dy++) {
                                dirtyMethod.invoke(client.levelRenderer, px + dx, py + dy, pz + dz);
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static void toggleRadar() {
        if (!isPremiumUnlocked) {
            notifyPremiumRequired("48m X-Ray Radar");
            return;
        }
        radarEnabled = !radarEnabled;
    }

    public static void cycleFlyMode() {
        int next = (flyMode + 1) % 3;
        if (next == 2 && !isPremiumUnlocked) {
            notifyPremiumRequired("Ultra-Stealth Fliegen");
            next = 0;
        }
        flyMode = next;
    }

    private static void stepOreRadarScan(Minecraft client, LocalPlayer player) {
        if (client.level == null) return;

        if (scanSliceX == -RADAR_RADIUS) {
            BlockPos center = player.blockPosition();
            scanBaseX = center.getX();
            scanBaseY = center.getY();
            scanBaseZ = center.getZ();
            scanBestOre = null;
            scanBestLabel = null;
            scanBestDistSq = Double.MAX_VALUE;
            scanBestPrio = 99;
        }

        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
        int slicesPerTick = 4;
        for (int s = 0; s < slicesPerTick && scanSliceX <= RADAR_RADIUS; s++, scanSliceX++) {
            int dx = scanSliceX;
            for (int dz = -RADAR_RADIUS; dz <= RADAR_RADIUS; dz++) {
                for (int dy = -24; dy <= 24; dy++) {
                    int y = scanBaseY + dy;
                    if (y < -64 || y > 320) continue;
                    mutable.set(scanBaseX + dx, y, scanBaseZ + dz);
                    Block block = client.level.getBlockState(mutable).getBlock();

                    int prio = getOrePriority(block);
                    if (prio == 99) continue;

                    // Alle Erze im 48m Radius erfassen

                    double distSq = dx * dx + dy * dy + dz * dz;
                    if (prio < scanBestPrio || (prio == scanBestPrio && distSq < scanBestDistSq)) {
                        scanBestPrio = prio;
                        scanBestDistSq = distSq;
                        scanBestOre = mutable.immutable();
                        scanBestLabel = getOreLabel(block);
                    }
                }
            }
        }

        if (scanSliceX > RADAR_RADIUS) {
            scanSliceX = -RADAR_RADIUS;
            if (scanBestOre != null) {
                nearestOrePos = scanBestOre;
                int dist = (int) Math.sqrt(scanBestDistSq);
                nearestOreText = String.format("%s §f(%dm | %d, %d, %d)",
                    scanBestLabel, dist, scanBestOre.getX(), scanBestOre.getY(), scanBestOre.getZ());
            } else {
                nearestOrePos = null;
                nearestOreText = "§7Kein Erz (48m)";
            }
        }
    }

    private static boolean isRealExposedBlock(Minecraft client, BlockPos pos) {
        if (client.level == null) return true;
        BlockPos.MutableBlockPos check = new BlockPos.MutableBlockPos();
        for (Direction dir : Direction.values()) {
            check.setWithOffset(pos, dir);
            BlockState neighbor = client.level.getBlockState(check);
            if (neighbor.isAir()
                || neighbor.getBlock() == Blocks.WATER
                || neighbor.getBlock() == Blocks.LAVA
                || !neighbor.isSolidRender()) {
                return true;
            }
        }
        return false;
    }

    private static int getOrePriority(Block b) {
        if (b == Blocks.ANCIENT_DEBRIS) return 1;
        if (b == Blocks.DIAMOND_ORE || b == Blocks.DEEPSLATE_DIAMOND_ORE) return 2;
        if (b == Blocks.EMERALD_ORE || b == Blocks.DEEPSLATE_EMERALD_ORE) return 3;
        if (b == Blocks.SPAWNER) return 4;
        if (b == Blocks.GOLD_ORE || b == Blocks.DEEPSLATE_GOLD_ORE) return 5;
        if (b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST) return 6;
        return 99;
    }

    private static String getOreLabel(Block b) {
        if (b == Blocks.ANCIENT_DEBRIS) return "§4Netherit";
        if (b == Blocks.DIAMOND_ORE || b == Blocks.DEEPSLATE_DIAMOND_ORE) return "§bDiamant";
        if (b == Blocks.EMERALD_ORE || b == Blocks.DEEPSLATE_EMERALD_ORE) return "§aSmaragd";
        if (b == Blocks.SPAWNER) return "§dSpawner";
        if (b == Blocks.GOLD_ORE || b == Blocks.DEEPSLATE_GOLD_ORE) return "§6Gold";
        if (b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST) return "§eKiste";
        return "§fErz";
    }

    private static String getDirectionArrow(LocalPlayer player, BlockPos target) {
        double dx = target.getX() + 0.5 - player.getX();
        double dz = target.getZ() + 0.5 - player.getZ();
        double targetYaw = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
        double rel = Mth.wrapDegrees(targetYaw - player.getYRot());

        if (rel >= -22.5 && rel < 22.5) return "§a↑";
        if (rel >= 22.5 && rel < 67.5) return "§a↗";
        if (rel >= 67.5 && rel < 112.5) return "§e→";
        if (rel >= 112.5 && rel < 157.5) return "§c↘";
        if (rel >= 157.5 || rel < -157.5) return "§c↓";
        if (rel >= -157.5 && rel < -112.5) return "§c↙";
        if (rel >= -112.5 && rel < -67.5) return "§e←";
        return "§a↖";
    }

    private static void handleSmartKillAura(Minecraft client, LocalPlayer player) {
        double maxRange = KILLAURA_RANGES[killAuraRangeIndex];
        LivingEntity target = findSmartTarget(client, player, maxRange, killAuraTargetMode, smartAntiCheatMode);
        if (target == null) return;

        float smooth = smartAntiCheatMode ? 0.32f : 0.85f;
        float jitter = smartAntiCheatMode ? 0.65f : 0.0f;
        aimHumanizedAt(player, target, smooth, jitter);

        if (smartAntiCheatMode && getYawAngleTo(player, target) > 22.0f) {
            return;
        }

        if (autoShieldBreak && target.isBlocking()) {
            int axeSlot = findAxeInHotbar(player);
            if (axeSlot >= 0) {
                int currentSlot = player.getInventory().getSelectedSlot();
                if (currentSlot != axeSlot) {
                    restoreSlotAfterShieldBreak = currentSlot;
                    switchHotbarSlot(player, axeSlot);
                }
                client.gameMode.attack(player, target);
                swingMainHand(player);
                return;
            }
        }

        if (randomAttackDelayTicks > 0) {
            randomAttackDelayTicks--;
            return;
        }

        if (player.getAttackStrengthScale(0.0f) >= 1.0f) {
            if (critMode == 1 && !player.onGround() && player.getDeltaMovement().y >= 0.0) {
                return;
            }
            if (critMode == 2) {
                sendCriticalPackets(player);
            }

            client.gameMode.attack(player, target);
            swingMainHand(player);

            if (smartAntiCheatMode) {
                randomAttackDelayTicks = ThreadLocalRandom.current().nextInt(0, 3);
            }
        }
    }

    private static LivingEntity findSelfFightTarget(Minecraft client, LocalPlayer player, double maxRange, boolean requireLos) {
        if (client.level == null) return null;
        if (selfFightTargetMode == 3) {
            String targetName = getActiveHuntTargetName();
            if (targetName.isEmpty()) return null;
            for (Entity entity : client.level.entitiesForRendering()) {
                if (entity instanceof Player p && p != player && p.isAlive()) {
                    if (p.getName().getString().equalsIgnoreCase(targetName)) {
                        double dist = player.distanceTo(p);
                        if (dist > maxRange) return null;
                        if (requireLos && !player.hasLineOfSight(p)) return null;
                        return p;
                    }
                }
            }
            return null;
        }
        return findSmartTarget(client, player, maxRange, selfFightTargetMode, requireLos);
    }

    private static LivingEntity findSmartTarget(Minecraft client, LocalPlayer player, double maxRange, int mode, boolean requireLos) {
        if (client.level == null) return null;
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;

        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && living != player && living.isAlive()) {
                if (PixClientTeam.isTeammate(living)) continue;
                if (mode == 1 && !(living instanceof Player)) continue;
                if (mode == 2 && (living instanceof Player)) continue;

                double dist = player.distanceTo(living);
                if (dist > maxRange) continue;
                if (requireLos && !player.hasLineOfSight(living)) continue;

                double score = dist + (living.getHealth() * 0.12);
                if (living.isBlocking() && autoShieldBreak) {
                    score -= 1.0;
                }
                if (score < bestScore) {
                    bestScore = score;
                    best = living;
                }
            }
        }
        return best;
    }

    private static int findAxeInHotbar(LocalPlayer player) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(ItemTags.AXES)) {
                return i;
            }
        }
        return -1;
    }

    private static void switchHotbarSlot(LocalPlayer player, int slot) {
        if (slot < 0 || slot > 8) return;
        player.getInventory().setSelectedSlot(slot);
        player.connection.send(new ServerboundSetCarriedItemPacket(slot));
    }

    private static void aimHumanizedAt(LocalPlayer player, LivingEntity target, float smooth, float jitter) {
        double dx = target.getX() - player.getX();
        double dy = (target.getY() + target.getBbHeight() * 0.62) - player.getEyeY();
        double dz = target.getZ() - player.getZ();
        double horizDist = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float targetPitch = (float) -Math.toDegrees(Math.atan2(dy, horizDist));

        if (jitter > 0.0f) {
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            targetYaw += (float) ((rng.nextDouble() - 0.5) * jitter * 2.0);
            targetPitch += (float) ((rng.nextDouble() - 0.5) * jitter * 1.4);
        }

        float yawDiff = Mth.wrapDegrees(targetYaw - player.getYRot());
        float pitchDiff = targetPitch - player.getXRot();

        float maxStep = smartAntiCheatMode ? 24.0f : 90.0f;
        float yawStep = Mth.clamp(yawDiff * smooth, -maxStep, maxStep);
        float pitchStep = Mth.clamp(pitchDiff * smooth, -maxStep, maxStep);

        player.setYRot(player.getYRot() + yawStep);
        player.setXRot(Mth.clamp(player.getXRot() + pitchStep, -90.0f, 90.0f));
    }

    private static float getYawAngleTo(LocalPlayer player, LivingEntity target) {
        double dx = target.getX() - player.getX();
        double dz = target.getZ() - player.getZ();
        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        return Math.abs(Mth.wrapDegrees(targetYaw - player.getYRot()));
    }

    private static void handleNoFall(Minecraft client, LocalPlayer player) {
        if (isSelfDisabled || freecamEnabled || player.isCreative() || player.isSpectator() || player.isInWater() || player.onClimbable()) {
            noFallLastY = player.getY();
            noFallServerDist = 0.0;
            noFallFlyPulse = 0;
            return;
        }

        double currentY = player.getY();
        if (Double.isNaN(noFallLastY)) {
            noFallLastY = currentY;
        }

        if (player.onGround()) {
            noFallServerDist = 0.0;
            noFallFlyPulse = 0;
        } else if (currentY < noFallLastY) {
            noFallServerDist += (noFallLastY - currentY);
        }
        noFallLastY = currentY;

        if (!flyNoFall || player.connection == null) {
            return;
        }

        // 1. Waehrend aktivem Fliegen: Server-Falldistanz laufend unter 3.0 Bloecken auf 0 zuruecksetzen
        if (flyEnabled && !player.onGround()) {
            noFallFlyPulse++;
            boolean descending = player.getDeltaMovement().y < -0.02;
            if (noFallServerDist >= 1.4 || (descending && noFallFlyPulse >= 4) || noFallFlyPulse >= 12) {
                player.connection.send(
                    new ServerboundMovePlayerPacket.Pos(player.getX(), currentY, player.getZ(), true, false)
                );
                player.connection.send(new ServerboundMovePlayerPacket.StatusOnly(true, false));
                noFallServerDist = 0.0;
                noFallFlyPulse = 0;
                player.fallDistance = 0.0f;
            }
            return;
        }

        // 2. Normales Fallen oder nach dem Abschalten von Fliegen
        if (!player.onGround() && (player.fallDistance > 2.0f || noFallServerDist >= 2.0)) {
            player.connection.send(
                new ServerboundMovePlayerPacket.Pos(player.getX(), currentY, player.getZ(), true, false)
            );
            player.connection.send(new ServerboundMovePlayerPacket.StatusOnly(true, false));
            noFallServerDist = 0.0;
            player.fallDistance = 0.0f;
        }
    }

    private static void handleFly(Minecraft client, LocalPlayer player) {
        int activeMode = (flyMode == 2 && !isPremiumUnlocked) ? 1 : flyMode;

        double forward = 0.0;
        double strafe = 0.0;
        if (client.options.keyUp.isDown()) forward += 1.0;
        if (client.options.keyDown.isDown()) forward -= 1.0;
        if (client.options.keyLeft.isDown()) strafe += 1.0;
        if (client.options.keyRight.isDown()) strafe -= 1.0;

        double len = Math.hypot(forward, strafe);
        if (len > 0.0) {
            forward /= len;
            strafe /= len;
        }

        float yawRad = (float) Math.toRadians(player.getYRot());

        if (activeMode == 0) {
            double speed = switch (flySpeedIndex) {
                case 0 -> 0.45;
                case 2 -> 1.10;
                default -> 0.75;
            };
            double vy = 0.0;
            if (client.options.keyJump.isDown()) vy = speed;
            else if (client.options.keyShift.isDown()) vy = -speed;

            double vx = (-Math.sin(yawRad) * forward + Math.cos(yawRad) * strafe) * speed;
            double vz = (Math.cos(yawRad) * forward + Math.sin(yawRad) * strafe) * speed;
            player.setDeltaMovement(vx, vy, vz);
            player.fallDistance = 0.0f;
        } else if (activeMode == 1) {
            double speed = switch (flySpeedIndex) {
                case 0 -> 0.26;
                case 2 -> 0.44;
                default -> 0.34;
            };
            double vy = 0.0;
            if (client.options.keyJump.isDown()) vy = speed * 0.9;
            else if (client.options.keyShift.isDown()) vy = -speed * 0.9;

            flyTicks++;
            if (!player.onGround() && flyTicks >= 16) {
                flyTicks = 0;
                vy = -0.045;
            }

            double vx = (-Math.sin(yawRad) * forward + Math.cos(yawRad) * strafe) * speed;
            double vz = (Math.cos(yawRad) * forward + Math.sin(yawRad) * strafe) * speed;
            player.setDeltaMovement(vx, vy, vz);
            player.fallDistance = 0.0f;
        } else {
            double horizSpeed = switch (flySpeedIndex) {
                case 0 -> 0.19;
                case 2 -> 0.28;
                default -> 0.23;
            };
            double vy;
            ultraPulseTick++;

            if (client.options.keyJump.isDown()) {
                vy = (ultraPulseTick % 4 == 0) ? -0.032 : 0.20;
            } else if (client.options.keyShift.isDown()) {
                vy = -0.22;
            } else {
                vy = (ultraPulseTick % 8 == 0) ? -0.038 : -0.002;
            }

            double vx = (-Math.sin(yawRad) * forward + Math.cos(yawRad) * strafe) * horizSpeed;
            double vz = (Math.cos(yawRad) * forward + Math.sin(yawRad) * strafe) * horizSpeed;
            player.setDeltaMovement(vx, vy, vz);

            flyTicks++;
            if (!player.onGround() && flyTicks >= 12) {
                flyTicks = 0;
                double x = player.getX();
                double y = player.getY();
                double z = player.getZ();
                if (client.level != null && client.level.isEmptyBlock(player.blockPosition().below())) {
                    player.connection.send(
                        new ServerboundMovePlayerPacket.Pos(x, y - 0.035, z, flyNoFall, false)
                    );
                }
            }
            player.fallDistance = 0.0f;
        }
    }

    public static void sendCriticalPackets(LocalPlayer player) {
        if (!player.onGround() || player.isPassenger() || player.isInWater() || player.onClimbable()) return;
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        player.connection.send(new ServerboundMovePlayerPacket.Pos(x, y + 0.0625, z, false, false));
        player.connection.send(new ServerboundMovePlayerPacket.Pos(x, y + 0.011, z, false, false));
        player.connection.send(new ServerboundMovePlayerPacket.Pos(x, y, z, false, false));
    }

    public static String getCritModeLabel() {
        return switch (critMode) {
            case 1 -> "Legit-Fall";
            case 2 -> "Packet (+50%)";
            default -> "Aus (Sicher)";
        };
    }

    public static String getTargetModeLabel() {
        return switch (killAuraTargetMode) {
            case 1 -> "Spieler";
            case 2 -> "Mobs";
            default -> "Alle";
        };
    }

    public static String getFlyModeLabel() {
        return switch (flyMode) {
            case 0 -> "Normal";
            case 2 -> isPremiumUnlocked ? "§6Ultra-Stealth" : "§7Gesperrt";
            default -> "PaperMC";
        };
    }

    public static String getFlySpeedLabel() {
        return switch (flySpeedIndex) {
            case 0 -> "Langsam";
            case 2 -> "Schnell";
            default -> "Mittel";
        };
    }
}
