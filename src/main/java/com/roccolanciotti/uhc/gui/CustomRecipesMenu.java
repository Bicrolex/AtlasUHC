package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.recipe.CustomRecipe;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public final class CustomRecipesMenu extends Menu {
   private static final int CONTENT = 21;
   private int page = 0;

   public CustomRecipesMenu(UHCPlugin plugin, Player viewer, Menu parent) {
      super(plugin, viewer, parent);
   }

   @Override
   protected int size() {
      return 45;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().get("menu.customrecipes.title");
   }

   @Override
   protected void build() {
      Messages m = this.plugin.messages();
      List<CustomRecipe> list = this.plugin.customRecipes().all();
      int pages = Math.max(1, (list.size() + 21 - 1) / 21);
      this.page = Math.min(this.page, pages - 1);
      int from = this.page * 21;
      int[] slots = centeredSlots(45, Math.min(list.size() - from, 21));

      for (int i = from; i < Math.min(list.size(), from + 21); i++) {
         CustomRecipe r = list.get(i);
         Material icon = r.result().getType();
         if (icon == null || icon.isAir()) {
            icon = Material.BARRIER;
         }

         ItemBuilder b = new ItemBuilder(icon)
            .name(this.plugin.messages().item("menu.customrecipes.item-name", "name", r.name()))
            .hideAll()
            .lore(
               this.plugin
                  .messages()
                  .itemLines(
                     "menu.customrecipes.item-lore",
                     "id",
                     r.id(),
                     "type",
                     r.type().displayName(),
                     "status",
                     r.enabled() ? m.raw("state.enabled") : m.raw("state.disabled")
                  )
            )
            .glow(r.enabled());
         this.set(slots[i - from], b.build(), e -> {
            if (e.isShiftClick() && e.isLeftClick()) {
               this.plugin.customRecipes().delete(r.id());
               m.send(this.viewer, "menu.customrecipes.deleted", "id", r.id());
               this.refresh();
            } else if (e.isShiftClick() && e.isRightClick()) {
               CustomRecipe dup = this.plugin.customRecipes().duplicate(r.id());
               if (dup != null) {
                  m.send(this.viewer, "menu.customrecipes.duplicated", "id", dup.id());
               }

               this.refresh();
            } else if (e.isRightClick()) {
               this.plugin.customRecipes().toggle(r.id());
               this.refresh();
            } else {
               new RecipeEditorMenu(this.plugin, this.viewer, this, r).open();
            }
         });
      }

      if (this.page > 0) {
         this.set(36, ItemBuilder.head(Heads.ARROW_LEFT).name(m.item("menu.previous")).build(), e -> {
            this.page--;
            this.refresh();
         });
      }

      if (this.page < pages - 1) {
         this.set(44, ItemBuilder.head(Heads.ARROW_RIGHT).name(m.item("menu.next")).build(), e -> {
            this.page++;
            this.refresh();
         });
      }

      this.set(
         40,
         new ItemBuilder(Material.CRAFTING_TABLE).name(m.item("menu.customrecipes.create")).lore(m.itemLines("menu.customrecipes.create-lore")).build(),
         e -> new RecipeEditorMenu(this.plugin, this.viewer, this, null).open()
      );
      boolean global = this.plugin.customRecipes().globalEnabled();
      this.set(42, new ItemBuilder(global ? Material.LIME_DYE : Material.GRAY_DYE)
         .name(com.roccolanciotti.uhc.util.Text.item(global ? "<green><bold>Crafteos custom: ACTIVADOS" : "<red><bold>Crafteos custom: DESACTIVADOS"))
         .lore(
            com.roccolanciotti.uhc.util.Text.item("<gray>Prende o apaga todos los crafteos custom a la vez."),
            com.roccolanciotti.uhc.util.Text.item("<gray>Cada receta también se activa o desactiva"),
            com.roccolanciotti.uhc.util.Text.item("<gray>con clic derecho sobre ella."),
            Component.empty(),
            com.roccolanciotti.uhc.util.Text.item("<yellow>Clic para cambiar")
         )
         .glow(global)
         .build(), e -> {
         this.plugin.customRecipes().setGlobalEnabled(!global);
         this.refresh();
      });
      this.set(38, new ItemBuilder(Material.BARRIER).name(m.item("menu.back")).build(), e -> {
         if (this.parent != null) {
            this.parent.open();
         } else {
            this.viewer.closeInventory();
         }
      });
      this.fillEmpty();
   }
}
