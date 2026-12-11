package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.kit.KitManager;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Vista de un kit (solo mirar): arriba la armadura y la segunda mano, después el inventario
 * y abajo la barra rápida, en las mismas casillas en que se entrega.
 * Clic en el ícono de arriba a la derecha con un ítem en la mano: cambia el ícono del kit.
 */
public final class KitPreviewMenu extends Menu {
   private final KitManager.Kit kit;

   public KitPreviewMenu(UHCPlugin plugin, Player viewer, Menu parent, KitManager.Kit kit) {
      super(plugin, viewer, parent);
      this.kit = kit;
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().get("kits.preview.title", "kit", this.kit.name());
   }

   @Override
   protected void build() {
      Messages m = this.plugin.messages();
      // fila 0: casco, pechera, pantalones, botas, segunda mano
      ItemStack[] a = this.kit.armor();
      this.show(0, a[3]);
      this.show(1, a[2]);
      this.show(2, a[1]);
      this.show(3, a[0]);
      this.show(5, this.kit.offhand());
      // filas 1-3: inventario (casillas 9-35); fila 4: barra rápida (0-8)
      for (int i = 9; i < KitManager.CONTENT_SLOTS; i++) {
         this.show(i, this.kit.contents()[i]);
      }

      for (int i = 0; i < 9; i++) {
         this.show(36 + i, this.kit.contents()[i]);
      }

      this.set(8, new ItemBuilder(this.kit.icon()).name(m.item("kits.preview.icon")).lore(m.itemLines("kits.preview.icon-lore")).hideAll().build(), e -> {
         ItemStack hand = this.viewer.getInventory().getItemInMainHand();
         if (hand != null && !hand.getType().isAir()) {
            this.plugin.kits().setIcon(this.kit, hand.getType());
            m.send(this.viewer, "kits.icon-changed", "kit", this.kit.name());
            KitManager.Kit updated = this.plugin.kits().get(this.kit.name());
            new KitPreviewMenu(this.plugin, this.viewer, this.parent, updated != null ? updated : this.kit).open();
         } else {
            m.send(this.viewer, "kits.icon-hint");
         }
      });
      this.set(49, new ItemBuilder(Material.ARROW).name(m.item("menu.back")).build(), e -> {
         if (this.parent != null) {
            this.parent.open();
         } else {
            this.viewer.closeInventory();
         }
      });
      this.fillEmpty();
   }

   private void show(int slot, ItemStack it) {
      if (it != null && !it.getType().isAir()) {
         this.set(slot, it.clone(), null);
      }
   }
}
