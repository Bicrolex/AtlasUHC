package com.roccolanciotti.uhc.listener;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.gui.JoinMenu;
import com.roccolanciotti.uhc.gui.MainMenu;
import com.roccolanciotti.uhc.gui.Menu;
import com.roccolanciotti.uhc.gui.StaffCompass;
import com.roccolanciotti.uhc.gui.StarItem;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.Event.Result;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class LobbyListener implements Listener {
   private final UHCPlugin plugin;

   public LobbyListener(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   private boolean inLobby(Player p) {
      return !this.plugin.worlds().isUhcWorld(p.getWorld());
   }

   private static boolean builder(Player p) {
      return p.hasPermission("uhc.admin") && p.getGameMode() == GameMode.CREATIVE;
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onUseStar(PlayerInteractEvent e) {
      if (e.getHand() == EquipmentSlot.HAND) {
         if (StaffCompass.is(this.plugin, e.getItem())) {
            e.setCancelled(true);
            if (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
               Player p = e.getPlayer();
               if (p.isOp() || p.hasPermission("uhc.admin")) {
                  new com.roccolanciotti.uhc.gui.HostMenu(this.plugin, p, null).open();
               }
            }
         } else if (com.roccolanciotti.uhc.gui.ArenaItem.is(this.plugin, e.getItem())) {
            e.setCancelled(true);
            if (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
               this.plugin.arena().join(e.getPlayer());
            }
         } else if (StarItem.is(this.plugin, e.getItem())) {
            e.setCancelled(true);
            if (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
               Player p = e.getPlayer();
               GameState st = this.plugin.game().state();
               Menu menu = (Menu)(st != GameState.LOBBY && st != GameState.FINISHED ? new JoinMenu(this.plugin, p) : new MainMenu(this.plugin, p, null));
               menu.open();
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onStarClick(InventoryClickEvent e) {
      ItemStack hotbar = e.getHotbarButton() >= 0 ? e.getWhoClicked().getInventory().getItem(e.getHotbarButton()) : null;
      if (StarItem.is(this.plugin, e.getCurrentItem())
         || StarItem.is(this.plugin, e.getCursor())
         || StarItem.is(this.plugin, hotbar)
         || StaffCompass.is(this.plugin, e.getCurrentItem())
         || StaffCompass.is(this.plugin, e.getCursor())
         || StaffCompass.is(this.plugin, hotbar)
         || com.roccolanciotti.uhc.gui.ArenaItem.is(this.plugin, e.getCurrentItem())
         || com.roccolanciotti.uhc.gui.ArenaItem.is(this.plugin, e.getCursor())
         || com.roccolanciotti.uhc.gui.ArenaItem.is(this.plugin, hotbar)) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onStarDrag(InventoryDragEvent e) {
      if (StarItem.is(this.plugin, e.getOldCursor()) || StaffCompass.is(this.plugin, e.getOldCursor()) || com.roccolanciotti.uhc.gui.ArenaItem.is(this.plugin, e.getOldCursor())) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onSwap(PlayerSwapHandItemsEvent e) {
      if (StarItem.is(this.plugin, e.getMainHandItem())
         || StarItem.is(this.plugin, e.getOffHandItem())
         || StaffCompass.is(this.plugin, e.getMainHandItem())
         || StaffCompass.is(this.plugin, e.getOffHandItem())
         || com.roccolanciotti.uhc.gui.ArenaItem.is(this.plugin, e.getMainHandItem())
         || com.roccolanciotti.uhc.gui.ArenaItem.is(this.plugin, e.getOffHandItem())) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onDrop(PlayerDropItemEvent e) {
      ItemStack dropped = e.getItemDrop().getItemStack();
      if (StarItem.is(this.plugin, dropped) || StaffCompass.is(this.plugin, dropped) || com.roccolanciotti.uhc.gui.ArenaItem.is(this.plugin, dropped) || this.inLobby(e.getPlayer()) && !builder(e.getPlayer()) && !this.plugin.kits().editing(e.getPlayer())) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onCraft(PrepareItemCraftEvent e) {
      for (ItemStack it : e.getInventory().getMatrix()) {
         if (StarItem.is(this.plugin, it) || StaffCompass.is(this.plugin, it)) {
            e.getInventory().setResult(null);
            return;
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onBreak(BlockBreakEvent e) {
      if (this.inLobby(e.getPlayer()) && !builder(e.getPlayer())) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onPlace(BlockPlaceEvent e) {
      if (StarItem.is(this.plugin, e.getItemInHand()) || this.inLobby(e.getPlayer()) && !builder(e.getPlayer())) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onInteract(PlayerInteractEvent e) {
      Player p = e.getPlayer();
      if (this.inLobby(p) && !builder(p) && e.getClickedBlock() != null) {
         if (e.getAction() == Action.PHYSICAL || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            e.setUseInteractedBlock(Result.DENY);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onEntityInteract(PlayerInteractEntityEvent e) {
      if (this.inLobby(e.getPlayer()) && !builder(e.getPlayer())) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onPickup(EntityPickupItemEvent e) {
      if (e.getEntity() instanceof Player p && this.inLobby(p) && !builder(p)) {
         e.setCancelled(true);
      }
   }
}
