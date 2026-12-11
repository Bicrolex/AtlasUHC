package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.settings.Options;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.util.Vector;

public final class FireballScenario extends Scenario {
   public FireballScenario(UHCPlugin plugin) {
      super(plugin, "fireball", Material.FIRE_CHARGE);
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onShoot(EntityShootBowEvent e) {
      if (e.getEntity() instanceof Player p) {
         if (this.inGame(p.getWorld())) {
            e.setCancelled(true);
            if (p.getGameMode() != GameMode.CREATIVE) {
               ItemStack consumable = e.getConsumable();
               if (consumable != null) {
                  consumable.subtract(1);
               }

               ItemStack bow = e.getBow();
               if (bow != null && bow.getItemMeta() instanceof Damageable dmg && !this.plugin.scenarios().isEnabled("unbreakable")) {
                  dmg.setDamage(dmg.getDamage() + 1);
                  bow.setItemMeta(dmg);
               }
            }

            Vector dir = p.getEyeLocation().getDirection().normalize().multiply(1.6);
            Fireball fb = (Fireball)p.launchProjectile(Fireball.class, dir);
            fb.setIsIncendiary(false);
            fb.setYield(2.0F);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onFireballHit(ProjectileHitEvent e) {
      if (e.getEntity() instanceof Fireball fb && fb.getShooter() instanceof Player shooter) {
         if (this.inGame(fb.getWorld())) {
            if (e.getHitEntity() instanceof LivingEntity target) {
               if (target instanceof Player victim) {
                  if (this.plugin.game().state().pvpEnabled()) {
                     boolean ff = this.plugin.game().settings().bool(Options.FRIENDLY_FIRE);
                     if (ff || !this.plugin.teams().sameTeam(victim.getUniqueId(), shooter.getUniqueId())) {
                        victim.damage(7.0, shooter);
                     }
                  }
               } else {
                  target.damage(7.0, shooter);
               }
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onFireballExplosionDamage(EntityDamageByEntityEvent e) {
      if (e.getDamager() instanceof Fireball fb && fb.getShooter() instanceof Player && this.inGame(e.getEntity().getWorld()) && e.getDamage() < 6.0) {
         e.setDamage(Math.max(e.getDamage(), 6.0));
      }
   }
}
