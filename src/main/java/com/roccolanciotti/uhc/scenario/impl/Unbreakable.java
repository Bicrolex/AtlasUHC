package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerItemDamageEvent;

public final class Unbreakable extends Scenario {
   public Unbreakable(UHCPlugin plugin) {
      super(plugin, "unbreakable", Material.ANVIL);
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onItemDamage(PlayerItemDamageEvent e) {
      if (this.inGame(e.getPlayer().getWorld())) {
         e.setCancelled(true);
      }
   }
}
