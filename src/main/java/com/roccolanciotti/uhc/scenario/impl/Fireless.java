package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.EnumSet;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

public final class Fireless extends Scenario {
   private static final Set<DamageCause> FIRE = EnumSet.of(DamageCause.FIRE, DamageCause.FIRE_TICK, DamageCause.LAVA, DamageCause.HOT_FLOOR);

   public Fireless(UHCPlugin plugin) {
      super(plugin, "fireless", Material.FIRE_CHARGE);
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageEvent e) {
      if (e.getEntity() instanceof Player p && FIRE.contains(e.getCause()) && this.inGame(p.getWorld())) {
         e.setCancelled(true);
         p.setFireTicks(0);
      }
   }
}
