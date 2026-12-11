package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Diamond Limit: cada jugador puede sacar como máximo X diamantes minando.
 * Por cada kill se ganan diamantes extra (kill-reward) que no cuentan para el límite.
 */
public final class DiamondLimit extends Scenario {
   private final Map<UUID, Integer> mined = new HashMap<>();

   public DiamondLimit(UHCPlugin plugin) {
      super(plugin, "diamond-limit", Material.DIAMOND_ORE);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   @Override
   public void reset() {
      this.mined.clear();
   }

   public int limit() {
      return Math.max(0, Math.min(1000, this.settings().getInt("limit", 16)));
   }

   /** Diamantes que recibe quien mata a otro jugador (0 = sin recompensa). No cuentan para el límite. */
   public int killReward() {
      return Math.max(0, Math.min(64, this.settings().getInt("kill-reward", 4)));
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onKill(PlayerDeathEvent e) {
      Player killer = e.getPlayer().getKiller();
      int reward = this.killReward();
      if (reward > 0 && killer != null && !killer.equals(e.getPlayer()) && this.inGame(killer.getWorld()) && this.plugin.game().isAlive(killer.getUniqueId())) {
         killer.getInventory().addItem(new ItemStack(Material.DIAMOND, reward)).values()
            .forEach(rest -> killer.getWorld().dropItemNaturally(killer.getLocation(), rest));
         this.plugin.messages().action(killer, "diamond-limit.kill-reward", "amount", String.valueOf(reward));
      }
   }

   public int mined(UUID u) {
      return this.mined.getOrDefault(u, 0);
   }

   /**
    * Cuántos diamantes de este drop puede quedarse el jugador (el resto se pierde).
    * Avisa cuánto lleva y cuando llega al límite.
    */
   public int allow(Player p, int amount) {
      int have = this.mined(p.getUniqueId());
      int limit = this.limit();
      int give = Math.max(0, Math.min(amount, limit - have));
      if (give > 0) {
         this.mined.put(p.getUniqueId(), have + give);
         this.plugin.messages().action(p, "diamond-limit.progress", "mined", String.valueOf(have + give), "limit", String.valueOf(limit));
         if (have + give >= limit) {
            this.plugin.messages().action(p, "diamond-limit.reached", "limit", String.valueOf(limit));
         }
      } else {
         this.plugin.messages().action(p, "diamond-limit.blocked", "limit", String.valueOf(limit));
      }

      return give;
   }
}
