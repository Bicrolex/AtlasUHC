package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Material;

/** Cobble Only: las variantes de piedra (granito, diorita, andesita, pizarra profunda, toba) salen como cobblestone. La conversión se hace en DropPipeline. */
public final class CobbleOnly extends Scenario {
   public CobbleOnly(UHCPlugin plugin) {
      super(plugin, "cobble-only", Material.COBBLESTONE);
   }
}
