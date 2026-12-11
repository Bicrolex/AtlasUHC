package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Material;
import org.bukkit.World;

public final class Permakill extends Scenario {
   private boolean night = false;

   public Permakill(UHCPlugin plugin) {
      super(plugin, "permakill", Material.CLOCK);
   }

   public void onPlayerDeath() {
      this.night = !this.night;
      long targetTime = this.night ? 18000L : 6000L;

      for (World w : this.plugin.worlds().activeWorlds()) {
         w.setTime(targetTime);
      }

      this.plugin.messages().actionAll(this.night ? "permakill.night" : "permakill.day");
   }

   @Override
   public void reset() {
      this.night = false;
   }
}
