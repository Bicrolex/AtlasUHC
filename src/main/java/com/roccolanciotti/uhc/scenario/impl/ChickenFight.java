package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameManager;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;

public final class ChickenFight extends Scenario {
   public ChickenFight(UHCPlugin plugin) {
      super(plugin, "chicken-fight", Material.SADDLE);
   }

   public int maxStack() {
      return Math.max(2, this.settings().getInt("max-stack", 2));
   }

   public boolean requireEmptyHand() {
      return this.settings().getBoolean("require-empty-hand", true);
   }

   public void dismountAll(Player p) {
      if (p != null) {
         if (p.getVehicle() instanceof Player) {
            p.leaveVehicle();
         }

         for (Entity passenger : p.getPassengers()) {
            if (passenger instanceof Player) {
               p.removePassenger(passenger);
            }
         }
      }
   }

   @Override
   public void onDisable() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         this.dismountAll(p);
      }
   }

   @Override
   public void reset() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         this.dismountAll(p);
      }
   }

   private static Entity rootVehicle(Entity e) {
      Entity cur = e;
      int guard = 0;

      while (cur.getVehicle() instanceof Player v && guard++ < 10) {
         cur = v;
      }

      return cur;
   }

   private static Entity topPassenger(Entity e) {
      Entity cur = e;
      int guard = 0;

      while (!cur.getPassengers().isEmpty() && guard++ < 10) {
         Entity next = null;

         for (Entity p : cur.getPassengers()) {
            if (p instanceof Player) {
               next = p;
               break;
            }
         }

         if (next == null) {
            break;
         }

         cur = next;
      }

      return cur;
   }

   private static int stackCount(Entity e) {
      Entity cur = rootVehicle(e);
      int count = 1;

      while (!cur.getPassengers().isEmpty() && count < 20) {
         Entity next = null;

         for (Entity p : cur.getPassengers()) {
            if (p instanceof Player) {
               next = p;
               break;
            }
         }

         if (next == null) {
            break;
         }

         count++;
         cur = next;
      }

      return count;
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onMount(PlayerInteractEntityEvent e) {
      if (e.getHand() == EquipmentSlot.HAND && e.getRightClicked() instanceof Player target) {
         Player var8 = e.getPlayer();
         GameManager g = this.plugin.game();
         if (this.inGame(var8.getWorld()) && g.state().playing() && !g.frozen()) {
            if (g.isAlive(var8.getUniqueId()) && g.isAlive(target.getUniqueId())) {
               if (this.plugin.teams().sameTeam(var8.getUniqueId(), target.getUniqueId())) {
                  if (!this.requireEmptyHand() || var8.getInventory().getItemInMainHand().getType().isAir()) {
                     if (var8.getWorld().equals(target.getWorld()) && !(var8.getLocation().distanceSquared(target.getLocation()) > 9.0)) {
                        Entity rootTarget = rootVehicle(target);
                        Entity rootRider = rootVehicle(var8);
                        if (!rootTarget.equals(rootRider)) {
                           if (stackCount(target) + stackCount(var8) <= this.maxStack()) {
                              Entity top = topPassenger(target);
                              top.addPassenger(var8);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onSneak(PlayerToggleSneakEvent e) {
      if (e.isSneaking()) {
         Player p = e.getPlayer();
         if (p.getVehicle() instanceof Player) {
            p.leaveVehicle();
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onEjectClick(PlayerInteractEvent e) {
      Player p = e.getPlayer();
      if (p.isSneaking()) {
         if (e.getAction() == Action.LEFT_CLICK_AIR || e.getAction() == Action.LEFT_CLICK_BLOCK) {
            for (Entity passenger : p.getPassengers()) {
               if (passenger instanceof Player) {
                  p.removePassenger(passenger);
               }
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onDeath(PlayerDeathEvent e) {
      this.dismountAll(e.getEntity());
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      this.dismountAll(e.getPlayer());
   }

   @EventHandler
   public void onWorldChange(PlayerChangedWorldEvent e) {
      this.dismountAll(e.getPlayer());
   }
}
