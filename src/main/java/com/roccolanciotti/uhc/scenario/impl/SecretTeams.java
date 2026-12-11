package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.team.Team;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public final class SecretTeams extends Scenario {
   public SecretTeams(UHCPlugin plugin) {
      super(plugin, "secret-teams", Material.BLACK_BANNER);
   }

   public boolean canSeeTeam(Player viewer, UUID target) {
      boolean isDead = !this.plugin.game().isAlive(viewer.getUniqueId()) || viewer.getGameMode() == GameMode.SPECTATOR;
      if (isDead && viewer.hasPermission("uhc.admin")) {
         return true;
      } else {
         Team t1 = this.plugin.teams().teamOf(viewer.getUniqueId());
         Team t2 = this.plugin.teams().teamOf(target);
         return t1 != null && t1.equals(t2);
      }
   }
}
