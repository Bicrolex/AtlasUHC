package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Material;

/** Oak Only: todos los troncos que rompés salen como troncos de roble (y los retoños, de roble). La conversión se hace en DropPipeline. */
public final class OakOnly extends Scenario {
   public OakOnly(UHCPlugin plugin) {
      super(plugin, "oak-only", Material.OAK_LOG);
   }
}
