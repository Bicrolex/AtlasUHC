package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.impl.TeamRevive;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** Editor visual de la receta 3x3 del Cristal de Reanimación (Team Revive). */
public final class RecipeGridMenu extends Menu {
   private static final int[] GRID = new int[]{10, 11, 12, 19, 20, 21, 28, 29, 30};
   private final TeamRevive scenario;
   private final Material[] grid = new Material[9];

   public RecipeGridMenu(UHCPlugin plugin, Player viewer, Menu parent, TeamRevive scenario) {
      super(plugin, viewer, parent);
      this.scenario = scenario;
      this.load();
   }

   private void load() {
      List<String> shape = this.scenario.recipeShape();
      Map<Character, Material> ing = this.scenario.recipeIngredients();
      for (int r = 0; r < 3; r++) {
         String row = r < shape.size() ? shape.get(r) : "";
         for (int c = 0; c < 3; c++) {
            char ch = c < row.length() ? row.charAt(c) : ' ';
            this.grid[r * 3 + c] = ch == ' ' ? null : ing.get(ch);
         }
      }
   }

   private void save() {
      Map<Material, Character> letters = new LinkedHashMap<>();
      char next = 'A';
      List<String> shape = new ArrayList<>();
      int minR = 3, maxR = -1, minC = 3, maxC = -1;
      for (int i = 0; i < 9; i++) {
         if (this.grid[i] != null) {
            minR = Math.min(minR, i / 3);
            maxR = Math.max(maxR, i / 3);
            minC = Math.min(minC, i % 3);
            maxC = Math.max(maxC, i % 3);
         }
      }

      if (maxR < 0) {
         return;
      }

      for (int r = minR; r <= maxR; r++) {
         StringBuilder row = new StringBuilder();
         for (int c = minC; c <= maxC; c++) {
            Material m = this.grid[r * 3 + c];
            if (m == null) {
               row.append(' ');
            } else {
               Character ch = letters.get(m);
               if (ch == null) {
                  ch = next++;
                  letters.put(m, ch);
               }

               row.append(ch);
            }
         }

         shape.add(row.toString());
      }

      ConfigurationSection root = this.plugin.scenarios().file().getConfigurationSection("settings.team-revive");
      if (root == null) {
         root = this.plugin.scenarios().file().createSection("settings.team-revive");
      }

      root.set("recipe", null);
      root.set("recipe.shape", shape);
      for (Map.Entry<Material, Character> e : letters.entrySet()) {
         root.set("recipe.ingredients." + e.getValue(), e.getKey().name());
      }

      this.plugin.scenarios().save();
      if (this.scenario.enabled()) {
         this.scenario.registerRecipe();
      }
   }

   private boolean empty() {
      for (Material m : this.grid) {
         if (m != null) {
            return false;
         }
      }

      return true;
   }

   @Override
   protected int size() {
      return 45;
   }

   @Override
   protected Component title() {
      return Text.parse("<gold>Receta: Cristal de Reanimación</gold>");
   }

   @Override
   public boolean allowBottomInventoryClick() {
      return true;
   }

   @Override
   public void onBottomClick(InventoryClickEvent e) {
      if (e.isShiftClick()) {
         e.setCancelled(true);
         ItemStack it = e.getCurrentItem();
         if (it != null && !it.getType().isAir()) {
            for (int i = 0; i < 9; i++) {
               if (this.grid[i] == null) {
                  this.grid[i] = it.getType();
                  this.save();
                  this.sound(Sound.BLOCK_NOTE_BLOCK_PLING);
                  this.refresh();
                  return;
               }
            }
         }
      }
   }

   @Override
   protected void build() {
      for (int i = 0; i < 9; i++) {
         final int idx = i;
         Material m = this.grid[i];
         ItemStack icon = m != null
            ? new ItemBuilder(m)
               .name(Text.parse("<yellow>" + m.name() + "</yellow>"))
               .lore(Text.parse("<gray>Soltá otro ítem encima para cambiarlo"), Text.parse("<red>Clic sin nada en la mano: vaciar"))
               .build()
            : new ItemBuilder(Material.LIGHT_GRAY_STAINED_GLASS_PANE)
               .name(Text.parse("<gray>Espacio vacío"))
               .lore(Text.parse("<gray>Soltá un ítem acá para ponerlo en la receta"))
               .hideAll()
               .build();
         this.set(GRID[i], icon, e -> this.click(e, idx));
      }

      this.set(23, new ItemBuilder(Material.ARROW).name(Text.parse("<gray>da como resultado")).build(), null);
      this.set(25, this.scenario.createCrystal(), null);
      this.set(
         4,
         new ItemBuilder(Material.BOOK)
            .name(Text.parse("<yellow>¿Cómo se usa?"))
            .lore(
               Text.parse("<gray>Agarrá un ítem de tu inventario y soltalo"),
               Text.parse("<gray>en la grilla, o hacé <white>Shift+clic</white> sobre él."),
               Text.parse("<gray>Tus ítems no se gastan: solo se copian."),
               Text.parse("<gray>Los cambios se guardan al instante.")
            )
            .build(),
         null
      );
      this.set(
         38,
         new ItemBuilder(Material.WATER_BUCKET)
            .name(Text.parse("<aqua>Restaurar receta original"))
            .lore(Text.parse("<gray>Oro en las esquinas, diamantes"), Text.parse("<gray>a los lados y esmeralda al centro."), Text.parse("<yellow>Shift+clic para confirmar"))
            .build(),
         e -> {
            if (e.isShiftClick()) {
               Material g = Material.GOLD_INGOT;
               Material d = Material.DIAMOND;
               Material[] def = new Material[]{g, d, g, d, Material.EMERALD, d, g, d, g};
               System.arraycopy(def, 0, this.grid, 0, 9);
               this.save();
               this.sound(Sound.UI_BUTTON_CLICK);
               this.refresh();
            }
         }
      );
      this.set(40, new ItemBuilder(Material.BARRIER).name(this.plugin.messages().item("menu.back")).build(), e -> {
         if (this.parent != null) {
            this.parent.open();
         } else {
            this.viewer.closeInventory();
         }
      });
      this.fillEmpty();
   }

   private void click(InventoryClickEvent e, int idx) {
      ItemStack cursor = e.getCursor();
      Material chosen = null;
      if (cursor != null && !cursor.getType().isAir()) {
         chosen = cursor.getType();
      } else if (e.getClick() == ClickType.NUMBER_KEY && e.getHotbarButton() >= 0) {
         ItemStack hb = this.viewer.getInventory().getItem(e.getHotbarButton());
         if (hb != null && !hb.getType().isAir()) {
            chosen = hb.getType();
         }
      }

      if (chosen != null) {
         this.grid[idx] = chosen;
         this.sound(Sound.BLOCK_NOTE_BLOCK_PLING);
      } else if (this.grid[idx] != null) {
         this.grid[idx] = null;
         if (this.empty()) {
            this.grid[idx] = Material.EMERALD;
            this.viewer.sendMessage(Text.parse("<red>La receta necesita al menos un ingrediente."));
         }

         this.sound(Sound.BLOCK_DISPENSER_FAIL);
      } else {
         return;
      }

      this.save();
      this.refresh();
   }

   private void sound(Sound s) {
      try {
         this.viewer.playSound(this.viewer.getLocation(), s, 0.7F, 1.3F);
      } catch (Throwable ignored) {
      }
   }
}
