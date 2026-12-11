package com.roccolanciotti.uhc.version;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;

public enum VersionProfile {
   V1_13("1.13", 13),
   V1_14("1.14", 14),
   V1_15("1.15", 15),
   V1_16("1.16", 16),
   V1_17("1.17", 17),
   V1_18("1.18", 18),
   V1_19("1.19", 19),
   V1_20("1.20", 20),
   V1_21("1.21", 21);

   private static final Set<Material> ADDED_1_14 = EnumSet.of(
      Material.CROSSBOW,
      Material.CAMPFIRE,
      Material.SWEET_BERRIES,
      Material.SUSPICIOUS_STEW,
      Material.LANTERN,
      Material.SCAFFOLDING,
      Material.BLAST_FURNACE,
      Material.SMOKER,
      Material.STONECUTTER,
      Material.LOOM,
      Material.CARTOGRAPHY_TABLE,
      Material.SMITHING_TABLE,
      Material.FLETCHING_TABLE,
      Material.GRINDSTONE,
      Material.LECTERN,
      Material.COMPOSTER,
      Material.BARREL,
      Material.BELL
   );
   private static final Set<Material> ADDED_1_15 = EnumSet.of(
      Material.HONEY_BOTTLE, Material.HONEY_BLOCK, Material.HONEYCOMB, Material.HONEYCOMB_BLOCK, Material.BEEHIVE
   );
   private static final Set<Material> ADDED_1_16 = EnumSet.of(
      Material.ANCIENT_DEBRIS,
      Material.NETHERITE_SCRAP,
      Material.NETHERITE_INGOT,
      Material.NETHERITE_BLOCK,
      Material.NETHERITE_SWORD,
      Material.NETHERITE_PICKAXE,
      Material.NETHERITE_AXE,
      Material.NETHERITE_SHOVEL,
      Material.NETHERITE_HOE,
      Material.NETHERITE_HELMET,
      Material.NETHERITE_CHESTPLATE,
      Material.NETHERITE_LEGGINGS,
      Material.NETHERITE_BOOTS,
      Material.RESPAWN_ANCHOR,
      Material.LODESTONE,
      Material.SOUL_CAMPFIRE,
      Material.SOUL_LANTERN,
      Material.WARPED_FUNGUS_ON_A_STICK
   );
   private static final Set<Material> ADDED_1_17 = EnumSet.of(
      Material.RAW_IRON,
      Material.RAW_GOLD,
      Material.RAW_COPPER,
      Material.RAW_IRON_BLOCK,
      Material.RAW_GOLD_BLOCK,
      Material.RAW_COPPER_BLOCK,
      Material.COPPER_INGOT,
      Material.COPPER_BLOCK,
      Material.SPYGLASS,
      Material.AMETHYST_SHARD,
      Material.TINTED_GLASS,
      Material.LIGHTNING_ROD,
      Material.BUNDLE,
      Material.POWDER_SNOW_BUCKET
   );
   private static final Set<Material> ADDED_1_19 = EnumSet.of(
      Material.RECOVERY_COMPASS, Material.ECHO_SHARD, Material.GOAT_HORN, Material.DISC_FRAGMENT_5, Material.MANGROVE_BOAT
   );
   private static final Set<Material> ADDED_1_20 = EnumSet.of(
      Material.BRUSH, Material.CALIBRATED_SCULK_SENSOR, Material.SNIFFER_EGG, Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE
   );
   private static final Set<Material> ADDED_1_21 = EnumSet.of(
      Material.MACE,
      Material.HEAVY_CORE,
      Material.WIND_CHARGE,
      Material.BREEZE_ROD,
      Material.CRAFTER,
      Material.WOLF_ARMOR,
      Material.TRIAL_KEY,
      Material.OMINOUS_TRIAL_KEY
   );
   private static final Set<Material> WORKSTATIONS_1_14 = EnumSet.of(
      Material.BLAST_FURNACE,
      Material.SMOKER,
      Material.STONECUTTER,
      Material.LOOM,
      Material.CARTOGRAPHY_TABLE,
      Material.SMITHING_TABLE,
      Material.GRINDSTONE,
      Material.LECTERN,
      Material.BARREL,
      Material.CAMPFIRE,
      Material.BELL,
      Material.COMPOSTER
   );
   private static final Set<Material> WORKSTATIONS_1_16 = EnumSet.of(Material.RESPAWN_ANCHOR, Material.LODESTONE, Material.SOUL_CAMPFIRE);
   private static final Set<EntityType> ENTITIES_1_14 = EnumSet.of(
      EntityType.PILLAGER, EntityType.RAVAGER, EntityType.WANDERING_TRADER, EntityType.TRADER_LLAMA, EntityType.FOX, EntityType.PANDA, EntityType.CAT
   );
   private static final Set<EntityType> ENTITIES_1_15 = EnumSet.of(EntityType.BEE);
   private static final Set<EntityType> ENTITIES_1_16 = EnumSet.of(
      EntityType.PIGLIN, EntityType.PIGLIN_BRUTE, EntityType.HOGLIN, EntityType.ZOGLIN, EntityType.STRIDER
   );
   private static final Set<EntityType> ENTITIES_1_17 = EnumSet.of(EntityType.AXOLOTL, EntityType.GLOW_SQUID, EntityType.GOAT);
   private static final Set<EntityType> ENTITIES_1_19 = EnumSet.of(EntityType.WARDEN, EntityType.ALLAY, EntityType.FROG, EntityType.TADPOLE);
   private static final Set<EntityType> ENTITIES_1_20 = EnumSet.of(EntityType.CAMEL, EntityType.SNIFFER);
   private static final Set<EntityType> ENTITIES_1_21 = EnumSet.of(EntityType.BREEZE, EntityType.BOGGED, EntityType.ARMADILLO);
   private final String id;
   private final int minor;

   private VersionProfile(String id, int minor) {
      this.id = id;
      this.minor = minor;
   }

   public String id() {
      return this.id;
   }

   public int minor() {
      return this.minor;
   }

   public boolean isAtLeast(VersionProfile other) {
      return this.minor >= other.minor;
   }

   public boolean allowsMaterial(Material material) {
      if (material == null || material.isAir()) {
         return true;
      } else if (this.minor < 21 && ADDED_1_21.contains(material)) {
         return false;
      } else if (this.minor < 20 && ADDED_1_20.contains(material)) {
         return false;
      } else if (this.minor < 19 && ADDED_1_19.contains(material)) {
         return false;
      } else if (this.minor < 17 && ADDED_1_17.contains(material)) {
         return false;
      } else if (this.minor < 16 && ADDED_1_16.contains(material)) {
         return false;
      } else {
         return this.minor < 15 && ADDED_1_15.contains(material) ? false : this.minor >= 14 || !ADDED_1_14.contains(material);
      }
   }

   public boolean allowsWorkstationBlock(Material block) {
      if (block == null) {
         return true;
      } else {
         return this.minor < 16 && WORKSTATIONS_1_16.contains(block) ? false : this.minor >= 14 || !WORKSTATIONS_1_14.contains(block);
      }
   }

   public boolean allowsEntity(EntityType type) {
      if (type == null) {
         return true;
      } else if (this.minor < 21 && ENTITIES_1_21.contains(type)) {
         return false;
      } else if (this.minor < 20 && ENTITIES_1_20.contains(type)) {
         return false;
      } else if (this.minor < 19 && ENTITIES_1_19.contains(type)) {
         return false;
      } else if (this.minor < 17 && ENTITIES_1_17.contains(type)) {
         return false;
      } else if (this.minor < 16 && ENTITIES_1_16.contains(type)) {
         return false;
      } else {
         return this.minor < 15 && ENTITIES_1_15.contains(type) ? false : this.minor >= 14 || !ENTITIES_1_14.contains(type);
      }
   }

   public static VersionProfile fromString(String raw) {
      if (raw != null && !raw.isBlank()) {
         String s = raw.trim().toLowerCase(Locale.ROOT).replace("v", "");

         for (VersionProfile vp : values()) {
            if (vp.id.equals(s) || vp.name().toLowerCase(Locale.ROOT).equals("v" + s.replace(".", "_"))) {
               return vp;
            }
         }

         return V1_21;
      } else {
         return V1_21;
      }
   }
}
