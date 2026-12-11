package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public final class MysteryScenarios extends Scenario {
   public MysteryScenarios(UHCPlugin plugin) {
      super(plugin, "mystery-scenarios", Material.ENDER_EYE);
   }

   public boolean shouldHideScenarios(Player viewer) {
      boolean isDead = !this.plugin.game().isAlive(viewer.getUniqueId()) || viewer.getGameMode() == GameMode.SPECTATOR;
      return isDead && viewer.hasPermission("uhc.admin") ? false : this.plugin.game().state().running();
   }
}
