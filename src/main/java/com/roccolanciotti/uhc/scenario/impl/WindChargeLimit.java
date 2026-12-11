package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.ProjectileLaunchEvent;

/** Wind Charge Limit: cada jugador puede tirar como máximo X cargas de viento en toda la partida. */
public final class WindChargeLimit extends Scenario {
   private final Map<UUID, Integer> used = new HashMap<>();

   public WindChargeLimit(UHCPlugin plugin) {
      super(plugin, "wind-charge-limit", Material.WIND_CHARGE);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   @Override
   public void reset() {
      this.used.clear();
   }

   public int limit() {
      return Math.max(0, Math.min(1000, this.settings().getInt("limit", 8)));
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onThrow(ProjectileLaunchEvent e) {
      if (e.getEntity() instanceof WindCharge && e.getEntity().getShooter() instanceof Player p
         && p.getGameMode() != GameMode.CREATIVE
         && this.inGame(p.getWorld())) {
         int count = this.used.getOrDefault(p.getUniqueId(), 0);
         int limit = this.limit();
         if (count >= limit) {
            e.setCancelled(true);
            this.plugin.messages().action(p, "wind-charge-limit.blocked", "limit", String.valueOf(limit));
         } else {
            this.used.put(p.getUniqueId(), count + 1);
            this.plugin.messages().action(p, "wind-charge-limit.progress", "used", String.valueOf(count + 1), "limit", String.valueOf(limit));
         }
      }
   }
}
