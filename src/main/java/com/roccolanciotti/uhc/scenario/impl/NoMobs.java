package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Material;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Slime;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Ghast;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;

/** No Mobs: no aparecen mobs hostiles de forma natural (los animales sí, configurable). */
public final class NoMobs extends Scenario {
   public NoMobs(UHCPlugin plugin) {
      super(plugin, "no-mobs", Material.BARRIER);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public boolean includeAnimals() {
      return this.settings().getBoolean("include-animals", false);
   }

   @EventHandler(ignoreCancelled = true)
   public void onSpawn(CreatureSpawnEvent e) {
      SpawnReason r = e.getSpawnReason();
      if (r == SpawnReason.CUSTOM || r == SpawnReason.SPAWNER_EGG || r == SpawnReason.COMMAND || r == SpawnReason.BREEDING || r == SpawnReason.BUILD_WITHER
         || r == SpawnReason.BUILD_IRONGOLEM || r == SpawnReason.BUILD_SNOWMAN || r == SpawnReason.EGG || r == SpawnReason.DISPENSE_EGG) {
         return;
      }

      boolean hostile = e.getEntity() instanceof Monster || e.getEntity() instanceof Slime || e.getEntity() instanceof Phantom || e.getEntity() instanceof Ghast;
      if (hostile || this.includeAnimals()) {
         e.setCancelled(true);
      }
   }
}
