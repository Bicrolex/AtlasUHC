package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.ChestPlacer;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * DeathChest (incluye TimeBomb): al morir, las cosas quedan en un cofre.
 * Con "explode" activado el cofre explota a los X segundos (lo que antes era TimeBomb).
 */
public final class DeathChest extends Scenario {
   public DeathChest(UHCPlugin plugin) {
      super(plugin, "death-chest", Material.CHEST);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public boolean explode() {
      return this.settings().getBoolean("explode", false);
   }

   public boolean goldBase() {
      return this.settings().getBoolean("gold-base", true);
   }

   /** Bloque de oro debajo de la tumba (sin drop al romperlo). */
   public void decorate(ChestPlacer.Placed chest) {
      if (chest != null && this.goldBase() && this.plugin.lootNerf() != null) {
         this.plugin.lootNerf().markTombBase(ChestPlacer.goldBase(chest));
      }
   }

   public Runnable spawn(Location where, String owner, List<ItemStack> items) {
      if (this.explode()) {
         return this.plugin.scenarios().timeBomb().spawn(where, owner, items);
      } else {
         ChestPlacer.Placed chest = ChestPlacer.place(where, this.plugin.messages().get("deathchest.title", "player", owner), items);
         this.decorate(chest);
         if (chest != null && this.plugin.reviveGuard() != null) {
            this.plugin.reviveGuard().registerChest(chest.blocks());
         }

         return chest == null ? null : () -> ChestPlacer.destroy(chest);
      }
   }
}
