package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitTask;

/**
 * Cobweb Limit: cada jugador puede LLEVAR como máximo X telarañas en el inventario.
 * Las que sobran no se levantan del suelo, y si las saca de un cofre o las fabrica, se tiran al piso.
 */
public final class CobwebLimit extends Scenario {
   private BukkitTask task;
   private final Map<UUID, Long> lastWarn = new HashMap<>();

   public CobwebLimit(UHCPlugin plugin) {
      super(plugin, "cobweb-limit", Material.COBWEB);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public int limit() {
      return Math.max(0, Math.min(1000, this.settings().getInt("limit", 8)));
   }

   @Override
   public void onEnable() {
      if (this.task == null) {
         this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this::enforceAll, 20L, 20L);
      }
   }

   @Override
   public void onDisable() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }
   }

   @Override
   public void reset() {
      this.lastWarn.clear();
   }

   private boolean applies(Player p) {
      return p.getGameMode() != GameMode.CREATIVE && p.getGameMode() != GameMode.SPECTATOR && this.inGame(p.getWorld());
   }

   private static int count(Player p) {
      int n = 0;
      for (ItemStack it : p.getInventory().getContents()) {
         if (it != null && it.getType() == Material.COBWEB) {
            n += it.getAmount();
         }
      }

      ItemStack cursor = p.getItemOnCursor();
      if (cursor != null && cursor.getType() == Material.COBWEB) {
         n += cursor.getAmount();
      }

      return n;
   }

   private void warn(Player p, int limit) {
      long now = System.currentTimeMillis();
      Long last = this.lastWarn.get(p.getUniqueId());
      if (last == null || now - last > 2000L) {
         this.lastWarn.put(p.getUniqueId(), now);
         this.plugin.messages().action(p, "cobweb-limit.blocked", "limit", String.valueOf(limit));
      }
   }

   /** Si alguien lleva más del límite (cofre, crafteo, etc.), tira lo que sobra al piso. */
   private void enforceAll() {
      if (!this.enabled()) {
         return;
      }

      int limit = this.limit();
      for (Player p : Bukkit.getOnlinePlayers()) {
         if (!this.applies(p)) {
            continue;
         }

         int extra = count(p) - limit;
         if (extra <= 0) {
            continue;
         }

         PlayerInventory inv = p.getInventory();
         ItemStack[] contents = inv.getContents();
         for (int i = contents.length - 1; i >= 0 && extra > 0; i--) {
            ItemStack it = contents[i];
            if (it != null && it.getType() == Material.COBWEB) {
               int take = Math.min(extra, it.getAmount());
               it.setAmount(it.getAmount() - take);
               inv.setItem(i, it.getAmount() <= 0 ? null : it);
               extra -= take;
               Item drop = p.getWorld().dropItem(p.getLocation(), new ItemStack(Material.COBWEB, take));
               drop.setPickupDelay(40);
            }
         }

         this.warn(p, limit);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onPickup(EntityPickupItemEvent e) {
      if (!(e.getEntity() instanceof Player p) || !this.applies(p)) {
         return;
      }

      ItemStack stack = e.getItem().getItemStack();
      if (stack.getType() != Material.COBWEB) {
         return;
      }

      int limit = this.limit();
      int room = limit - count(p);
      if (room >= stack.getAmount()) {
         return;
      }

      e.setCancelled(true);
      this.warn(p, limit);
      if (room > 0) {
         // Levanta solo las que entran en el límite
         p.getInventory().addItem(new ItemStack(Material.COBWEB, room));
         stack.setAmount(stack.getAmount() - room);
         e.getItem().setItemStack(stack);
      }
   }
}
