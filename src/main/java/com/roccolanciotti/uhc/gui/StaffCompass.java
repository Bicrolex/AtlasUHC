package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class StaffCompass {
   public static final int HOTBAR_SLOT = 0;

   private StaffCompass() {
   }

   public static ItemStack create(UHCPlugin plugin) {
      // Brújula de recuperación: WorldEdit usa la brújula común para teletransportar al hacer clic
      return new ItemBuilder(Material.RECOVERY_COMPASS)
         .name(plugin.messages().item("staff-compass.name"))
         .lore(plugin.messages().itemLines("staff-compass.lore"))
         .tag(plugin.staffCompassKey())
         .build();
   }

   public static boolean is(UHCPlugin plugin, ItemStack item) {
      return ItemBuilder.hasTag(item, plugin.staffCompassKey());
   }

   public static void give(UHCPlugin plugin, Player p) {
      if (plugin.kits() != null && plugin.kits().editing(p)) {
         return;
      }

      // Nunca a quien está jugando la partida (se pisaba lo que tenía en esa casilla)
      if (plugin.game().state().running() && plugin.game().isAlive(p.getUniqueId())) {
         return;
      }

      if (p.isOp() || p.hasPermission("uhc.admin")) {
         remove(plugin, p);
         placeSafely(p, 0, create(plugin));
      }
   }

   /**
    * Pone el ítem en esa casilla sin perder lo que había: si estaba ocupada, lo que había
    * se mueve a otra casilla libre (o cae al piso si el inventario está lleno).
    */
   public static void placeSafely(Player p, int slot, ItemStack item) {
      ItemStack old = p.getInventory().getItem(slot);
      p.getInventory().setItem(slot, item);
      if (old != null && !old.getType().isAir()) {
         p.getInventory().addItem(old).values().forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
      }
   }

   public static void remove(UHCPlugin plugin, Player p) {
      ItemStack[] contents = p.getInventory().getContents();

      for (int i = 0; i < contents.length; i++) {
         if (is(plugin, contents[i])) {
            p.getInventory().setItem(i, null);
         }
      }
   }
}
