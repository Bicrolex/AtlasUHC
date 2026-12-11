package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.gui.ConfigMenu;
import com.roccolanciotti.uhc.gui.Menu;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.settings.OptionCategory;
import com.roccolanciotti.uhc.settings.Options;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * To Nether / To End: el meetup se juega en esa dimensión. Usan la opción "Dónde termina la partida":
 * en el momento elegido (por defecto, al empezar el meetup) todos los vivos son llevados ahí.
 * Solo puede estar uno activo; activar uno apaga el otro. Clic derecho: ajustes de Dimensiones.
 */
public final class DimensionScenario extends Scenario {
   private final String dimension;
   private final String other;

   public DimensionScenario(UHCPlugin plugin, String id, Material icon, String dimension, String other) {
      super(plugin, id, icon);
      this.dimension = dimension;
      this.other = other;
      Bukkit.getScheduler().runTask(plugin, this::syncFromOption);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   @Override
   public void openConfigMenu(Player viewer, Menu parent) {
      new com.roccolanciotti.uhc.gui.DimensionsMenu(this.plugin, viewer, parent).open();
   }

   @Override
   public void onEnable() {
      // Primero la dimensión: así el otro scenario (To Nether / To End) se apaga solo al sincronizarse
      this.setDimension(this.dimension);
      if (this.plugin.scenarios().isEnabled(this.other)) {
         this.plugin.scenarios().set(this.other, false, Bukkit.getConsoleSender());
      }

      // La dimensión tiene que estar habilitada para poder ir
      var dimOption = this.dimension.equals("NETHER") ? Options.NETHER : Options.END;
      if (!this.plugin.game().settings().bool(dimOption)) {
         this.plugin.settings().change(dimOption, Bukkit.getConsoleSender(), st -> {
            st.set(dimOption, true);
            return null;
         });
      }
   }

   @Override
   public void onDisable() {
      if (this.plugin.game().settings().choice(Options.FINAL_DIMENSION).equals(this.dimension)) {
         this.setDimension("OVERWORLD");
      }
   }

   private void setDimension(String dim) {
      if (!this.plugin.game().settings().choice(Options.FINAL_DIMENSION).equals(dim)) {
         this.plugin.settings().change(Options.FINAL_DIMENSION, Bukkit.getConsoleSender(), st -> st.set(Options.FINAL_DIMENSION, dim));
      }
   }

   /** Si "Dónde termina la partida" se cambió por otro lado, el scenario la sigue. */
   public void syncFromOption() {
      if (this.plugin.game() == null || this.plugin.scenarios() == null) {
         return;
      }

      boolean want = this.plugin.game().settings().choice(Options.FINAL_DIMENSION).equals(this.dimension);
      if (want != this.enabled()) {
         this.plugin.scenarios().set(this.id(), want, Bukkit.getConsoleSender());
      }
   }
}
