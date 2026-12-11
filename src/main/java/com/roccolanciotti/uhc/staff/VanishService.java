package com.roccolanciotti.uhc.staff;

import com.roccolanciotti.uhc.UHCPlugin;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class VanishService implements Listener {
   private final UHCPlugin plugin;
   private final Set<UUID> vanished = new HashSet<>();

   public VanishService(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public boolean isVanished(Player p) {
      return this.vanished.contains(p.getUniqueId());
   }

   public void toggle(Player p) {
      if (this.vanished.remove(p.getUniqueId())) {
         for (Player other : Bukkit.getOnlinePlayers()) {
            other.showPlayer(this.plugin, p);
         }

         p.setCollidable(true);
         this.plugin.messages().send(p, "staff.vanish-off");
      } else {
         this.vanished.add(p.getUniqueId());

         for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.hasPermission("uhc.admin")) {
               other.hidePlayer(this.plugin, p);
            }
         }

         p.setCollidable(false);
         this.plugin.messages().send(p, "staff.vanish-on");
      }
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      Player joined = e.getPlayer();
      if (!joined.hasPermission("uhc.admin")) {
         for (UUID u : this.vanished) {
            Player v = Bukkit.getPlayer(u);
            if (v != null) {
               joined.hidePlayer(this.plugin, v);
            }
         }
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      if (this.vanished.remove(e.getPlayer().getUniqueId())) {
         e.getPlayer().setCollidable(true);
      }
   }

   @EventHandler(
      priority = EventPriority.LOW,
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageEvent e) {
      if (e.getEntity() instanceof Player p && this.isVanished(p)) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.LOW,
      ignoreCancelled = true
   )
   public void onTarget(EntityTargetEvent e) {
      if (e.getTarget() instanceof Player p && this.isVanished(p)) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.LOW,
      ignoreCancelled = true
   )
   public void onPickup(EntityPickupItemEvent e) {
      if (e.getEntity() instanceof Player p && this.isVanished(p)) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.LOW,
      ignoreCancelled = true
   )
   public void onDrop(PlayerDropItemEvent e) {
      if (this.isVanished(e.getPlayer())) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.LOW,
      ignoreCancelled = true
   )
   public void onBreak(BlockBreakEvent e) {
      if (this.isVanished(e.getPlayer())) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.LOW,
      ignoreCancelled = true
   )
   public void onPlace(BlockPlaceEvent e) {
      if (this.isVanished(e.getPlayer())) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.LOW
   )
   public void onInteract(PlayerInteractEvent e) {
      if (this.isVanished(e.getPlayer()) && e.getClickedBlock() != null) {
         e.setCancelled(true);
      }
   }
}
