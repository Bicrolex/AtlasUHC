package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Material;

public final class TripleOres extends Scenario {
   public TripleOres(UHCPlugin plugin) {
      super(plugin, "triple-ores", Material.RAW_GOLD);
   }

   public int multiplier() {
      return Math.max(1, this.settings().getInt("multiplier", 3));
   }
}
