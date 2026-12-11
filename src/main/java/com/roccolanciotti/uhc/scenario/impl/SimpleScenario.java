package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Material;

/** Scenario sin lógica propia: otras partes del plugin miran si está activo (isEnabled). */
public final class SimpleScenario extends Scenario {
   public SimpleScenario(UHCPlugin plugin, String id, Material icon) {
      super(plugin, id, icon);
   }
}
