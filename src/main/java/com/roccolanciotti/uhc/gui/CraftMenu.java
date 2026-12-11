package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.recipe.CustomRecipe;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class CraftMenu extends Menu {
   private final String requestedRecipe;
   private int selectedIndex = 0;
   private int page = 0;

   public CraftMenu(UHCPlugin plugin, Player viewer, Menu parent, String requestedRecipe) {
      super(plugin, viewer, parent);
      this.requestedRecipe = requestedRecipe;
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().item("menu.craft.title");
   }

   @Override
   protected void build() {
      Messages m = this.plugin.messages();
      List<CraftMenu.CustomCraft> crafts = this.getCrafts();
      if (crafts.isEmpty()) {
         this.set(22, new ItemBuilder(Material.BARRIER).name(Component.text("No hay crafteos disponibles", NamedTextColor.RED)).build(), null);
         this.fillEmpty();
      } else {
         if (this.requestedRecipe != null && !this.requestedRecipe.isBlank()) {
            for (int i = 0; i < crafts.size(); i++) {
               String id = crafts.get(i).id().toLowerCase(Locale.ROOT);
               String filter = this.requestedRecipe.toLowerCase(Locale.ROOT);
               if (id.contains(filter) || filter.contains(id) || crafts.get(i).name().toLowerCase(Locale.ROOT).contains(filter)) {
                  this.selectedIndex = i;
                  this.page = i / 7;
                  break;
               }
            }
         }

         if (this.selectedIndex >= crafts.size()) {
            this.selectedIndex = 0;
         }

         CraftMenu.CustomCraft current = crafts.get(this.selectedIndex);
         int totalPages = Math.max(1, (crafts.size() + 6) / 7);
         this.page = Math.min(this.page, totalPages - 1);
         if (this.page > 0) {
            this.set(0, ItemBuilder.head(Heads.ARROW_LEFT).name(Component.text("◀ Anterior", NamedTextColor.YELLOW)).build(), e -> {
               this.page--;
               this.refresh();
            });
         }

         if ((this.page + 1) * 7 < crafts.size()) {
            this.set(8, ItemBuilder.head(Heads.ARROW_RIGHT).name(Component.text("Siguiente ▶", NamedTextColor.YELLOW)).build(), e -> {
               this.page++;
               this.refresh();
            });
         }

         int[] topSlots = new int[]{1, 2, 3, 4, 5, 6, 7};
         int startIdx = this.page * 7;

         for (int ix = 0; ix < 7 && startIdx + ix < crafts.size(); ix++) {
            int craftIdx = startIdx + ix;
            CraftMenu.CustomCraft craft = crafts.get(craftIdx);
            int slot = topSlots[ix];
            boolean isSel = craftIdx == this.selectedIndex;
            ItemBuilder b = new ItemBuilder(craft.icon().getType())
               .name(Component.text(craft.name(), isSel ? NamedTextColor.YELLOW : NamedTextColor.WHITE, new TextDecoration[]{TextDecoration.BOLD}))
               .lore(
                  this.viewer.hasPermission("uhc.admin")
                     ? List.of(
                        Component.text(craft.active() ? "✔ ACTIVO" : "✖ INACTIVO", craft.active() ? NamedTextColor.GREEN : NamedTextColor.RED),
                        Component.text(isSel ? "▶ Viendo esta receta" : "Click para ver este crafteo", isSel ? NamedTextColor.AQUA : NamedTextColor.YELLOW),
                        Component.text("Clic derecho: activar / desactivar", NamedTextColor.GOLD)
                     )
                     : List.of(
                        Component.text(craft.active() ? "✔ ACTIVO" : "✖ INACTIVO", craft.active() ? NamedTextColor.GREEN : NamedTextColor.RED),
                        Component.text(isSel ? "▶ Viendo esta receta" : "Click para ver este crafteo", isSel ? NamedTextColor.AQUA : NamedTextColor.YELLOW)
                     )
               );
            if (isSel) {
               b.glow(true);
            }

            this.set(slot, b.build(), e -> {
               if (e.isRightClick() && this.viewer.hasPermission("uhc.admin")) {
                  this.toggleCraft(craft);
               }

               this.selectedIndex = craftIdx;
               this.refresh();
            });
         }

         int[] gridSlots = new int[]{19, 20, 21, 28, 29, 30, 37, 38, 39};
         boolean isCustom = current.id().startsWith("custom_");
         boolean isAdmin = this.viewer.hasPermission("uhc.admin");

         for (int ix = 0; ix < 9; ix++) {
            ItemStack ing = current.grid9()[ix];
            int slot = gridSlots[ix];
            if (ing != null && !ing.getType().isAir()) {
               ItemBuilder ingB = new ItemBuilder(ing.clone());
               if (isCustom && isAdmin) {
                  ingB.lore(Component.text("▶ Haz clic para editar en el editor", NamedTextColor.YELLOW));
                  this.set(slot, ingB.build(), e -> {
                     String rId = current.id().substring("custom_".length());
                     CustomRecipe cr = this.plugin.customRecipes().get(rId);
                     if (cr != null) {
                        new RecipeEditorMenu(this.plugin, this.viewer, this, cr).open();
                     }
                  });
               } else {
                  this.set(slot, ingB.build(), e -> this.plugin.messages().send(this.viewer, "menu.craft.viewer-hint"));
               }
            } else {
               ItemBuilder emptyB = new ItemBuilder(Material.LIGHT_GRAY_STAINED_GLASS_PANE).name(Component.text("Vacío", NamedTextColor.DARK_GRAY));
               if (isCustom && isAdmin) {
                  emptyB.lore(Component.text("▶ Haz clic para editar en el editor", NamedTextColor.YELLOW));
                  this.set(slot, emptyB.build(), e -> {
                     String rId = current.id().substring("custom_".length());
                     CustomRecipe cr = this.plugin.customRecipes().get(rId);
                     if (cr != null) {
                        new RecipeEditorMenu(this.plugin, this.viewer, this, cr).open();
                     }
                  });
               } else {
                  this.set(slot, emptyB.build(), e -> this.plugin.messages().send(this.viewer, "menu.craft.viewer-hint"));
               }
            }
         }

         this.set(
            23,
            new ItemBuilder(Material.CRAFTING_TABLE)
               .name(Component.text("Mesa de Crafteo", NamedTextColor.GOLD, new TextDecoration[]{TextDecoration.BOLD}))
               .lore(
                  List.of(
                     Component.text("Receta: " + current.name(), NamedTextColor.GRAY),
                     Component.text(
                        current.active() ? "Estado: Habilitada en la partida" : "Estado: Deshabilitada en la partida",
                        current.active() ? NamedTextColor.GREEN : NamedTextColor.RED
                     ),
                     Component.text("Haz clic para abrir una mesa de crafteo real", NamedTextColor.YELLOW)
                  )
               )
               .build(),
            e -> this.viewer.openWorkbench(null, true)
         );
         this.set(
            24,
            new ItemBuilder(Material.ARROW)
               .name(Component.text("⟶ Crafteo ⟶", NamedTextColor.YELLOW))
               .lore(List.of(Component.text("Haz clic para abrir la mesa de crafteo virtual", NamedTextColor.GRAY)))
               .build(),
            e -> this.viewer.openWorkbench(null, true)
         );
         ItemBuilder resB = new ItemBuilder(current.result().clone());
         if (isCustom && isAdmin) {
            resB.lore(Component.text("▶ Haz clic para editar esta receta en el editor", NamedTextColor.YELLOW));
            this.set(25, resB.build(), e -> {
               String rId = current.id().substring("custom_".length());
               CustomRecipe cr = this.plugin.customRecipes().get(rId);
               if (cr != null) {
                  new RecipeEditorMenu(this.plugin, this.viewer, this, cr).open();
               }
            });
         } else {
            this.set(25, resB.build(), e -> this.plugin.messages().send(this.viewer, "menu.craft.viewer-hint"));
         }

         this.set(
            45,
            new ItemBuilder(Material.BOOK)
               .name(Component.text("Información del Crafteo", NamedTextColor.AQUA, new TextDecoration[]{TextDecoration.BOLD}))
               .lore(current.lore().stream().<Component>map(l -> Component.text(l, NamedTextColor.GRAY)).toList())
               .build(),
            null
         );
         if (this.parent() != null) {
            this.set(49, new ItemBuilder(Material.ARROW).name(m.item("menu.back")).build(), e -> this.parent().open());
         } else {
            this.set(49, new ItemBuilder(Material.BARRIER).name(Component.text("Cerrar", NamedTextColor.RED)).build(), e -> this.viewer.closeInventory());
         }

         this.set(
            50,
            new ItemBuilder(Material.CRAFTING_TABLE).name(m.item("menu.craft.workbench-name")).lore(m.itemLines("menu.craft.workbench-lore")).build(),
            e -> this.viewer.openWorkbench(null, true)
         );
         if (isAdmin) {
            this.set(
               51,
               new ItemBuilder(Material.ANVIL).name(m.item("menu.craft.editor-name")).lore(m.itemLines("menu.craft.editor-lore")).build(),
               e -> new CustomRecipesMenu(this.plugin, this.viewer, this).open()
            );
         }

         this.fillEmpty();
      }
   }

   /** Clic derecho del staff: prende o apaga el crafteo (receta custom, regla o scenario). */
   private void toggleCraft(CraftMenu.CustomCraft craft) {
      String id = craft.id();
      if (id.startsWith("custom_")) {
         this.plugin.customRecipes().toggle(id.substring("custom_".length()));
      } else if (id.equals("golden-head")) {
         boolean now = this.plugin.settings().current().bool(Options.GOLDEN_HEADS);
         this.plugin.settings().change(Options.GOLDEN_HEADS, this.viewer, st -> {
            st.set(Options.GOLDEN_HEADS, !now);
            return null;
         });
      } else if (id.equals("glistering-melon")) {
         this.plugin.rules().setMelonIngots(!this.plugin.rules().melonIngots());
      } else {
         this.plugin.scenarios().set(id, !this.plugin.scenarios().isEnabled(id), this.viewer);
      }

      try {
         this.viewer.playSound(this.viewer.getLocation(), org.bukkit.Sound.UI_BUTTON_CLICK, 0.6F, 1.2F);
      } catch (Throwable ignored) {
      }
   }

   private List<CraftMenu.CustomCraft> getCrafts() {
      List<CraftMenu.CustomCraft> list = new ArrayList<>();
      ItemStack crystalResult = this.plugin.scenarios().teamRevive().createCrystal();
      ItemStack[] crystalGrid = new ItemStack[9];
      List<String> shape = this.plugin.scenarios().teamRevive().recipeShape();
      Map<Character, Material> ingMap = this.plugin.scenarios().teamRevive().recipeIngredients();

      for (int r = 0; r < 3 && r < shape.size(); r++) {
         String row = shape.get(r);

         for (int c = 0; c < 3 && c < row.length(); c++) {
            char ch = row.charAt(c);
            Material m = ingMap.get(ch);
            if (m != null) {
               crystalGrid[r * 3 + c] = new ItemStack(m);
            }
         }
      }

      list.add(
         new CraftMenu.CustomCraft(
            "team-revive",
            "Cristal de Reanimación",
            new ItemStack(this.plugin.scenarios().teamRevive().crystalMaterial()),
            crystalResult,
            crystalGrid,
            this.plugin.scenarios().isEnabled("team-revive"),
            List.of(
               "Permite reanimar a un compañero muerto del mismo equipo.",
               "Requiere que el scenario Team Revive esté activo.",
               "Solo utilizable si el equipo aún tiene jugadores vivos."
            )
         )
      );
      ItemStack headResult = this.plugin.rules().goldenHead();
      ItemStack[] headGrid = new ItemStack[9];

      for (int i = 0; i < 9; i++) {
         if (i == 4) {
            headGrid[i] = new ItemStack(Material.PLAYER_HEAD);
         } else {
            headGrid[i] = new ItemStack(Material.GOLD_INGOT);
         }
      }

      list.add(
         new CraftMenu.CustomCraft(
            "golden-head",
            "Golden Head",
            new ItemStack(Material.PLAYER_HEAD),
            headResult,
            headGrid,
            this.plugin.settings().current().bool(Options.GOLDEN_HEADS),
            List.of("Otorga Regeneración II (10s) y Absorción (2m).", "Rodea una cabeza de jugador con 8 lingotes de oro.", "Regla: Golden Heads.")
         )
      );
      ItemStack[] krenziGrid = new ItemStack[9];
      Arrays.fill(krenziGrid, new ItemStack(Material.REDSTONE_BLOCK));
      list.add(
         new CraftMenu.CustomCraft(
            "krenzinator",
            "Diamante (Krenzinator)",
            new ItemStack(Material.DIAMOND),
            new ItemStack(Material.DIAMOND),
            krenziGrid,
            this.plugin.scenarios().isEnabled("krenzinator"),
            List.of("Permite fabricar 1 diamante usando 9 bloques de redstone.", "Requiere que el scenario Krenzinator esté activo.")
         )
      );
      ItemStack[] melonGrid = new ItemStack[9];
      Arrays.fill(melonGrid, new ItemStack(Material.GOLD_INGOT));
      melonGrid[4] = new ItemStack(Material.MELON_SLICE);
      list.add(
         new CraftMenu.CustomCraft(
            "glistering-melon",
            "Sandía brillante (lingotes)",
            new ItemStack(Material.GLISTERING_MELON_SLICE),
            new ItemStack(Material.GLISTERING_MELON_SLICE),
            melonGrid,
            this.plugin.rules().melonIngots(),
            List.of("Rodea una rodaja de sandía con 8 lingotes de oro.", "Desactivada: se usa la receta vanilla con pepitas.")
         )
      );
      ItemStack[] anvilGrid = new ItemStack[9];
      for (int ix : new int[]{0, 1, 2, 4, 6, 7, 8}) {
         anvilGrid[ix] = new ItemStack(Material.IRON_INGOT);
      }

      list.add(
         new CraftMenu.CustomCraft(
            "light-anvil",
            "Yunque (Light Anvil)",
            new ItemStack(Material.ANVIL),
            new ItemStack(Material.ANVIL),
            anvilGrid,
            this.plugin.scenarios().isEnabled("light-anvil"),
            List.of("Yunque con 7 lingotes de hierro (sin bloques).", "Requiere que el scenario Light Anvil esté activo.")
         )
      );
      if (this.plugin.customRecipes() != null) {
         for (CustomRecipe cr : this.plugin.customRecipes().all()) {
            ItemStack icon = cr.result() != null ? cr.result().clone() : new ItemStack(Material.CRAFTING_TABLE);
            ItemStack[] grid = new ItemStack[9];

            for (int ix = 0; ix < 9; ix++) {
               grid[ix] = cr.grid()[ix] != null ? cr.grid()[ix].clone() : null;
            }

            list.add(
               new CraftMenu.CustomCraft(
                  "custom_" + cr.id(),
                  cr.name(),
                  icon,
                  cr.result() != null ? cr.result().clone() : new ItemStack(Material.AIR),
                  grid,
                  this.plugin.customRecipes().usable(cr),
                  List.of(
                     "Receta personalizada creada por el Administrador.",
                     "Tipo: " + cr.type().name(),
                     "Estado: " + (cr.enabled() ? "Activa" : "Desactivada")
                        + (this.plugin.customRecipes().globalEnabled() ? "" : " (crafteos custom apagados)")
                  )
               )
            );
         }
      }

      return list;
   }

   public record CustomCraft(String id, String name, ItemStack icon, ItemStack result, ItemStack[] grid9, boolean active, List<String> lore) {
   }
}
