package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.util.ItemBuilder;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public final class MainMenu extends Menu {
   public MainMenu(UHCPlugin plugin, Player viewer, Menu parent) {
      super(plugin, viewer, parent);
   }

   @Override
   protected int size() {
      return 9;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().get("menu.main.title");
   }

   @Override
   protected void build() {
      int enabled = this.plugin.scenarios().enabledIds().size();
      this.set(
         3,
         new ItemBuilder(Material.BOOK)
            .name(this.plugin.messages().item("menu.main.scenarios"))
            .lore(this.plugin.messages().itemLines("menu.main.scenarios-lore", "count", String.valueOf(enabled)))
            .build(),
         e -> new ScenariosMenu(this.plugin, this.viewer, this, false).open()
      );
      this.set(
         5,
         new ItemBuilder(Material.COMPARATOR)
            .name(this.plugin.messages().item("menu.main.config"))
            .lore(this.plugin.messages().itemLines("menu.main.config-lore"))
            .build(),
         e -> new ConfigMenu(this.plugin, this.viewer, this, false).open()
      );
      this.fillEmpty();
   }
}
