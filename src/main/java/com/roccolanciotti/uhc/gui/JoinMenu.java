package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public final class JoinMenu extends Menu {
   public JoinMenu(UHCPlugin plugin, Player viewer) {
      super(plugin, viewer, null);
   }

   @Override
   protected int size() {
      return 9;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().get("menu.join.title");
   }

   @Override
   protected void build() {
      Messages m = this.plugin.messages();
      this.set(
         1, new ItemBuilder(Material.BOOK).name(m.item("menu.main.scenarios")).build(), e -> new ScenariosMenu(this.plugin, this.viewer, this, false).open()
      );
      if (this.plugin.game().lateJoinOpen()) {
         this.set(3, new ItemBuilder(Material.ENDER_PEARL).name(m.item("menu.join.join")).lore(m.itemLines("menu.join.join-lore")).build(), e -> {
            this.viewer.closeInventory();
            this.plugin.game().lateJoin(this.viewer);
         });
      } else {
         this.set(3, new ItemBuilder(Material.BARRIER).name(m.item("menu.join.closed")).lore(m.itemLines("menu.join.closed-lore")).build(), null);
      }

      if (this.plugin.game().canSpectate(this.viewer)) {
         this.set(
            5,
            new ItemBuilder(Material.SPYGLASS)
               .name(m.item("menu.join.spectate"))
               .lore(m.itemLines(this.viewer.hasPermission("uhc.admin") ? "menu.join.spectate-lore-staff" : "menu.join.spectate-lore"))
               .build(),
            e -> {
               this.viewer.closeInventory();
               this.plugin.game().spectate(this.viewer);
            }
         );
      } else {
         this.set(
            5, new ItemBuilder(Material.GRAY_DYE).name(m.item("menu.join.spectate-closed")).lore(m.itemLines("menu.join.spectate-closed-lore")).build(), null
         );
      }

      this.set(
         7, new ItemBuilder(Material.COMPARATOR).name(m.item("menu.main.config")).build(), e -> new ConfigMenu(this.plugin, this.viewer, this, false).open()
      );
      this.fillEmpty();
   }
}
