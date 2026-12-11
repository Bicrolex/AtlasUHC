package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.PeriodicScenario;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.scenario.ScenarioCategory;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;

public final class ChumpCharity extends Scenario implements PeriodicScenario {
   private long lastHealSecond = -1L;

   public ChumpCharity(UHCPlugin plugin) {
      super(plugin, "chump-charity", Material.GOLDEN_CARROT);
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
      return this.settings().getInt("interval-seconds", 600);
   }

   @Override
   public int periodSeconds() {
      return this.interval();
   }

   public double healAmount() {
      if (this.settings().contains("heal-amount")) {
         return this.settings().getDouble("heal-amount");
      } else {
         return this.settings().contains("heal-hearts") ? this.settings().getInt("heal-hearts") * 2.0 : 8.0;
      }
   }

   @Override
   public void tick(long elapsedSeconds) {
      if (this.plugin.game().state().playing()) {
         int intvl = this.interval();
         if (intvl <= 0) {
            intvl = 600;
         }

         if (this.lastHealSecond < 0L) {
            this.lastHealSecond = elapsedSeconds;
         } else if (elapsedSeconds - this.lastHealSecond >= intvl) {
            this.lastHealSecond = elapsedSeconds;
            Player lowest = null;
            double minHealth = Double.MAX_VALUE;

            for (UUID u : this.plugin.game().aliveUuids()) {
               Player p = Bukkit.getPlayer(u);
               if (p != null && p.isOnline() && this.inGame(p.getWorld())) {
                  double hp = p.getHealth();
                  if (hp < minHealth) {
                     minHealth = hp;
                     lowest = p;
                  }
               }
            }

            if (lowest != null) {
               AttributeInstance maxAttr = lowest.getAttribute(Attribute.MAX_HEALTH);
               double max = maxAttr != null ? maxAttr.getValue() : 20.0;
               double current = lowest.getHealth();
               if (current < max) {
                  double toHeal = Math.min(max - current, this.healAmount());
                  lowest.setHealth(current + toHeal);
                  lowest.playSound(lowest.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.5F);
                  this.plugin.messages().action(lowest, "chump-charity.healed", "amount", String.valueOf((int)(toHeal / 2.0)));
               }
            }
         }
      }
   }

   @Override
   public void reset() {
      this.lastHealSecond = -1L;
   }
}
