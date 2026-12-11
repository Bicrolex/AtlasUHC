package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Ítem del lobby para entrar a la arena de práctica (/arena) con clic derecho. */
public final class ArenaItem {
   public static final int HOTBAR_SLOT = 8;

   private ArenaItem() {
   }

   private static NamespacedKey key(UHCPlugin plugin) {
      return new NamespacedKey(plugin, "arena_item");
   }

   public static ItemStack create(UHCPlugin plugin) {
      return new ItemBuilder(Material.IRON_SWORD)
         .name(plugin.messages().item("arena-item.name"))
         .lore(plugin.messages().itemLines("arena-item.lore"))
         .tag(key(plugin))
         .hideAll()
         .build();
   }

   public static boolean is(UHCPlugin plugin, ItemStack item) {
      return ItemBuilder.hasTag(item, key(plugin));
   }

   public static void remove(UHCPlugin plugin, Player p) {
      ItemStack[] contents = p.getInventory().getContents();
      for (int i = 0; i < contents.length; i++) {
         if (is(plugin, contents[i])) {
            p.getInventory().setItem(i, null);
         }
      }
   }

   /** Solo en el lobby, con la arena habilitada y config arena.lobby-item activado. */
   public static void give(UHCPlugin plugin, Player p) {
      remove(plugin, p);
      if (plugin.kits() != null && plugin.kits().editing(p)) {
         return;
      }

      if (plugin.getConfig().getBoolean("arena.lobby-item", true)
         && plugin.game().state() == GameState.LOBBY
         && plugin.game().settings().bool(Options.ARENA_ENABLED)) {
         StaffCompass.placeSafely(p, HOTBAR_SLOT, create(plugin));
      }
   }
}
