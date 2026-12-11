package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.scenario.ScenarioCategory;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

public final class Switcheroo extends Scenario {
   public Switcheroo(UHCPlugin plugin) {
      super(plugin, "switcheroo", Material.ENDER_PEARL);
   }

   @Override
   public ScenarioCategory category() {
      return ScenarioCategory.PVP;
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onProjectileHit(EntityDamageByEntityEvent e) {
      if (this.enabled()) {
         if (e.getEntity() instanceof Player victim) {
            if (e.getDamager() instanceof Projectile proj) {
               if (proj.getShooter() instanceof Player shooter) {
                  if (!shooter.equals(victim)) {
                     if (this.inGame(victim.getWorld())) {
                        Location shooterLoc = shooter.getLocation().clone();
                        Location victimLoc = victim.getLocation().clone();
                        shooter.teleport(victimLoc);
                        victim.teleport(shooterLoc);

                        try {
                           shooter.playSound(victimLoc, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0F, 1.0F);
                           victim.playSound(shooterLoc, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0F, 1.0F);
                           shooter.getWorld().spawnParticle(Particle.PORTAL, victimLoc.add(0.0, 1.0, 0.0), 20, 0.5, 0.5, 0.5, 0.1);
                           victim.getWorld().spawnParticle(Particle.PORTAL, shooterLoc.add(0.0, 1.0, 0.0), 20, 0.5, 0.5, 0.5, 0.1);
                        } catch (Throwable var8) {
                        }

                        this.plugin.messages().action(shooter, "scenario.switcheroo.swapped", "player", victim.getName());
                        this.plugin.messages().action(victim, "scenario.switcheroo.swapped", "player", shooter.getName());
                     }
                  }
               }
            }
         }
      }
   }
}
