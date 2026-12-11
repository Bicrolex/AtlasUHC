package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

public final class Cupid extends Scenario {
   public Cupid(UHCPlugin plugin) {
      super(plugin, "cupid", Material.BOW);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public double healPercent() {
      return Math.max(0.005, this.settings().getDouble("heal-percent", 0.01));
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageByEntityEvent e) {
      if (e.getEntity() instanceof Player victim) {
         Player var12 = null;
         if (e.getDamager() instanceof Arrow arrow && arrow.getShooter() instanceof Player p) {
            var12 = p;
         } else if (e.getDamager() instanceof Trident trident && trident.getShooter() instanceof Player p) {
            var12 = p;
         }

         if (var12 != null && !var12.equals(victim)) {
            GameState st = this.plugin.game().state();
            if (st == GameState.PVP || st == GameState.MEETUP) {
               if (this.inGame(var12.getWorld())) {
                  AttributeInstance maxHealthAttr = var12.getAttribute(Attribute.MAX_HEALTH);
                  double maxHealth = maxHealthAttr != null ? maxHealthAttr.getValue() : 20.0;
                  double healAmount = maxHealth * this.healPercent();
                  double newHealth = Math.min(maxHealth, var12.getHealth() + healAmount);
                  var12.setHealth(newHealth);
               }
            }
         }
      }
   }
}
