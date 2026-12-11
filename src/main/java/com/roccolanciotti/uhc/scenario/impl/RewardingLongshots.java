package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.util.RewardList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Material;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;

public final class RewardingLongshots extends Scenario {
   public RewardingLongshots(UHCPlugin plugin) {
      super(plugin, "rewarding-longshots", Material.TARGET);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public static final List<String> DEFAULT_REWARDS = List.of("ENCHANTED_GOLDEN_APPLE:1:5", "DIAMOND:1:30", "GOLD_INGOT:4:30", "IRON_INGOT:8:35");

   /** Probabilidad (0-100) de que un tiro largo dé recompensa. */
   public double rewardChancePercent() {
      return Math.max(0.0, Math.min(100.0, this.settings().getDouble("reward-chance-percent", 50.0)));
   }

   public List<String> rewardLines() {
      return this.settings().contains("rewards") ? this.settings().getStringList("rewards") : DEFAULT_REWARDS;
   }

   public double minDistance() {
      return Math.max(5.0, this.settings().getDouble("min-distance", 30.0));
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onProjectileHit(EntityDamageByEntityEvent e) {
      if (e.getEntity() instanceof Player victim) {
         Player var13 = null;
         if (e.getDamager() instanceof Arrow arrow && arrow.getShooter() instanceof Player p) {
            var13 = p;
         } else if (e.getDamager() instanceof Trident trident && trident.getShooter() instanceof Player p) {
            var13 = p;
         }

         if (var13 != null && !var13.equals(victim)) {
            if (this.inGame(var13.getWorld())) {
               if (var13.getWorld().equals(victim.getWorld())) {
                  double distance = var13.getLocation().distance(victim.getLocation());
                  if (!(distance < this.minDistance())) {
                     if (ThreadLocalRandom.current().nextDouble(100.0) >= this.rewardChancePercent()) {
                        return;
                     }

                     RewardList.Entry picked = RewardList.pickWeighted(RewardList.parse(this.rewardLines(), this.plugin.getLogger(), "rewarding-longshots"));
                     if (picked == null) {
                        return;
                     }

                     ItemStack reward = picked.stack();
                     RewardList.give(var13, reward);
                     this.plugin
                        .messages()
                        .action(
                           var13,
                           "rewarding-longshots.reward",
                           "player",
                           var13.getName(),
                           "distance",
                           String.format("%.1f", distance),
                           "reward",
                           reward.getType().name() + " x" + reward.getAmount()
                        );
                  }
               }
            }
         }
      }
   }
}
