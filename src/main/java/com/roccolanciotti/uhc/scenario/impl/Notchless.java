package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Material;

/** Notchless: no se pueden comer manzanas de Notch. Sin este scenario siempre están permitidas. */
public final class Notchless extends Scenario {
   public Notchless(UHCPlugin plugin) {
      super(plugin, "notchless", Material.ENCHANTED_GOLDEN_APPLE);
   }
}
