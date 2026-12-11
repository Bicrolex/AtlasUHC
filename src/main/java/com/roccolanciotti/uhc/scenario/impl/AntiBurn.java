package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.EnumSet;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

public final class AntiBurn extends Scenario {
   private static final Set<DamageCause> BURN = EnumSet.of(DamageCause.FIRE, DamageCause.FIRE_TICK, DamageCause.LAVA);

   public AntiBurn(UHCPlugin plugin) {
      super(plugin, "anti-burn", Material.MAGMA_CREAM);
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageEvent e) {
      if (e.getEntity() instanceof Item && BURN.contains(e.getCause()) && this.inGame(e.getEntity().getWorld())) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onCombust(EntityCombustEvent e) {
      if (e.getEntity() instanceof Item && this.inGame(e.getEntity().getWorld())) {
         e.setCancelled(true);
      }
   }
}
