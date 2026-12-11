package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.PeriodicScenario;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.scenario.ScenarioCategory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public final class PlayerSwap extends Scenario implements PeriodicScenario {
   private long lastSwapSecond = -1L;

   public PlayerSwap(UHCPlugin plugin) {
      super(plugin, "player-swap", Material.ENDER_PEARL);
   }

   @Override
   public ScenarioCategory category() {
      return ScenarioCategory.CHAOS;
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public int interval() {
      return this.settings().getInt("interval-seconds", 300);
   }

   @Override
   public int periodSeconds() {
      return this.interval();
   }

   @Override
   public void tick(long elapsedSeconds) {
      if (this.plugin.game().state().playing()) {
         int intvl = this.interval();
         if (intvl <= 0) {
            intvl = 300;
         }

         if (this.lastSwapSecond < 0L) {
            this.lastSwapSecond = elapsedSeconds;
         } else if (elapsedSeconds - this.lastSwapSecond >= intvl) {
            this.lastSwapSecond = elapsedSeconds;
            List<Player> alive = new ArrayList<>();

            for (UUID u : this.plugin.game().aliveUuids()) {
               Player p = Bukkit.getPlayer(u);
               if (p != null && p.isOnline() && this.inGame(p.getWorld())) {
                  alive.add(p);
               }
            }

            if (alive.size() >= 2) {
               Collections.shuffle(alive);
               Player p1 = alive.get(0);
               Player p2 = alive.get(1);
               Location loc1 = p1.getLocation();
               Location loc2 = p2.getLocation();
               p1.teleport(loc2);
               p2.teleport(loc1);
               p1.playSound(p1.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0F, 1.0F);
               p2.playSound(p2.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0F, 1.0F);
               this.plugin.messages().actionAll("player-swap.swap", "player1", p1.getName(), "player2", p2.getName());
            }
         }
      }
   }

   @Override
   public void reset() {
      this.lastSwapSecond = -1L;
   }
}
