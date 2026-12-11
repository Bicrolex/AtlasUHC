package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.scenario.ScenarioCategory;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public final class NoClean extends Scenario {
   private final Map<UUID, Long> protectedUntil = new HashMap<>();

   public NoClean(UHCPlugin plugin) {
      super(plugin, "no-clean", Material.TOTEM_OF_UNDYING);
   }

   @Override
   public ScenarioCategory category() {
      return ScenarioCategory.PVP;
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   @Override
   public void reset() {
      this.protectedUntil.clear();
   }

   @Override
   public void onDisable() {
      this.protectedUntil.clear();
   }

   public void protect(Player p) {
      int seconds = Math.max(1, this.settings().getInt("seconds", 30));
      this.protectedUntil.put(p.getUniqueId(), System.currentTimeMillis() + seconds * 1000L);
      this.plugin.messages().action(p, "noclean.protected", "seconds", String.valueOf(seconds));
   }

   public boolean isProtected(UUID u) {
      Long until = this.protectedUntil.get(u);
      if (until == null) {
         return false;
      } else if (System.currentTimeMillis() > until) {
         this.protectedUntil.remove(u);
         return false;
      } else {
         return true;
      }
   }

   public void cancel(Player p) {
      if (this.protectedUntil.remove(p.getUniqueId()) != null) {
         this.plugin.messages().action(p, "noclean.lost");
      }
   }
}
