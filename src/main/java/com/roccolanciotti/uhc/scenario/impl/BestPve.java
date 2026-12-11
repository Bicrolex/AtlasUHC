package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.PlayerData;
import com.roccolanciotti.uhc.scenario.PeriodicScenario;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.scenario.ScenarioCategory;
import com.roccolanciotti.uhc.util.Durations;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageEvent;

public final class BestPve extends Scenario implements PeriodicScenario {
   private final Set<UUID> list = new HashSet<>();
   private final Set<UUID> initialized = new HashSet<>();
   private long nextRewardSeconds = -1L;

   public BestPve(UHCPlugin plugin) {
      super(plugin, "best-pve", Material.GOLDEN_APPLE);
   }

   @Override
   public ScenarioCategory category() {
      return ScenarioCategory.CHAOS;
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public int intervalSeconds() {
      if (this.settings().contains("interval-seconds")) {
         return Math.max(10, this.settings().getInt("interval-seconds"));
      } else {
         String raw = this.settings().getString("interval", "10m");

         try {
            return Math.max(10, Durations.parse(raw));
         } catch (IllegalArgumentException var3) {
            return 600;
         }
      }
   }

   @Override
   public int periodSeconds() {
      return this.intervalSeconds();
   }

   public int heartsGained() {
      return this.settings().contains("hearts-per-tick")
         ? Math.max(1, this.settings().getInt("hearts-per-tick"))
         : Math.max(1, this.settings().getInt("hearts-gained", 1));
   }

   public int maxHearts() {
      return Math.max(10, this.settings().getInt("max-hearts", 20));
   }

   @Override
   public void onEnable() {
      if (this.plugin.game() != null && this.plugin.game().state().running()) {
         for (PlayerData d : this.plugin.game().participants()) {
            if (d.alive() && this.initialized.add(d.uuid())) {
               this.list.add(d.uuid());
               Player p = Bukkit.getPlayer(d.uuid());
               if (p != null) {
                  this.plugin.messages().action(p, "best-pve.start");
               }
            }
         }
      }
   }

   public void onPlayerPrepared(Player p) {
      if (this.enabled()) {
         if (this.initialized.add(p.getUniqueId())) {
            this.list.add(p.getUniqueId());
            this.plugin.messages().action(p, "best-pve.start");
         }
      }
   }

   public void onKill(Player killer) {
      if (this.enabled() && killer != null && this.plugin.game().isAlive(killer.getUniqueId())) {
         if (this.list.add(killer.getUniqueId())) {
            this.plugin.messages().action(killer, "best-pve.readded");
         }
      }
   }

   @Override
   public void tick(long elapsedSeconds) {
      if (this.enabled() && this.plugin.game().state().playing() && !this.plugin.game().paused()) {
         for (PlayerData d : this.plugin.game().participants()) {
            if (d.alive() && this.initialized.add(d.uuid())) {
               this.list.add(d.uuid());
               Player p = Bukkit.getPlayer(d.uuid());
               if (p != null) {
                  this.plugin.messages().action(p, "best-pve.start");
               }
            }
         }

         int interval = this.intervalSeconds();
         if (this.nextRewardSeconds < 0L) {
            this.nextRewardSeconds = elapsedSeconds + interval;
         } else if (elapsedSeconds >= this.nextRewardSeconds) {
            this.nextRewardSeconds = elapsedSeconds + interval;
            double bonusHp = this.heartsGained() * 2.0;
            double capHp = this.maxHearts() * 2.0;

            for (UUID u : new ArrayList<>(this.list)) {
               if (!this.plugin.game().isAlive(u)) {
                  this.list.remove(u);
               } else {
                  Player p = Bukkit.getPlayer(u);
                  if (p != null && p.isOnline()) {
                     AttributeInstance maxAttr = p.getAttribute(Attribute.MAX_HEALTH);
                     if (maxAttr != null) {
                        double newMax = Math.min(capHp, maxAttr.getBaseValue() + bonusHp);
                        maxAttr.setBaseValue(newMax);
                        p.setHealth(Math.min(newMax, p.getHealth() + bonusHp));
                     }

                     this.plugin.messages().action(p, "best-pve.reward", "hearts", String.valueOf(this.heartsGained()));
                  }
               }
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageEvent e) {
      if (e.getEntity() instanceof Player p) {
         if (this.inGame(p.getWorld()) && this.plugin.game().state().playing() && !this.plugin.game().frozen()) {
            if (e.getFinalDamage() > 0.0 && this.list.remove(p.getUniqueId())) {
               this.plugin.messages().action(p, "best-pve.removed", "player", p.getName());
            }
         }
      }
   }

   @Override
   public void reset() {
      this.list.clear();
      this.initialized.clear();
      this.nextRewardSeconds = -1L;
   }
}
