package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;

public final class BetaZombies extends Scenario {
   private static final Set<EntityType> ZOMBIE_VARIANTS = EnumSet.of(
      EntityType.ZOMBIE, EntityType.ZOMBIE_VILLAGER, EntityType.HUSK, EntityType.DROWNED, EntityType.ZOMBIFIED_PIGLIN
   );

   public BetaZombies(UHCPlugin plugin) {
      super(plugin, "beta-zombies", Material.FEATHER);
   }

   public boolean includeVariants() {
      return this.settings().getBoolean("include-variants", true);
   }

   private boolean eligible(EntityType type) {
      return type == EntityType.ZOMBIE ? true : this.includeVariants() && ZOMBIE_VARIANTS.contains(type);
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onEntityDeath(EntityDeathEvent e) {
      if (this.inGame(e.getEntity().getWorld()) && this.eligible(e.getEntityType())) {
         List<ItemStack> drops = e.getDrops();

         for (int i = 0; i < drops.size(); i++) {
            ItemStack it = drops.get(i);
            if (it != null && it.getType() == Material.ROTTEN_FLESH) {
               drops.set(i, new ItemStack(Material.FEATHER, it.getAmount()));
            }
         }
      }
   }
}
