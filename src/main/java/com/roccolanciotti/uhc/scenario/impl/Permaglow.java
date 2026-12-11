package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public final class Permaglow extends Scenario {
   private boolean glowingActive = false;

   public Permaglow(UHCPlugin plugin) {
      super(plugin, "permaglow", Material.GLOWSTONE);
   }

   public boolean isGlowingActive() {
      return this.glowingActive;
   }

   public void onPlayerDeath() {
      this.glowingActive = !this.glowingActive;
      this.applyToAll();
      this.plugin.messages().actionAll(this.glowingActive ? "permaglow.enabled" : "permaglow.disabled");
   }

   public void applyToAll() {
      for (UUID u : this.plugin.game().aliveUuids()) {
         Player p = Bukkit.getPlayer(u);
         if (p != null && p.isOnline()) {
            p.setGlowing(this.glowingActive);
         }
      }
   }

   public void applyTo(Player p) {
      p.setGlowing(this.glowingActive);
   }

   @Override
   public void onDisable() {
      this.glowingActive = false;

      for (Player p : Bukkit.getOnlinePlayers()) {
         p.setGlowing(false);
      }
   }

   @Override
   public void reset() {
      this.glowingActive = false;

      for (Player p : Bukkit.getOnlinePlayers()) {
         p.setGlowing(false);
      }
   }
}
