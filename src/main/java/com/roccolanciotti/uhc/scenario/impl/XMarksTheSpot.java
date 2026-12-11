package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.view.AnvilView;

public final class XMarksTheSpot extends Scenario {
   private final NamespacedKey tagKey;

   public XMarksTheSpot(UHCPlugin plugin) {
      super(plugin, "x-marks-the-spot", Material.FILLED_MAP);
      this.tagKey = new NamespacedKey(plugin, "x_marks_target");
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onPrepareAnvil(PrepareAnvilEvent e) {
      AnvilInventory inv = e.getInventory();
      ItemStack first = inv.getItem(0);
      if (first != null && (first.getType() == Material.MAP || first.getType() == Material.FILLED_MAP)) {
         AnvilView view = e.getView();
         String rename = view.getRenameText();
         if (rename != null && !rename.isBlank()) {
            Player target = Bukkit.getPlayerExact(rename.trim());
            if (target != null && target.isOnline() && this.plugin.game().isAlive(target.getUniqueId())) {
               ItemStack res = new ItemBuilder(Material.FILLED_MAP)
                  .name(this.plugin.messages().item("x-marks-the-spot.item-name", "player", target.getName()))
                  .tag(this.tagKey)
                  .build();
               e.setResult(res);
               view.setRepairCost(1);
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onAnvilClick(InventoryClickEvent e) {
      if (e.getInventory().getType() == InventoryType.ANVIL && e.getRawSlot() == 2) {
         ItemStack current = e.getCurrentItem();
         if (current != null && ItemBuilder.hasTag(current, this.tagKey)) {
            if (e.getWhoClicked() instanceof Player p) {
               String rename = e.getView() instanceof AnvilView view ? view.getRenameText() : null;
               Player target = rename != null ? Bukkit.getPlayerExact(rename.trim()) : null;
               if (target == null || !target.isOnline() || !this.plugin.game().isAlive(target.getUniqueId())) {
                  this.plugin.messages().send(p, "x-marks-the-spot.not-found");
                  e.setCancelled(true);
               } else if (target.equals(p)) {
                  this.plugin.messages().send(p, "x-marks-the-spot.cant-target-self");
                  e.setCancelled(true);
               } else {
                  Location loc = target.getLocation();
                  this.plugin
                     .messages()
                     .send(
                        p,
                        "x-marks-the-spot.revealed",
                        "player",
                        target.getName(),
                        "x",
                        String.valueOf(loc.getBlockX()),
                        "y",
                        String.valueOf(loc.getBlockY()),
                        "z",
                        String.valueOf(loc.getBlockZ()),
                        "world",
                        target.getWorld().getName()
                     );
                  e.setCancelled(true);
                  e.getInventory().setItem(0, null);
                  e.getInventory().setItem(1, null);
                  e.getInventory().setItem(2, null);
                  p.setItemOnCursor(new ItemStack(Material.STICK, 1));
                  p.updateInventory();
               }
            }
         }
      }
   }
}
