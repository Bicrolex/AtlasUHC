package com.roccolanciotti.uhc.settings;

import java.util.List;
import org.bukkit.Material;

public enum OptionCategory {
   TIMES(
      "times",
      Material.CLOCK,
      List.of(Options.PVP_TIME, Options.FINAL_HEAL, Options.FINAL_HEAL_TIME, Options.MEETUP_TIME, Options.LATE_SCATTER_TIME)
   ),
   BORDER(
      "border",
      Material.GRASS_BLOCK,
      List.of(
         Options.BORDER_INITIAL,
         Options.MEETUP_MODE,
         Options.BORDER_FINAL,
         Options.BORDER_SPEED,
         Options.BORDER_DURATION,
         Options.BORDER_KEEP_CLOSING,
         Options.BORDER_FINAL_DURATION,
         Options.BORDER_KEEP_CLOSING_SIZE,
         Options.BORDER_JUMPS,
         Options.BORDER_DAMAGE,
         Options.BORDER_TELEPORT,
         Options.BORDER_CENTER_X,
         Options.BORDER_CENTER_Z
      )
   ),
   TEAMS("teams", Material.WHITE_BANNER, List.of(Options.TEAM_MODE, Options.TEAM_SIZE, Options.CAPTAINS_TEAMS, Options.TEAM_CUSTOMIZATION, Options.FRIENDLY_FIRE, Options.TEAM_INVENTORY_VIEW)),
   COMBAT("combat", Material.IRON_SWORD, List.of(Options.COMBAT_LOG_SECONDS, Options.COMBAT_LOG_NPC)),
   DIMENSIONS(
      "dimensions",
      Material.OBSIDIAN,
      List.of(
         Options.NETHER,
         Options.NETHER_BORDER_INITIAL,
         Options.NETHER_CLOSE_TIME,
         Options.NETHER_CLOSE_BORDER,
         Options.END,
         Options.END_CLOSE_TIME,
         Options.END_CLOSE_BORDER,
         Options.FINAL_DIMENSION,
         Options.FINAL_DIMENSION_TIME,
         Options.DIMENSION_DEADLINE
      )
   ),
   HEALING(
      "healing",
      Material.GOLDEN_APPLE,
      List.of(
         Options.GOLDEN_HEADS,
         Options.HEAD_POLE,
         Options.GH_REGEN_SECONDS,
         Options.GH_REGEN_LEVEL,
         Options.GH_ABSORPTION_POINTS,
         Options.GH_ABSORPTION_SECONDS,
         Options.NATURAL_REGEN
      )
   ),
   RESOURCES("resources", Material.APPLE, List.of(Options.APPLE_RATE, Options.APPLE_ALL_LEAVES, Options.FLINT_RATE, Options.SCULK_XP_PERCENT, Options.ANCIENT_CITY_NERF, Options.ANCIENT_GAPPLE_PERCENT, Options.ANCIENT_LEGGINGS_PERCENT, Options.ANCIENT_REGEN_PERCENT)),
   /** Scenario Apple Rate. */
   APPLES("apples", Material.APPLE, List.of(Options.APPLE_RATE, Options.GOLDEN_APPLE_RATE, Options.NOTCH_APPLE_RATE, Options.APPLE_ALL_LEAVES)),
   /** Scenario Sculk Nerf. */
   SCULK("sculk", Material.SCULK, List.of(Options.SCULK_XP_PERCENT, Options.ANCIENT_CITY_NERF, Options.ANCIENT_GAPPLE_PERCENT, Options.ANCIENT_LEGGINGS_PERCENT, Options.ANCIENT_REGEN_PERCENT)),
   POTIONS(
      "potions",
      Material.BREWING_STAND,
      List.of(
         Options.POTIONS,
         Options.POTIONS_DRINKABLE,
         Options.POTIONS_SPLASH,
         Options.POTIONS_LINGERING,
         Options.POTIONS_DISABLED_EFFECTS,
         Options.STRENGTH_II,
         Options.STRENGTH_MODE,
         Options.STRENGTH_NERF_PERCENT
      )
   ),
   MACE(
      "mace",
      Material.MACE,
      List.of(
         Options.MACE,
         Options.MACE_NERF,
         Options.MACE_DENSITY,
         Options.MACE_BREACH,
         Options.MACE_WIND_BURST,
         Options.MACE_SMITE,
         Options.MACE_BANE,
         Options.MACE_FIRE_ASPECT
      )
   ),
   VILLAGERS(
      "villagers",
      Material.EMERALD,
      List.of(Options.TRADES, Options.TRADES_PRICE_INCREASE, Options.TRADES_MAX_BOOK_LEVEL, Options.TRADES_BOOK_LIMITS, Options.TRADES_HALVED_EXP)
   ),
   SPECTATORS("spectators", Material.SPYGLASS, List.of(Options.SPECTATORS, Options.SPECTATOR_AUTO_JOIN, Options.SPECTATOR_CHAT, Options.SPECTATOR_INVENTORY_VIEW)),
   GAME("game", Material.COMMAND_BLOCK, List.of(Options.MOB_CAP_PERCENT, Options.HOSTILE_MOBS, Options.LOCATOR_BAR, Options.LOCATOR_STYLE, Options.LOCATOR_TARGETS, Options.AUTO_RETURN, Options.END_SLOWMO, Options.ARENA_ENABLED)),
   /** Lo que abre el Host Menu como "Partida": reglas generales, espectadores y lo que quedó de equipos. */
   MATCH(
      "match",
      Material.COMMAND_BLOCK,
      List.of(
         Options.MOB_CAP_PERCENT, Options.HOSTILE_MOBS, Options.LOCATOR_BAR, Options.LOCATOR_STYLE, Options.LOCATOR_TARGETS,
         Options.AUTO_RETURN, Options.END_SLOWMO, Options.ARENA_ENABLED, Options.TEAM_CUSTOMIZATION, Options.TEAM_INVENTORY_VIEW, Options.SPECTATORS, Options.SPECTATOR_AUTO_JOIN,
         Options.SPECTATOR_CHAT, Options.SPECTATOR_INVENTORY_VIEW, Options.DEVELOPER_MODE
      )
   );

   private final String id;
   private final Material icon;
   private final List<Option> options;

   private OptionCategory(String id, Material icon, List<Option> options) {
      this.id = id;
      this.icon = icon;
      this.options = options;
   }

   public String id() {
      return this.id;
   }

   public Material icon() {
      return this.icon;
   }

   public List<Option> options() {
      return this.options;
   }

   public String messageKey() {
      return "menu.config.category." + this.id;
   }
}
