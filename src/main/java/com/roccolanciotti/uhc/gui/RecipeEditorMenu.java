package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.recipe.CustomRecipe;
import com.roccolanciotti.uhc.util.ChatPrompt;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.Text;
import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

public final class RecipeEditorMenu extends Menu {
   private static final int[] GRID_SLOTS = new int[]{10, 11, 12, 19, 20, 21, 28, 29, 30};
   private static final Material[] DEFAULT_RESULTS = new Material[]{
      Material.DIAMOND,
      Material.GOLDEN_APPLE,
      Material.ENCHANTED_GOLDEN_APPLE,
      Material.NETHERITE_INGOT,
      Material.BOW,
      Material.SHIELD,
      Material.ARROW,
      Material.ENDER_PEARL
   };
   private final CustomRecipe original;
   private String id;
   private String name;
   private CustomRecipe.Type type;
   private ItemStack result;
   private final Map<Integer, Material> grid = new HashMap<>();

   public RecipeEditorMenu(UHCPlugin plugin, Player viewer, Menu parent, CustomRecipe original) {
      super(plugin, viewer, parent);
      this.original = original;
      if (original != null) {
         this.id = original.id();
         this.name = original.name();
         this.type = original.type();
         this.result = original.result().clone();
         this.grid.putAll(original.shapedIngredients());
         if (this.type == CustomRecipe.Type.SHAPELESS) {
            int s = 0;

            for (Material m : original.shapelessIngredients()) {
               if (s < 9) {
                  this.grid.put(s++, m);
               }
            }
         }
      } else {
         int count = plugin.customRecipes().all().size() + 1;
         this.id = "receta_" + count;
         this.name = "Receta Personalizada " + count;
         this.type = CustomRecipe.Type.SHAPED_3X3;
         this.result = new ItemStack(Material.DIAMOND, 1);
      }
   }

   @Override
   public boolean allowBottomInventoryClick() {
      return true;
   }

   @Override
   public void onBottomClick(InventoryClickEvent e) {
      if (e.isShiftClick()) {
         e.setCancelled(true);
         ItemStack clicked = e.getCurrentItem();
         if (clicked != null && !clicked.getType().isAir()) {
            if (e.isRightClick()) {
               this.result = clicked.clone();
               this.playPitchedSound(this.viewer, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.2F);
               this.plugin.messages().send(this.viewer, "menu.recipeeditor.result-set");
               this.refresh();
            } else {
               int targetSlot = -1;

               for (int i = 0; i < 9; i++) {
                  Material m = this.grid.get(i);
                  if (m == null || m.isAir()) {
                     targetSlot = i;
                     break;
                  }
               }

               if (targetSlot == -1) {
                  targetSlot = 0;
               }

               this.grid.put(targetSlot, clicked.getType());
               this.playPitchedSound(this.viewer, Sound.BLOCK_NOTE_BLOCK_PLING, 1.5F);
               this.refresh();
            }
         }
      }
   }

   @Override
   public void onDrag(InventoryDragEvent e) {
      ItemStack oldCursor = e.getOldCursor();
      if (oldCursor != null && !oldCursor.getType().isAir()) {
         boolean updated = false;

         for (int rawSlot : e.getRawSlots()) {
            for (int i = 0; i < GRID_SLOTS.length; i++) {
               if (GRID_SLOTS[i] == rawSlot) {
                  this.grid.put(i, oldCursor.getType());
                  updated = true;
                  break;
               }
            }

            if (rawSlot == 25) {
               this.result = oldCursor.clone();
               updated = true;
            }
         }

         if (updated) {
            this.playPitchedSound(this.viewer, Sound.BLOCK_NOTE_BLOCK_BELL, 1.2F);
            this.refresh();
         }
      }
   }

   private void playPitchedSound(Player p, Sound sound, float pitch) {
      try {
         p.playSound(p.getLocation(), sound, 0.7F, pitch);
      } catch (Throwable var5) {
      }
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().get("menu.recipeeditor.title");
   }

   @Override
   protected void build() {
      Messages m = this.plugin.messages();

      for (int i = 0; i < 9; i++) {
         int gridIndex = i;
         int guiSlot = GRID_SLOTS[i];
         Material mat = this.grid.get(gridIndex);
         ItemBuilder b;
         if (mat != null && !mat.isAir()) {
            b = new ItemBuilder(mat)
               .name(Component.text(mat.name(), NamedTextColor.YELLOW, new TextDecoration[]{TextDecoration.BOLD}))
               .lore(m.itemLines("menu.recipeeditor.grid-item-lore"));
         } else {
            b = new ItemBuilder(Material.LIGHT_GRAY_STAINED_GLASS_PANE)
               .name(m.item("menu.recipeeditor.grid-empty"))
               .lore(m.itemLines("menu.recipeeditor.grid-empty-lore"));
         }

         this.set(guiSlot, b.build(), e -> {
            Material chosenMat = null;
            ItemStack cursor = e.getCursor();
            if (cursor != null && !cursor.getType().isAir()) {
               chosenMat = cursor.getType();
            } else if (e.getClick() == ClickType.NUMBER_KEY && e.getHotbarButton() >= 0) {
               ItemStack hotbar = this.viewer.getInventory().getItem(e.getHotbarButton());
               if (hotbar != null && !hotbar.getType().isAir()) {
                  chosenMat = hotbar.getType();
               }
            }

            if (chosenMat != null) {
               this.grid.put(gridIndex, chosenMat);
               this.playPitchedSound(this.viewer, Sound.BLOCK_NOTE_BLOCK_PLING, 1.5F);
            } else if (this.grid.containsKey(gridIndex)) {
               this.grid.remove(gridIndex);
               this.playPitchedSound(this.viewer, Sound.BLOCK_DISPENSER_FAIL, 1.2F);
            }

            this.refresh();
         });
      }

      this.set(
         23,
         new ItemBuilder(Material.CRAFTING_TABLE)
            .name(m.item("menu.recipeeditor.type", "type", this.type.displayName()))
            .lore(m.itemLines("menu.recipeeditor.type-lore"))
            .build(),
         e -> {
            this.type = switch (this.type) {
               case SHAPED_3X3 -> CustomRecipe.Type.SHAPED_2X2;
               case SHAPED_2X2 -> CustomRecipe.Type.SHAPELESS;
               case SHAPELESS -> CustomRecipe.Type.SHAPED_3X3;
            };
            this.playPitchedSound(this.viewer, Sound.UI_BUTTON_CLICK, 1.0F);
            this.refresh();
         }
      );
      this.set(24, new ItemBuilder(Material.ARROW).name(m.item("menu.recipeeditor.arrow")).build(), null);
      ItemBuilder resBuilder = new ItemBuilder(this.result != null && !this.result.getType().isAir() ? this.result.getType() : Material.BARRIER)
         .amount(this.result != null ? this.result.getAmount() : 1)
         .name(m.item("menu.recipeeditor.result-title"))
         .lore(
            m.itemLines(
               "menu.recipeeditor.result-lore",
               "material",
               this.result != null ? this.result.getType().name() : "AIR",
               "amount",
               String.valueOf(this.result != null ? this.result.getAmount() : 1)
            )
         );
      if (this.result != null && this.result.hasItemMeta()) {
         Component dn = this.result.getItemMeta().displayName();
         if (dn != null) {
            resBuilder.name(dn);
         }
      }

      this.set(25, resBuilder.build(), e -> {
         ItemStack cursor = e.getCursor();
         if (cursor != null && !cursor.getType().isAir()) {
            this.result = cursor.clone();
            this.playPitchedSound(this.viewer, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.2F);
         } else if (e.getClick() == ClickType.NUMBER_KEY && e.getHotbarButton() >= 0) {
            ItemStack hotbar = this.viewer.getInventory().getItem(e.getHotbarButton());
            if (hotbar != null && !hotbar.getType().isAir()) {
               this.result = hotbar.clone();
               this.playPitchedSound(this.viewer, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.2F);
            }
         } else if (e.isShiftClick()) {
            Material currentMat = this.result != null ? this.result.getType() : Material.DIAMOND;
            int nextIdx = 0;

            for (int i = 0; i < DEFAULT_RESULTS.length; i++) {
               if (DEFAULT_RESULTS[i] == currentMat) {
                  nextIdx = (i + 1) % DEFAULT_RESULTS.length;
                  break;
               }
            }

            int currentAmt = this.result != null ? this.result.getAmount() : 1;
            this.result = new ItemStack(DEFAULT_RESULTS[nextIdx], currentAmt);
            this.playPitchedSound(this.viewer, Sound.UI_BUTTON_CLICK, 1.3F);
         } else if (this.result == null) {
            this.result = new ItemStack(Material.DIAMOND, 1);
         } else if (e.isRightClick()) {
            int next = this.result.getAmount() > 1 ? this.result.getAmount() - 1 : 64;
            this.result.setAmount(next);
            this.playPitchedSound(this.viewer, Sound.UI_BUTTON_CLICK, 0.9F);
         } else {
            int next = this.result.getAmount() < 64 ? this.result.getAmount() + 1 : 1;
            this.result.setAmount(next);
            this.playPitchedSound(this.viewer, Sound.UI_BUTTON_CLICK, 1.1F);
         }

         this.refresh();
      });
      this.set(45, new ItemBuilder(Material.BARRIER).name(m.item("menu.cancel")).build(), e -> {
         if (this.parent != null) {
            this.parent.open();
         } else {
            this.viewer.closeInventory();
         }
      });
      this.set(
         47, new ItemBuilder(Material.LAVA_BUCKET).name(m.item("menu.recipeeditor.clear")).lore(m.itemLines("menu.recipeeditor.clear-lore")).build(), e -> {
            this.grid.clear();
            this.playPitchedSound(this.viewer, Sound.ITEM_BUCKET_EMPTY_LAVA, 1.0F);
            this.refresh();
         }
      );
      this.set(
         48,
         new ItemBuilder(Material.KNOWLEDGE_BOOK).name(m.item("menu.recipeeditor.guide-name")).lore(m.itemLines("menu.recipeeditor.guide-lore")).build(),
         null
      );
      this.set(
         49,
         new ItemBuilder(Material.NAME_TAG)
            .name(m.item("menu.recipeeditor.info-name", "name", this.name))
            .lore(
               m.item("menu.recipeeditor.info-lore", "id", this.id),
               Component.empty(),
               Text.parse("<yellow>Haz clic para renombrar esta receta en el chat.</yellow>")
            )
            .build(),
         e -> {
            this.viewer.closeInventory();
            m.send(this.viewer, "menu.recipeeditor.prompt-rename");
            ChatPrompt.ask(this.viewer, input -> {
               if (input != null && !input.isBlank()) {
                  this.name = input.trim();
                  m.send(this.viewer, "menu.recipeeditor.name-updated", "name", this.name);
               }

               this.open();
            });
         }
      );
      this.set(
         53, new ItemBuilder(Material.EMERALD_BLOCK).name(m.item("menu.recipeeditor.save")).lore(m.itemLines("menu.recipeeditor.save-lore")).build(), e -> {
            if (this.result == null || this.result.getType().isAir()) {
               m.send(this.viewer, "menu.recipeeditor.no-result");
            } else if (this.grid.isEmpty()) {
               m.send(this.viewer, "menu.recipeeditor.no-ingredients");
            } else {
               CustomRecipe saved = new CustomRecipe(this.id, this.name, this.type, this.result);
               if (this.type == CustomRecipe.Type.SHAPELESS) {
                  for (int slot = 0; slot < 9; slot++) {
                     Material matx = this.grid.get(slot);
                     if (matx != null && !matx.isAir()) {
                        saved.shapelessIngredients().add(matx);
                     }
                  }
               } else {
                  saved.shapedIngredients().putAll(this.grid);
               }

               this.plugin.customRecipes().addOrUpdate(saved);
               m.send(this.viewer, "menu.recipeeditor.saved", "name", this.name);
               this.playPitchedSound(this.viewer, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0F);
               if (this.parent != null) {
                  this.parent.open();
               } else {
                  this.viewer.closeInventory();
               }
            }
         }
      );
      this.fillEmpty();
   }
}
