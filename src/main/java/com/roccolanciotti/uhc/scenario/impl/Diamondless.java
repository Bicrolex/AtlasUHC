package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Material;

public final class Diamondless extends Scenario {
   public Diamondless(UHCPlugin plugin) {
      super(plugin, "diamondless", Material.DEEPSLATE_DIAMOND_ORE);
   }
}
