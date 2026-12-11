package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.scenario.ScenarioCategory;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;

public final class BloodDiamonds extends Scenario {
   public BloodDiamonds(UHCPlugin plugin) {
      super(plugin, "blood-diamonds", Material.DIAMOND);
   }

   @Override
   public ScenarioCategory category() {
      return ScenarioCategory.MINING;
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public void hurt(Player p) {
      double dmg = this.settings().getDouble("damage", 2.0);
      if (dmg > 0.0) {
         p.damage(dmg, DamageSource.builder(DamageType.MAGIC).build());
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onBlockBreak(BlockBreakEvent e) {
      if (this.enabled()) {
         Material mat = e.getBlock().getType();
         if (mat == Material.DIAMOND_ORE || mat == Material.DEEPSLATE_DIAMOND_ORE) {
            Player p = e.getPlayer();
            this.hurt(p);
            this.plugin.messages().action(p, "scenario.blood-diamonds.hurt");

            try {
               p.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, p.getLocation().add(0.0, 1.0, 0.0), 5);
               p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_HURT, 0.8F, 1.0F);
            } catch (Throwable var5) {
            }
         }
      }
   }
}
