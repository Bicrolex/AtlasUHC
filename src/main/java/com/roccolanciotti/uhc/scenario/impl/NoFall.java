package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

public final class NoFall extends Scenario {
   public NoFall(UHCPlugin plugin) {
      super(plugin, "no-fall", Material.FEATHER);
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onFallDamage(EntityDamageEvent e) {
      if (e.getEntity() instanceof Player p && e.getCause() == DamageCause.FALL && this.inGame(p.getWorld())) {
         e.setCancelled(true);
      }
   }
}
