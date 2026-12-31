package com.roccolanciotti.uhc.settings;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;

public final class Options {
   private static final int DAY = 86400;
   public static final Option PVP_TIME = Option.duration("pvp-time", 1800, 0, 86400, 60, Material.IRON_SWORD);
   public static final Option MEETUP_TIME = Option.duration("meetup-time", 3600, 0, 86400, 60, Material.BEACON);
   public static final Option MEETUP_MODE = Option.choice("meetup-mode", "GRADUAL", List.of("GRADUAL", "JUMPS", "TP_CENTER"), Material.COMPASS);
   public static final Option FINAL_HEAL = Option.bool("final-heal", true, Material.GOLDEN_CARROT);
   public static final Option FINAL_HEAL_TIME = Option.duration("final-heal-time", 1800, 0, 86400, 60, Material.CLOCK);
   public static final Option LATE_SCATTER_TIME = Option.duration("late-scatter-time", -1, -1, 86400, 60, Material.ENDER_EYE);
   public static final Option BORDER_INITIAL = Option.integer("border-initial", 4000, 100, 60000, 100, Material.GRASS_BLOCK);
   public static final Option NETHER_BORDER_INITIAL = Option.integer("nether-border-initial", -1, -1, 60000, 50, Material.NETHERRACK);
   public static final Option BORDER_FINAL = Option.integer("border-final", 100, 10, 60000, 10, Material.DIRT);
   public static final Option BORDER_CENTER_X = Option.integer("border-center-x", 0, -29000000, 29000000, 100, Material.MAP);
   public static final Option BORDER_CENTER_Z = Option.integer("border-center-z", 0, -29000000, 29000000, 100, Material.FILLED_MAP);
   public static final Option BORDER_SPEED = Option.decimal("border-speed", 1.0, 0.1, 50.0, 0.1, Material.FEATHER);
   public static final Option BORDER_DAMAGE = Option.decimal("border-damage", 0.2, 0.0, 20.0, 0.1, Material.REDSTONE);
   public static final Option BORDER_TELEPORT = Option.bool("border-teleport", false, Material.CHORUS_FRUIT);
   /** Duración del borde (meetup gradual): segundos que tarda en ir del tamaño inicial al final. -1 = usar la velocidad. */
   public static final Option BORDER_DURATION = Option.duration("border-duration", -1, -1, 86400, 60, Material.CLOCK);
   /** Continuar cerrando: después de cerrar, el borde sigue achicándose hasta border-keep-closing-size. */
   public static final Option BORDER_KEEP_CLOSING = Option.bool("border-keep-closing", false, Material.GREEN_TERRACOTTA);
   public static final Option BORDER_FINAL_DURATION = Option.duration("border-final-duration", 1800, 60, 86400, 60, Material.SHIELD);
   public static final Option BORDER_KEEP_CLOSING_SIZE = Option.integer("border-keep-closing-size", 10, 2, 60000, 2, Material.DRAGON_BREATH);
   public static final Option BORDER_JUMPS = Option.list("border-jumps", List.of("0:1000", "5:500", "10:250", "15:100"), Material.ENDER_PEARL);
   public static final Option NETHER = Option.bool("nether", true, Material.NETHERRACK);
   public static final Option DIMENSION_EVACUATE = Option.bool("dimension-evacuate", true, Material.ENDER_PEARL);
   public static final Option EVACUATE_TARGET = Option.choice("evacuate-target", "CENTER", List.of("CENTER", "COORDS"), Material.COMPASS);
   public static final Option EVACUATE_X = Option.integer("evacuate-x", 0, -30000000, 30000000, 10, Material.MAP);
   public static final Option EVACUATE_Z = Option.integer("evacuate-z", 0, -30000000, 30000000, 10, Material.MAP);
   public static final Option NETHER_CLOSE_TIME = Option.duration("nether-close-time", -1, -1, 86400, 60, Material.CLOCK);
   public static final Option NETHER_CLOSE_BORDER = Option.integer("nether-close-border", 500, 0, 60000, 50, Material.NETHER_BRICKS);
   public static final Option FINAL_DIMENSION = Option.choice("final-dimension", "OVERWORLD", List.of("OVERWORLD", "NETHER", "END"), Material.RESPAWN_ANCHOR);
   public static final Option FINAL_DIMENSION_TIME = Option.duration("final-dimension-time", -1, -1, 86400, 60, Material.CLOCK);
   public static final Option HUD_ACTIONBAR = Option.bool("hud-actionbar", false, Material.NAME_TAG);
   public static final Option IRONMAN = Option.bool("ironman", true, Material.IRON_CHESTPLATE);
   public static final Option APPLE_ALL_LEAVES = Option.bool("apple-all-leaves", false, Material.OAK_LEAVES);
   public static final Option SCULK_XP_PERCENT = Option.integer("sculk-xp-percent", 10, 0, 100, 5, Material.SCULK);
   public static final Option ANCIENT_CITY_NERF = Option.bool("ancient-city-nerf", true, Material.ECHO_SHARD);
   public static final Option ANCIENT_GAPPLE_PERCENT = Option.integer("ancient-gapple-percent", 0, 0, 100, 5, Material.ENCHANTED_GOLDEN_APPLE);
   public static final Option ANCIENT_LEGGINGS_PERCENT = Option.integer("ancient-leggings-percent", 0, 0, 100, 5, Material.DIAMOND_LEGGINGS);
   public static final Option ANCIENT_REGEN_PERCENT = Option.integer("ancient-regen-percent", 0, 0, 100, 5, Material.GHAST_TEAR);
   public static final Option LOCATOR_BAR = Option.bool("locator-bar", true, Material.RECOVERY_COMPASS);
   /** HEADS = barra propia con las cabezas de los jugadores; VANILLA = la de Minecraft (puntos, todos los jugadores). */
   public static final Option LOCATOR_STYLE = Option.choice("locator-style", "HEADS", List.of("HEADS", "VANILLA"), Material.PLAYER_HEAD);
   /** A quién muestra la barra con cabezas: TEAM = solo compañeros; ALL = todos los vivos. */
   public static final Option LOCATOR_TARGETS = Option.choice("locator-targets", "TEAM", List.of("TEAM", "ALL"), Material.WHITE_BANNER);
   public static final Option AUTO_RETURN = Option.bool("auto-return-after-game", true, Material.ENDER_PEARL);
   public static final Option END_SLOWMO = Option.bool("end-slowmo", true, Material.CLOCK);
   public static final Option DIMENSION_DEADLINE = Option.integer("dimension-deadline-seconds", 60, -1, 600, 10, Material.WITHER_ROSE);
   public static final Option HEAD_POLE = Option.bool("head-pole", true, Material.NETHER_BRICK_FENCE);
   public static final Option HUD_BOSSBAR = Option.bool("hud-bossbar", false, Material.DRAGON_HEAD);
   public static final Option END = Option.bool("end", true, Material.END_STONE);
   public static final Option END_CLOSE_TIME = Option.duration("end-close-time", -1, -1, 86400, 60, Material.CLOCK);
   public static final Option END_CLOSE_BORDER = Option.integer("end-close-border", 500, 0, 60000, 50, Material.PURPUR_BLOCK);
   public static final Option APPLE_RATE = Option.decimal("apple-rate", -1.0, -1.0, 100.0, 0.5, Material.APPLE);
   public static final Option FLINT_RATE = Option.decimal("flint-rate", -1.0, -1.0, 100.0, 5.0, Material.FLINT);
   /** Apple Rate: probabilidad (%) de que una hoja suelte manzana de oro / manzana de Notch. */
   public static final Option GOLDEN_APPLE_RATE = Option.decimal("golden-apple-rate", 0.0, 0.0, 100.0, 0.5, Material.GOLDEN_APPLE);
   public static final Option NOTCH_APPLE_RATE = Option.decimal("notch-apple-rate", 0.0, 0.0, 100.0, 0.1, Material.ENCHANTED_GOLDEN_APPLE);
   public static final Option GOLDEN_HEADS = Option.bool("golden-heads", true, Material.PLAYER_HEAD);
   public static final Option GH_REGEN_SECONDS = Option.integer("golden-heads-regen-seconds", 8, 1, 120, 1, Material.GOLDEN_APPLE);
   public static final Option GH_REGEN_LEVEL = Option.integer("golden-heads-regen-level", 2, 1, 5, 1, Material.GOLDEN_APPLE);
   public static final Option GH_ABSORPTION_POINTS = Option.integer("golden-heads-absorption-points", 8, 0, 40, 2, Material.GOLDEN_APPLE);
   public static final Option GH_ABSORPTION_SECONDS = Option.integer("golden-heads-absorption-seconds", 120, 0, 1200, 10, Material.GOLDEN_APPLE);
   public static final Option NOTCH_APPLES = Option.bool("notch-apples", false, Material.ENCHANTED_GOLDEN_APPLE);
   public static final Option NATURAL_REGEN = Option.bool("natural-regen", false, Material.GLISTERING_MELON_SLICE);
   public static final Option PEARL_DAMAGE = Option.decimal("ender-pearl-damage", 5.0, 0.0, 20.0, 0.5, Material.ENDER_PEARL);
   public static final Option POTIONS = Option.bool("potions", true, Material.BREWING_STAND);
   public static final Option POTIONS_DRINKABLE = Option.bool("potions-drinkable", true, Material.POTION);
   public static final Option POTIONS_SPLASH = Option.bool("potions-splash", true, Material.SPLASH_POTION);
   public static final Option POTIONS_LINGERING = Option.bool("potions-lingering", true, Material.LINGERING_POTION);
   public static final Option POTIONS_DISABLED_EFFECTS = Option.list("potions-disabled-effects", List.of(), Material.FERMENTED_SPIDER_EYE);
   /** false = Fuerza II baneada (no se puede preparar ni tomar). */
   public static final Option STRENGTH_II = Option.bool("strength-2", true, Material.GLOWSTONE_DUST);
   public static final Option STRENGTH_MODE = Option.choice("strength-mode", "NERF", List.of("NERF", "DISABLED", "VANILLA"), Material.BLAZE_POWDER);
   public static final Option STRENGTH_NERF_PERCENT = Option.integer("strength-nerf-percent", 50, 0, 100, 5, Material.BLAZE_ROD);
   public static final Option MACE = Option.bool("mace", true, Material.MACE);
   public static final Option MACE_NERF = Option.bool("mace-nerf", true, Material.HEAVY_CORE);
   public static final Option MACE_DENSITY = Option.integer("mace-max-density", 2, 0, 5, 1, Material.ANVIL);
   public static final Option MACE_BREACH = Option.integer("mace-max-breach", 2, 0, 4, 1, Material.IRON_CHESTPLATE);
   public static final Option MACE_WIND_BURST = Option.integer("mace-max-wind-burst", 1, 0, 3, 1, Material.WIND_CHARGE);
   public static final Option MACE_SMITE = Option.integer("mace-max-smite", 5, 0, 5, 1, Material.ZOMBIE_HEAD);
   public static final Option MACE_BANE = Option.integer("mace-max-bane-of-arthropods", 5, 0, 5, 1, Material.SPIDER_EYE);
   public static final Option MACE_FIRE_ASPECT = Option.integer("mace-max-fire-aspect", 2, 0, 2, 1, Material.BLAZE_POWDER);
   public static final Option TRADES = Option.bool("trades", true, Material.EMERALD);
   public static final Option TRADES_PRICE_INCREASE = Option.integer("trades-price-increase", 0, 0, 1000, 10, Material.EMERALD_BLOCK);
   public static final Option TRADES_MAX_BOOK_LEVEL = Option.integer("trades-max-book-level", 0, 0, 10, 1, Material.BOOKSHELF);
   public static final Option TRADES_BOOK_LIMITS = Option.list("trades-book-level-limits", List.of(), Material.ENCHANTED_BOOK);
   public static final Option TRADES_HALVED_EXP = Option.bool("trades-halved-exp", false, Material.EXPERIENCE_BOTTLE);
   public static final Option TEAM_MODE = Option.choice("team-mode", "FFA", List.of("FFA", "CHOSEN", "RANDOM", "RED_VS_BLUE", "CAPTAINS"), Material.WHITE_BANNER);
   public static final Option TEAM_SIZE = Option.integer("team-size", 2, 2, 50, 1, Material.PLAYER_HEAD);
   public static final Option CAPTAINS_TEAMS = Option.integer("captains-teams", 2, 2, 20, 1, Material.GOLDEN_HELMET);
   public static final Option TEAM_INVENTORY_VIEW = Option.bool("team-inventory-view", false, Material.CHEST);
   public static final Option SPECTATOR_INVENTORY_VIEW = Option.bool("spectator-inventory-view", true, Material.ENDER_EYE);
   public static final Option TEAM_CUSTOMIZATION = Option.bool("team-customization", true, Material.LOOM);
   public static final Option FRIENDLY_FIRE = Option.bool("friendly-fire", false, Material.FLINT_AND_STEEL);
   /** Scenario Combat Log: castigar a quien se desconecta peleando. */
   public static final Option COMBAT_LOG = Option.bool("combat-log", true, Material.ARMOR_STAND);
   public static final Option COMBAT_LOG_SECONDS = Option.integer("combat-log-seconds", 15, 0, 120, 5, Material.SHIELD);
   public static final Option REVIVE_PROTECTION_SECONDS = Option.integer("revive-protection-seconds", 90, 0, 600, 5, Material.TOTEM_OF_UNDYING);
   public static final Option COMBAT_LOG_NPC = Option.bool("combat-log-npc", true, Material.ZOMBIE_HEAD);
   public static final Option ANTI_DIG_DOWN = Option.bool("anti-dig-down", true, Material.IRON_PICKAXE);
   public static final Option DIG_DOWN_MAX = Option.integer("dig-down-max", 3, 1, 10, 1, Material.LADDER);
   public static final Option ARENA_ENABLED = Option.bool("arena-enabled", true, Material.IRON_SWORD);
   public static final Option SPECTATORS = Option.choice("spectators", "ALWAYS", List.of("NEVER", "AFTER_BORDER", "ALWAYS"), Material.SPYGLASS);
   public static final Option SPECTATOR_CHAT = Option.bool("spectator-chat-isolated", true, Material.NAME_TAG);
   public static final Option SPECTATOR_AUTO_JOIN = Option.bool("spectators-auto-join", true, Material.ENDER_EYE);
   public static final Option MOB_CAP_PERCENT = Option.integer("mob-cap-percent", 50, 0, 200, 10, Material.SPAWNER);
   public static final Option HOSTILE_MOBS = Option.bool("hostile-mobs", true, Material.ZOMBIE_HEAD);
   public static final Option GAME_VERSION = Option.choice(
      "game-version", "1.21", List.of("1.21", "1.20", "1.19", "1.18", "1.17", "1.16", "1.15", "1.14", "1.13"), Material.CRAFTING_TABLE
   );
   public static final Option DEVELOPER_MODE = Option.bool("developer-mode", false, Material.COMMAND_BLOCK);
   private static final Map<String, Option> BY_KEY = new LinkedHashMap<>();

   private Options() {
   }

   public static List<Option> all() {
      return List.copyOf(BY_KEY.values());
   }

   public static Option byKey(String key) {
      return BY_KEY.get(key);
   }

   public static Map<String, Option> maceCaps() {
      Map<String, Option> m = new LinkedHashMap<>();
      m.put("density", MACE_DENSITY);
      m.put("breach", MACE_BREACH);
      m.put("wind_burst", MACE_WIND_BURST);
      m.put("smite", MACE_SMITE);
      m.put("bane_of_arthropods", MACE_BANE);
      m.put("fire_aspect", MACE_FIRE_ASPECT);
      return m;
   }

   static {
      for (Option o : List.of(
         PVP_TIME,
         MEETUP_TIME,
         MEETUP_MODE,
         FINAL_HEAL,
         FINAL_HEAL_TIME,
         LATE_SCATTER_TIME,
         BORDER_INITIAL,
         NETHER_BORDER_INITIAL,
         BORDER_FINAL,
         BORDER_CENTER_X,
         BORDER_CENTER_Z,
         BORDER_SPEED,
         BORDER_DAMAGE,
         BORDER_JUMPS,
         BORDER_TELEPORT,
         BORDER_DURATION,
         BORDER_KEEP_CLOSING,
         BORDER_FINAL_DURATION,
         BORDER_KEEP_CLOSING_SIZE,
         NETHER,
         NETHER_CLOSE_TIME,
         DIMENSION_EVACUATE,
         EVACUATE_TARGET,
         EVACUATE_X,
         EVACUATE_Z,
         NETHER_CLOSE_BORDER,
         END,
         END_CLOSE_TIME,
         END_CLOSE_BORDER,
         FINAL_DIMENSION,
         FINAL_DIMENSION_TIME,
         HUD_BOSSBAR,
         HUD_ACTIONBAR,
         IRONMAN,
         APPLE_ALL_LEAVES,
         SCULK_XP_PERCENT,
         ANCIENT_CITY_NERF,
         ANCIENT_GAPPLE_PERCENT,
         ANCIENT_LEGGINGS_PERCENT,
         ANCIENT_REGEN_PERCENT,
         HEAD_POLE,
         DIMENSION_DEADLINE,
         LOCATOR_BAR,
         LOCATOR_STYLE,
         LOCATOR_TARGETS,
         AUTO_RETURN,
         END_SLOWMO,
         APPLE_RATE,
         GOLDEN_APPLE_RATE,
         NOTCH_APPLE_RATE,
         FLINT_RATE,
         GOLDEN_HEADS,
         GH_REGEN_SECONDS,
         GH_REGEN_LEVEL,
         GH_ABSORPTION_POINTS,
         GH_ABSORPTION_SECONDS,
         NOTCH_APPLES,
         NATURAL_REGEN,
         PEARL_DAMAGE,
         POTIONS,
         POTIONS_DRINKABLE,
         POTIONS_SPLASH,
         POTIONS_LINGERING,
         STRENGTH_II,
         POTIONS_DISABLED_EFFECTS,
         STRENGTH_MODE,
         STRENGTH_NERF_PERCENT,
         MACE,
         MACE_NERF,
         MACE_DENSITY,
         MACE_BREACH,
         MACE_WIND_BURST,
         MACE_SMITE,
         MACE_BANE,
         MACE_FIRE_ASPECT,
         TRADES,
         TRADES_PRICE_INCREASE,
         TRADES_MAX_BOOK_LEVEL,
         TRADES_BOOK_LIMITS,
         TRADES_HALVED_EXP,
         TEAM_MODE,
         TEAM_SIZE,
         CAPTAINS_TEAMS,
         FRIENDLY_FIRE,
         TEAM_CUSTOMIZATION,
         TEAM_INVENTORY_VIEW,
         SPECTATOR_INVENTORY_VIEW,
         COMBAT_LOG,
         COMBAT_LOG_SECONDS,
         COMBAT_LOG_NPC,
         REVIVE_PROTECTION_SECONDS,
         ANTI_DIG_DOWN,
         DIG_DOWN_MAX,
         ARENA_ENABLED,
         SPECTATORS,
         SPECTATOR_CHAT,
         SPECTATOR_AUTO_JOIN,
         MOB_CAP_PERCENT,
         HOSTILE_MOBS,
         GAME_VERSION,
         DEVELOPER_MODE
      )) {
         BY_KEY.put(o.key(), o);
      }
   }
}
