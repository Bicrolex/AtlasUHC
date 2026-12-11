package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;

/**
 * No Bookshelves: las bibliotecas no existen, así que la mesa de encantamientos queda en niveles bajos.
 * No se craftean ni se ponen; las que hay en el mapa (aldeas, fortalezas) sueltan solo libros.
 */
public final class NoBookshelves extends Scenario {
   public NoBookshelves(UHCPlugin plugin) {
      super(plugin, "no-bookshelves", Material.BOOKSHELF);
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onCraft(PrepareItemCraftEvent e) {
      ItemStack result = e.getInventory().getResult();
      if (result != null && result.getType() == Material.BOOKSHELF && this.inGame(e.getView().getPlayer().getWorld())) {
         e.getInventory().setResult(null);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onPlace(BlockPlaceEvent e) {
      if (e.getBlockPlaced().getType() == Material.BOOKSHELF && e.getPlayer().getGameMode() != GameMode.CREATIVE && this.inGame(e.getPlayer().getWorld())) {
         e.setCancelled(true);
         this.plugin.messages().action(e.getPlayer(), "no-bookshelves.blocked");
      }
   }

   /** Con toque de seda tampoco se lleva la biblioteca: suelta los 3 libros. */
   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onBreak(BlockBreakEvent e) {
      if (e.getBlock().getType() == Material.BOOKSHELF && e.getPlayer().getGameMode() != GameMode.CREATIVE && this.inGame(e.getBlock().getWorld())) {
         e.setDropItems(false);
         e.getBlock().getWorld().dropItemNaturally(e.getBlock().getLocation().add(0.5, 0.5, 0.5), new ItemStack(Material.BOOK, 3));
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onPickup(EntityPickupItemEvent e) {
      ItemStack it = e.getItem().getItemStack();
      if (it.getType() == Material.BOOKSHELF && this.inGame(e.getEntity().getWorld())) {
         e.getItem().setItemStack(new ItemStack(Material.BOOK, 3 * it.getAmount()));
      }
   }
}
