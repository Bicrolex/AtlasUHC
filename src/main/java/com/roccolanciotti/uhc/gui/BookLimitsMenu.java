package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;

public final class BookLimitsMenu extends Menu {
   private static final int CONTENT = 28;
   private final boolean admin;
   private int page;

   public BookLimitsMenu(UHCPlugin plugin, Player viewer, Menu parent, boolean admin) {
      super(plugin, viewer, parent);
      this.admin = admin;
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().get(this.admin ? "menu.books.title-admin" : "menu.books.title");
   }

   private static List<Enchantment> enchantments() {
      List<Enchantment> out = new ArrayList<>();
      RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).forEach(out::add);
      out.sort(Comparator.comparing(e -> e.getKey().getKey()));
      return out;
   }

   private int limitOf(String key) {
      for (String entry : this.plugin.game().settings().list(Options.TRADES_BOOK_LIMITS)) {
         String[] parts = entry.split(":");
         if (parts.length == 2 && parts[0].trim().toLowerCase(Locale.ROOT).replace("minecraft:", "").equals(key)) {
            try {
               return Integer.parseInt(parts[1].trim());
            } catch (NumberFormatException var6) {
               return -1;
            }
         }
      }

      return -1;
   }

   @Override
   protected void build() {
      Messages m = this.plugin.messages();
      List<Enchantment> all = enchantments();
      int pages = Math.max(1, (all.size() + 28 - 1) / 28);
      this.page = Math.min(this.page, pages - 1);
      int from = this.page * 28;
      int[] slots = centeredSlots(54, Math.min(all.size() - from, 28));
      int global = this.plugin.game().settings().integer(Options.TRADES_MAX_BOOK_LEVEL);

      for (int i = from; i < Math.min(all.size(), from + 28); i++) {
         Enchantment ench = all.get(i);
         String key = ench.getKey().getKey();
         int limit = this.limitOf(key);
         this.set(slots[i - from], this.icon(m, ench, limit, global), this.admin ? e -> this.click(ench, limit, e) : null);
      }

      if (this.page > 0) {
         this.set(45, ItemBuilder.head(Heads.ARROW_LEFT).name(m.item("menu.previous")).build(), e -> {
            this.page--;
            this.refresh();
         });
      }

      if (this.page < pages - 1) {
         this.set(53, ItemBuilder.head(Heads.ARROW_RIGHT).name(m.item("menu.next")).build(), e -> {
            this.page++;
            this.refresh();
         });
      }

      this.set(48, new ItemBuilder(Material.ARROW).name(m.item("menu.back")).build(), e -> this.parent().open());
      this.set(
         50,
         new ItemBuilder(Material.BOOKSHELF).name(m.item("menu.books.global", "value", global == 0 ? m.raw("value.no-limit") : String.valueOf(global))).build(),
         null
      );
      this.fillEmpty();
   }

   private void click(Enchantment ench, int limit, InventoryClickEvent e) {
      String key = ench.getKey().getKey();
      int next;
      if (e.isShiftClick()) {
         next = -1;
      } else if (e.isRightClick()) {
         next = limit <= 1 ? -1 : limit - 1;
      } else {
         next = limit < 0 ? 1 : Math.min(ench.getMaxLevel(), limit + 1);
      }

      String error = this.plugin.settings().change(Options.TRADES_BOOK_LIMITS, this.viewer, s -> {
         List<String> l = new ArrayList<>();

         for (String entry : s.list(Options.TRADES_BOOK_LIMITS)) {
            String name = entry.split(":")[0].trim().toLowerCase(Locale.ROOT).replace("minecraft:", "");
            if (!name.equals(key)) {
               l.add(entry);
            }
         }

         if (next > 0) {
            l.add(key + ":" + next);
         }

         s.setList(Options.TRADES_BOOK_LIMITS, l);
         return null;
      });
      this.plugin.game().reportChange(this.viewer, Options.TRADES_BOOK_LIMITS, error, false);
      this.refresh();
   }

   private ItemStack icon(Messages m, Enchantment ench, int limit, int global) {
      ItemStack item = new ItemStack(Material.ENCHANTED_BOOK);
      EnchantmentStorageMeta meta = (EnchantmentStorageMeta)item.getItemMeta();
      meta.addStoredEnchant(ench, Math.max(1, limit > 0 ? limit : ench.getMaxLevel()), true);
      meta.displayName(ench.description().color(limit > 0 ? NamedTextColor.GOLD : NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false));
      List<Component> lore = new ArrayList<>();
      String value = limit > 0 ? String.valueOf(limit) : m.raw("menu.books.uses-global") + " (" + (global == 0 ? m.raw("value.no-limit") : global) + ")";
      lore.add(m.item("menu.books.limit", "value", value));
      lore.add(m.item("menu.books.vanilla-max", "max", String.valueOf(ench.getMaxLevel())));
      if (this.admin) {
         lore.add(Component.empty());
         lore.addAll(m.itemLines("menu.books.hint"));
      }

      meta.lore(lore);
      meta.addItemFlags(ItemFlag.values());
      item.setItemMeta(meta);
      return item;
   }
}
