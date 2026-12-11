package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.gui.ConfigMenu;
import com.roccolanciotti.uhc.gui.Menu;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.settings.OptionCategory;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * Scenario cuyas reglas viven en una categoría de opciones (Apple Rate, Sculk Nerf):
 * activo = se aplican esas opciones; apagado = vanilla. Clic derecho: ajustes.
 */
public final class CategoryScenario extends Scenario {
   private final OptionCategory category;

   public CategoryScenario(UHCPlugin plugin, String id, Material icon, OptionCategory category) {
      super(plugin, id, icon);
      this.category = category;
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   @Override
   public void openConfigMenu(Player viewer, Menu parent) {
      new ConfigMenu(this.plugin, viewer, parent, true, this.category).open();
   }
}
