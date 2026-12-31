package com.roccolanciotti.uhc.scenario;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;

/**
 * Ícono y categoría que se muestran en el menú de scenarios.
 * Cada scenario tiene un ícono propio (sin repetir) que representa lo que hace.
 */
public final class ScenarioCatalog {
   private static final Map<String, Material> ICONS = new HashMap<>();
   private static final Map<String, ScenarioCategory> CATEGORIES = new HashMap<>();
   private static final Map<String, List<String>> INCOMPATIBLE = Map.of(
      "armored-mobs", List.of("armored-mobs-plus"),
      "armored-mobs-plus", List.of("armored-mobs"),
      "preamblees-grave-robbers", List.of("skyblock-grave-robbers"),
      "skyblock-grave-robbers", List.of("preamblees-grave-robbers")
   );
   private static final List<String> NEEDS_TEAMS = List.of("team-revive", "chicken-fight", "secret-teams");

   private ScenarioCatalog() {
   }

   private static void put(String id, Material icon, ScenarioCategory cat) {
      ICONS.put(id, icon);
      CATEGORIES.put(id, cat);
   }

   public static Material icon(Scenario s) {
      return ICONS.getOrDefault(s.id(), s.icon());
   }

   public static ScenarioCategory category(Scenario s) {
      return CATEGORIES.getOrDefault(s.id(), s.category());
   }

   public static List<String> incompatibleWith(String id) {
      return INCOMPATIBLE.getOrDefault(id, List.of());
   }

   public static boolean needsTeams(String id) {
      return NEEDS_TEAMS.contains(id);
   }

   static {
      ScenarioCategory PVP = ScenarioCategory.PVP;
      ScenarioCategory MINE = ScenarioCategory.MINING;
      ScenarioCategory CHAOS = ScenarioCategory.CHAOS;
      ScenarioCategory TEAMS = ScenarioCategory.TEAMS;
      ScenarioCategory DEATH = ScenarioCategory.OTHER;
      // Minería y recursos
      put("cutclean", Material.FURNACE, MINE);
      put("triple-ores", Material.RAW_GOLD, MINE);
      put("vein-miner", Material.IRON_PICKAXE, MINE);
      put("diamondless", Material.DEEPSLATE_DIAMOND_ORE, MINE);
      put("diamond-limit", Material.DIAMOND_ORE, MINE);
      put("blood-diamonds", Material.DIAMOND, MINE);
      put("diamonds", Material.DIAMOND, MINE);
      put("bats", Material.BAT_SPAWN_EGG, CHAOS);
      put("chunk-apocalypse", Material.STRUCTURE_VOID, CHAOS);
      put("no-mobs", Material.BARRIER, CHAOS);
      put("water-to-glass", Material.GLASS, CHAOS);
      put("no-dimensions", Material.CRYING_OBSIDIAN, CHAOS);
      put("timber", Material.OAK_LOG, MINE);
      put("oak-only", Material.OAK_SAPLING, MINE);
      put("cobble-only", Material.COBBLESTONE, MINE);
      put("hasty-boys", Material.GOLDEN_PICKAXE, MINE);
      put("barebones", Material.BONE, MINE);
      put("gone-fishing", Material.FISHING_ROD, MINE);
      put("encyclopedia", Material.BOOKSHELF, MINE);
      put("risky-retrieval", Material.ENDER_CHEST, MINE);
      put("unbreakable", Material.BEDROCK, MINE);
      put("anvilless", Material.DAMAGED_ANVIL, MINE);
      put("krenzinator", Material.REDSTONE_BLOCK, MINE);
      put("beta-zombies", Material.ZOMBIE_HEAD, MINE);
      put("anti-burn", Material.NETHERITE_SCRAP, MINE);
      // PvP y combate
      put("bandits", Material.TRIPWIRE_HOOK, PVP);
      put("battle-siren", Material.BELL, PVP);
      put("damage-surge", Material.MACE, PVP);
      put("pvp-rewards", Material.NETHERITE_SWORD, PVP);
      put("cupid", Material.SPECTRAL_ARROW, PVP);
      put("rewarding-longshots", Material.TARGET, PVP);
      put("fireball", Material.FIRE_CHARGE, PVP);
      put("switcheroo", Material.SNOWBALL, PVP);
      put("no-clean", Material.TOTEM_OF_UNDYING, PVP);
      put("bleeding-sweets", Material.SWEET_BERRIES, PVP);
      put("uhc-meetup", Material.DIAMOND_SWORD, PVP);
      put("upgrades", Material.ENCHANTING_TABLE, PVP);
      put("best-pve", Material.GOLDEN_CHESTPLATE, PVP);
      put("chump-charity", Material.GOLDEN_CARROT, PVP);
      put("fireless", Material.LAVA_BUCKET, PVP);
      put("no-fall", Material.FEATHER, PVP);
      put("shieldless", Material.SHIELD, PVP);
      put("cobweb-limit", Material.COBWEB, PVP);
      put("limited-enchants", Material.ENCHANTED_BOOK, PVP);
      put("banned-enchants", Material.BOOK, PVP);
      put("lunge-nerf", Material.IRON_SPEAR, PVP);
      put("mace-ban", Material.MACE, PVP);
      put("wind-charge-limit", Material.WIND_CHARGE, PVP);
      put("no-bookshelves", Material.BOOKSHELF, PVP);
      put("light-anvil", Material.ANVIL, PVP);
      put("golden-heads", Material.GOLDEN_APPLE, PVP);
      put("notchless", Material.ENCHANTED_GOLDEN_APPLE, PVP);
      put("no-strength-2", Material.BLAZE_POWDER, PVP);
      put("no-trades", Material.EMERALD, MINE);
      put("mace", Material.MACE, PVP);
      put("friendly-fire", Material.IRON_SWORD, TEAMS);
      put("combat-log", Material.ARMOR_STAND, PVP);
      put("to-nether", Material.NETHERRACK, CHAOS);
      put("apple-rate", Material.APPLE, MINE);
      put("sculk-nerf", Material.SCULK, MINE);
      put("to-end", Material.END_STONE, CHAOS);
      put("explosive-nerf", Material.TNT, PVP);
      // Dinámicas y caos
      put("player-swap", Material.ENDER_PEARL, CHAOS);
      put("fallout", Material.WITHER_ROSE, CHAOS);
      put("sky-high", Material.ELYTRA, CHAOS);
      put("calculator", Material.COMPARATOR, CHAOS);
      put("unscramble", Material.WRITABLE_BOOK, CHAOS);
      put("gapple-roulette", Material.GOLDEN_APPLE, CHAOS);
      put("flower-power", Material.SUNFLOWER, CHAOS);
      put("permaglow", Material.GLOWSTONE_DUST, CHAOS);
      put("permakill", Material.DAYLIGHT_DETECTOR, CHAOS);
      put("poltergeist", Material.GHAST_TEAR, CHAOS);
      put("superheroes", Material.NETHER_STAR, CHAOS);
      put("mystery-scenarios", Material.ENDER_EYE, CHAOS);
      put("armored-mobs", Material.DIAMOND_CHESTPLATE, CHAOS);
      put("armored-mobs-plus", Material.NETHERITE_CHESTPLATE, CHAOS);
      put("loot-llamas", Material.LLAMA_SPAWN_EGG, CHAOS);
      put("chicken", Material.EGG, CHAOS);
      put("dragon-rush", Material.DRAGON_HEAD, CHAOS);
      // Equipos
      put("team-revive", Material.END_CRYSTAL, TEAMS);
      put("backpacks", Material.BUNDLE, TEAMS);
      put("love-at-first-sight", Material.POPPY, PVP);
      put("secret-teams", Material.BLACK_BANNER, TEAMS);
      put("anonymous", Material.NAME_TAG, TEAMS);
      put("chicken-fight", Material.SADDLE, TEAMS);
      // Muerte y botín
      put("death-chest", Material.CHEST, DEATH);
      put("preamblees-grave-robbers", Material.CHISELED_SANDSTONE, DEATH);
      put("skyblock-grave-robbers", Material.GRASS_BLOCK, DEATH);
      put("webcage", Material.COBWEB, DEATH);
      put("x-marks-the-spot", Material.FILLED_MAP, DEATH);
   }
}
