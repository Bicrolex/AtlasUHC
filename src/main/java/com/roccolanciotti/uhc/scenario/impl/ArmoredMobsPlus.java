package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.EnumSet;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public final class ArmoredMobsPlus extends Scenario {
   private static final Set<EntityType> ZOMBIES = EnumSet.of(
      EntityType.ZOMBIE, EntityType.ZOMBIE_VILLAGER, EntityType.HUSK, EntityType.DROWNED, EntityType.ZOMBIFIED_PIGLIN
   );
   private static final Set<EntityType> SKELETONS = EnumSet.of(EntityType.SKELETON, EntityType.STRAY, EntityType.WITHER_SKELETON, EntityType.BOGGED);
   private static final Set<EntityType> PIGLINS = EnumSet.of(EntityType.PIGLIN, EntityType.PIGLIN_BRUTE);

   public ArmoredMobsPlus(UHCPlugin plugin) {
      super(plugin, "armored-mobs-plus", Material.NETHERITE_CHESTPLATE);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   /** Si es false (por defecto), los mobs nunca sueltan la armadura que les dio el scenario. */
   public boolean dropArmor() {
      return this.settings().getBoolean("drop-armor", false);
   }

   private static boolean isArmor(Material m) {
      String n = m.name();
      return n.endsWith("_HELMET") || n.endsWith("_CHESTPLATE") || n.endsWith("_LEGGINGS") || n.endsWith("_BOOTS");
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onDeath(EntityDeathEvent e) {
      LivingEntity entity = e.getEntity();
      if (!this.dropArmor() && entity.getPersistentDataContainer().has(this.plugin.armoredMobKey(), PersistentDataType.BYTE)) {
         // Solo se quita la armadura puesta por el scenario; lo que el mob haya levantado del suelo
         // (probabilidad de drop > 1.0 en vanilla) se sigue soltando normalmente.
         EntityEquipment eq = entity.getEquipment();
         java.util.List<Material> strip = new java.util.ArrayList<>();
         if (eq != null) {
            if (eq.getHelmetDropChance() <= 1.0F && eq.getHelmet() != null) {
               strip.add(eq.getHelmet().getType());
            }
            if (eq.getChestplateDropChance() <= 1.0F && eq.getChestplate() != null) {
               strip.add(eq.getChestplate().getType());
            }
            if (eq.getLeggingsDropChance() <= 1.0F && eq.getLeggings() != null) {
               strip.add(eq.getLeggings().getType());
            }
            if (eq.getBootsDropChance() <= 1.0F && eq.getBoots() != null) {
               strip.add(eq.getBoots().getType());
            }
         }

         for (Material m : strip) {
            if (isArmor(m)) {
               java.util.Iterator<ItemStack> iter = e.getDrops().iterator();
               while (iter.hasNext()) {
                  ItemStack it = iter.next();
                  if (it != null && it.getType() == m) {
                     iter.remove();
                     break;
                  }
               }
            }
         }
      }
   }

   private boolean eligible(EntityType type) {
      if (this.settings().getBoolean("include-zombies", true) && ZOMBIES.contains(type)) {
         return true;
      } else {
         return this.settings().getBoolean("include-skeletons", true) && SKELETONS.contains(type)
            ? true
            : this.settings().getBoolean("include-piglins", true) && PIGLINS.contains(type);
      }
   }

   private void equip(LivingEntity entity) {
      if (this.inGame(entity.getWorld()) && this.eligible(entity.getType())) {
         if (!entity.getPersistentDataContainer().has(this.plugin.armoredMobKey(), PersistentDataType.BYTE)) {
            EntityEquipment eq = entity.getEquipment();
            if (eq != null) {
               entity.getPersistentDataContainer().set(this.plugin.armoredMobKey(), PersistentDataType.BYTE, (byte)1);
               float chance = this.dropArmor() ? (float)Math.max(0.0, Math.min(1.0, this.settings().getDouble("drop-chance", 0.0))) : 0.0F;
               eq.setHelmet(new ItemStack(Material.NETHERITE_HELMET));
               eq.setChestplate(new ItemStack(Material.NETHERITE_CHESTPLATE));
               eq.setLeggings(new ItemStack(Material.NETHERITE_LEGGINGS));
               eq.setBoots(new ItemStack(Material.NETHERITE_BOOTS));
               eq.setHelmetDropChance(chance);
               eq.setChestplateDropChance(chance);
               eq.setLeggingsDropChance(chance);
               eq.setBootsDropChance(chance);
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onSpawn(CreatureSpawnEvent e) {
      this.equip(e.getEntity());
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onTransform(EntityTransformEvent e) {
      for (Entity ent : e.getTransformedEntities()) {
         if (ent instanceof LivingEntity living) {
            this.equip(living);
         }
      }
   }
}
