package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class StarItem {
   public static final int HOTBAR_SLOT = 4;

   private StarItem() {
   }

   public static ItemStack create(UHCPlugin plugin) {
      return new ItemBuilder(Material.NETHER_STAR)
         .name(plugin.messages().item("star.name"))
         .lore(plugin.messages().itemLines("star.lore"))
         .tag(plugin.starKey())
         .build();
   }

   public static boolean is(UHCPlugin plugin, ItemStack item) {
      return ItemBuilder.hasTag(item, plugin.starKey());
   }

   public static void remove(UHCPlugin plugin, Player p) {
      ItemStack[] contents = p.getInventory().getContents();

      for (int i = 0; i < contents.length; i++) {
         if (is(plugin, contents[i])) {
            p.getInventory().setItem(i, null);
         }
      }
   }

   public static void give(UHCPlugin plugin, Player p) {
      if (plugin.kits() != null && plugin.kits().editing(p)) {
         return;
      }

      remove(plugin, p);
      StaffCompass.placeSafely(p, 4, create(plugin));
      p.getInventory().setHeldItemSlot(4);
   }
}
