package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.gui.BannedEnchantsMenu;
import com.roccolanciotti.uhc.gui.Menu;
import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * Banned Enchants: el host elige en un menú, para cualquier encantamiento, si está permitido,
 * si tiene un nivel máximo o si está prohibido. Funciona igual que Limited Enchants
 * (mesa, yunque, ítems que se agarran y cofres), pero empieza sin límites y abarca todos los encantamientos.
 * Guardado en scenarios.yml: settings.banned-enchants.limits.<encantamiento>: nivel máximo (0 = prohibido).
 */
public final class BannedEnchants extends LimitedEnchants {
   private static final Map<String, Integer> NONE = new LinkedHashMap<>();

   public BannedEnchants(UHCPlugin plugin) {
      super(plugin, "banned-enchants", Material.BOOK);
   }

   @Override
   protected Map<String, Integer> defaults() {
      return NONE;
   }

   @Override
   protected String cappedMessage() {
      return "banned-enchants.capped";
   }

   @Override
   public void openConfigMenu(Player viewer, Menu parent) {
      new BannedEnchantsMenu(this.plugin, viewer, parent, this).open();
   }

   /** Límite guardado: -1 = sin límite, 0 = prohibido, N = nivel máximo. */
   public int limitOf(String key) {
      return this.settings().getInt("limits." + key, -1);
   }

   public void setLimit(String key, int value) {
      this.setSetting("limits." + key, value < 0 ? null : value);
   }

   public void clearAll() {
      this.setSetting("limits", null);
   }
}
