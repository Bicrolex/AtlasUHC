package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.PlayerData;
import com.roccolanciotti.uhc.scenario.PeriodicScenario;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.scenario.ScenarioCategory;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;

public final class Fallout extends Scenario implements PeriodicScenario {
   public Fallout(UHCPlugin plugin) {
      super(plugin, "fallout", Material.WITHER_ROSE);
   }

   @Override
   public ScenarioCategory category() {
      return ScenarioCategory.CHAOS;
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public int startDelaySeconds() {
      int minutes = this.settings().getInt("start-delay-minutes", 15);
      return Math.max(60, minutes * 60);
   }

   public int dangerY() {
      return this.settings().getInt("danger-y", 60);
   }

   public int damageIntervalSeconds() {
      return Math.max(5, this.settings().getInt("damage-interval-seconds", 30));
   }

   @Override
   public int periodSeconds() {
      return this.damageIntervalSeconds();
   }

   @Override
   public void tick(long elapsedSeconds) {
      if (this.enabled() && this.plugin.game().state().running()) {
         if (elapsedSeconds >= this.startDelaySeconds()) {
            int danger = this.dangerY();

            for (PlayerData data : this.plugin.game().participants()) {
               if (data.alive()) {
                  Player p = Bukkit.getPlayer(data.uuid());
                  if (p != null && p.isOnline()) {
                     World w = p.getWorld();
                     if (w.getEnvironment() == Environment.NORMAL && this.plugin.worlds().isUhcWorld(w) && p.getLocation().getY() > danger) {
                        p.damage(1.0, DamageSource.builder(DamageType.MAGIC).build());
                        this.plugin.messages().action(p, "scenario.fallout.warning", "y", String.valueOf(danger));

                        try {
                           p.playSound(p.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 0.6F, 0.8F);
                           p.getWorld().spawnParticle(Particle.ASH, p.getLocation().add(0.0, 1.2, 0.0), 15, 0.4, 0.4, 0.4, 0.05);
                        } catch (Throwable var9) {
                        }
                     }
                  }
               }
            }
         }
      }
   }
}
