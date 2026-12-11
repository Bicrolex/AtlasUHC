package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.gui.ConfigMenu;
import com.roccolanciotti.uhc.gui.Menu;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.settings.Option;
import com.roccolanciotti.uhc.settings.OptionCategory;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * Una categoría de configuración convertida en scenario (Golden Heads, Pociones, Aldeanos):
 * activarlo/desactivarlo cambia la opción principal, y con clic derecho se ajusta el resto
 * de esa categoría. El scenario y la opción principal siempre quedan sincronizados.
 */
public final class OptionScenario extends Scenario {
   private final Option master;
   private final OptionCategory category;

   public OptionScenario(UHCPlugin plugin, String id, Material icon, Option master, OptionCategory category) {
      super(plugin, id, icon);
      this.master = master;
      this.category = category;
      Bukkit.getScheduler().runTask(plugin, this::syncFromOption);
   }

   public Option master() {
      return this.master;
   }

   @Override
   public boolean isConfigurable() {
      return this.category != null;
   }

   @Override
   public void openConfigMenu(Player viewer, Menu parent) {
      if (this.category == null) {
         return;
      }

      new ConfigMenu(this.plugin, viewer, parent, true, this.category).open();
   }

   @Override
   public void onEnable() {
      this.setMaster(true);
   }

   @Override
   public void onDisable() {
      this.setMaster(false);
   }

   private void setMaster(boolean on) {
      if (this.plugin.game() != null && this.plugin.game().settings().bool(this.master) != on) {
         this.plugin.settings().change(this.master, Bukkit.getConsoleSender(), st -> {
            st.set(this.master, on);
            return null;
         });
      }
   }

   /** Si la opción cambió por otro lado (presets, /config, /craft), el scenario la sigue. */
   public void syncFromOption() {
      if (this.plugin.game() == null || this.plugin.scenarios() == null) {
         return;
      }

      boolean want = this.plugin.game().settings().bool(this.master);
      if (want != this.enabled()) {
         this.plugin.scenarios().set(this.id(), want, Bukkit.getConsoleSender());
      }
   }
}
