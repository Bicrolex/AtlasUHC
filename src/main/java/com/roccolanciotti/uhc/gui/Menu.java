package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.util.ItemBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public abstract class Menu implements InventoryHolder {
   protected final UHCPlugin plugin;
   protected final Player viewer;
   protected final Menu parent;
   private final Map<Integer, Consumer<InventoryClickEvent>> actions = new HashMap<>();
   private Inventory inventory;

   protected Menu(UHCPlugin plugin, Player viewer, Menu parent) {
      this.plugin = plugin;
      this.viewer = viewer;
      this.parent = parent;
   }

   protected abstract int size();

   protected abstract Component title();

   protected abstract void build();

   public final void open() {
      this.inventory = Bukkit.createInventory(this, this.size(), this.title());
      this.actions.clear();
      this.build();
      this.viewer.openInventory(this.inventory);
   }

   public final void refresh() {
      this.inventory.clear();
      this.actions.clear();
      this.build();
   }

   public Menu parent() {
      return this.parent;
   }

   protected void set(int slot, ItemStack item, Consumer<InventoryClickEvent> action) {
      this.inventory.setItem(slot, item);
      if (action != null) {
         this.actions.put(slot, action);
      } else {
         this.actions.remove(slot);
      }
   }

   /**
    * Rellena los huecos: marco de cristal blanco (gris claro) alrededor y cristal gris adentro.
    * Los menús de una sola fila van todos en gris.
    */
   protected void fillEmpty() {
      ItemStack inner = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).name(Component.text(" ")).hideAll().build();
      ItemStack frame = new ItemBuilder(Material.WHITE_STAINED_GLASS_PANE).name(Component.text(" ")).hideAll().build();
      int size = this.inventory.getSize();
      int rows = size / 9;

      for (int i = 0; i < size; i++) {
         if (this.inventory.getItem(i) == null) {
            int row = i / 9;
            int col = i % 9;
            boolean border = rows >= 3 && (row == 0 || row == rows - 1 || col == 0 || col == 8);
            this.inventory.setItem(i, border ? frame : inner);
         }
      }
   }

   /** Casilleros de adentro del marco: 7 por fila, sin la primera ni la última fila. */
   protected static int[] innerSlots(int size) {
      int rows = size / 9;
      int inner = Math.max(1, rows - 2);
      int[] out = new int[inner * 7];
      for (int r = 0; r < inner; r++) {
         for (int c = 0; c < 7; c++) {
            out[r * 7 + c] = (r + 1) * 9 + c + 1;
         }
      }

      return out;
   }

   /**
    * Para mostrar "count" ítems adentro del marco: llena fila por fila y la última fila,
    * si queda incompleta, va centrada.
    */
   protected static int[] centeredSlots(int size, int count) {
      int[] inner = innerSlots(size);
      int n = Math.min(count, inner.length);
      int[] out = new int[n];
      int full = n / 7;
      int rest = n % 7;
      for (int i = 0; i < full * 7; i++) {
         out[i] = inner[i];
      }

      int[] cols = switch (rest) {
         case 1 -> new int[]{3};
         case 2 -> new int[]{2, 4};
         case 3 -> new int[]{2, 3, 4};
         case 4 -> new int[]{1, 2, 4, 5};
         case 5 -> new int[]{1, 2, 3, 4, 5};
         case 6 -> new int[]{0, 1, 2, 4, 5, 6};
         default -> new int[0];
      };
      for (int i = 0; i < rest; i++) {
         out[full * 7 + i] = inner[full * 7 + cols[i]];
      }

      return out;
   }

   void click(InventoryClickEvent e) {
      Consumer<InventoryClickEvent> a = this.actions.get(e.getRawSlot());
      if (a != null) {
         a.accept(e);
      }
   }

   public boolean allowBottomInventoryClick() {
      return false;
   }

   public void onBottomClick(InventoryClickEvent e) {
   }

   public void onDrag(InventoryDragEvent e) {
   }

   @NotNull
   public Inventory getInventory() {
      return this.inventory;
   }
}
