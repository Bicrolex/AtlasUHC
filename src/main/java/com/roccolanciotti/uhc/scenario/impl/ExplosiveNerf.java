package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Material;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

/**
 * Explosive Nerf: carros con TNT, anclas de reaparición, camas (Nether/End) y cristales del End
 * hacen menos daño a los jugadores. La TNT normal y los creepers quedan como en vanilla.
 * Opcional: un máximo de daño por explosión.
 */
public final class ExplosiveNerf extends Scenario {
   public ExplosiveNerf(UHCPlugin plugin) {
      super(plugin, "explosive-nerf", Material.TNT);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public int damagePercent() {
      return Math.max(0, Math.min(100, this.settings().getInt("damage-percent", 0)));
   }

   /** Daño máximo por explosión en corazones (0 = sin máximo). */
   public int maxHearts() {
      return Math.max(0, Math.min(20, this.settings().getInt("max-damage-hearts", 0)));
   }

   /** Solo camas y anclas (explosión de bloque), carros con TNT y cristales del End. La TNT y los creepers quedan vanilla. */
   private boolean nerfed(EntityDamageEvent e) {
      if (e.getCause() == DamageCause.BLOCK_EXPLOSION) {
         // camas en el Nether/End y anclas de reaparición
         return true;
      } else if (e.getCause() == DamageCause.ENTITY_EXPLOSION && e instanceof EntityDamageByEntityEvent ev) {
         Entity d = ev.getDamager();
         return d instanceof ExplosiveMinecart || d instanceof EnderCrystal;
      } else {
         return false;
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageEvent e) {
      if (e.getEntity() instanceof Player p && this.inGame(p.getWorld()) && this.nerfed(e)) {
         double dmg = e.getDamage() * this.damagePercent() / 100.0;
         int max = this.maxHearts();
         if (max > 0) {
            dmg = Math.min(dmg, max * 2.0);
         }

         e.setDamage(dmg);
      }
   }
}
