package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.List;
import org.bukkit.Material;

/**
 * Agrupa varios scenarios en una sola entrada del menú (ej. "Diamantes": Blood Diamonds, Diamond Limit y
 * Diamondless). No se activa: al tocarlo se abre un submenú con los scenarios del grupo, cada uno con su
 * propio interruptor y su propia configuración.
 */
public final class ScenarioGroup extends Scenario {
   private final List<String> members;

   public ScenarioGroup(UHCPlugin plugin, String id, Material icon, List<String> members) {
      super(plugin, id, icon);
      this.members = List.copyOf(members);
   }

   public List<String> members() {
      return this.members;
   }

   public boolean anyEnabled() {
      for (String m : this.members) {
         if (this.plugin.scenarios().isEnabled(m)) {
            return true;
         }
      }

      return false;
   }
}
