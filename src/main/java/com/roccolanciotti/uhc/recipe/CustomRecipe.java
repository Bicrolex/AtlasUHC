package com.roccolanciotti.uhc.recipe;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;

public final class CustomRecipe {
   private String id;
   private String name;
   private CustomRecipe.Type type;
   private boolean enabled;
   private ItemStack result;
   private final Map<Integer, Material> shapedIngredients = new HashMap<>();
   private final List<Material> shapelessIngredients = new ArrayList<>();

   public CustomRecipe(String id, String name, CustomRecipe.Type type, ItemStack result) {
      this.id = id;
      this.name = name;
      this.type = type;
      this.enabled = true;
      this.result = result;
   }

   public String id() {
      return this.id;
   }

   public void setId(String id) {
      this.id = id;
   }

   public String name() {
      return this.name;
   }

   public void setName(String name) {
      this.name = name;
   }

   public CustomRecipe.Type type() {
      return this.type;
   }

   public void setType(CustomRecipe.Type type) {
      this.type = type;
   }

   public boolean enabled() {
      return this.enabled;
   }

   public void setEnabled(boolean enabled) {
      this.enabled = enabled;
   }

   public ItemStack result() {
      return this.result != null ? this.result.clone() : new ItemStack(Material.AIR);
   }

   public void setResult(ItemStack result) {
      this.result = result != null ? result.clone() : null;
   }

   public Map<Integer, Material> shapedIngredients() {
      return this.shapedIngredients;
   }

   public List<Material> shapelessIngredients() {
      return this.shapelessIngredients;
   }

   public ItemStack[] grid() {
      ItemStack[] items = new ItemStack[9];
      if (this.type == CustomRecipe.Type.SHAPELESS) {
         for (int i = 0; i < Math.min(9, this.shapelessIngredients.size()); i++) {
            Material m = this.shapelessIngredients.get(i);
            if (m != null && m != Material.AIR) {
               items[i] = new ItemStack(m);
            }
         }
      } else {
         for (int ix = 0; ix < 9; ix++) {
            Material m = this.shapedIngredients.get(ix);
            if (m != null && m != Material.AIR) {
               items[ix] = new ItemStack(m);
            }
         }
      }

      return items;
   }

   public CustomRecipe cloneWithNewId(String newId, String newName) {
      CustomRecipe copy = new CustomRecipe(newId, newName, this.type, this.result != null ? this.result.clone() : null);
      copy.enabled = this.enabled;
      copy.shapedIngredients.putAll(this.shapedIngredients);
      copy.shapelessIngredients.addAll(this.shapelessIngredients);
      return copy;
   }

   public static CustomRecipe load(String id, ConfigurationSection sec) {
      String name = sec.getString("name", id);

      CustomRecipe.Type type;
      try {
         type = CustomRecipe.Type.valueOf(sec.getString("type", "SHAPED_3X3").toUpperCase());
      } catch (Exception var13) {
         type = CustomRecipe.Type.SHAPED_3X3;
      }

      boolean enabled = sec.getBoolean("enabled", true);
      ItemStack result = sec.getItemStack("result");
      if (result == null) {
         String matName = sec.getString("result-material", "APPLE");
         Material mat = Material.matchMaterial(matName);
         int amount = sec.getInt("result-amount", 1);
         result = new ItemStack(mat != null ? mat : Material.APPLE, Math.max(1, amount));
      }

      CustomRecipe recipe = new CustomRecipe(id, name, type, result);
      recipe.setEnabled(enabled);
      if (type == CustomRecipe.Type.SHAPELESS) {
         for (String s : sec.getStringList("ingredients")) {
            Material m = Material.matchMaterial(s);
            if (m != null && !m.isAir()) {
               recipe.shapelessIngredients.add(m);
            }
         }
      } else {
         ConfigurationSection grid = sec.getConfigurationSection("grid");
         if (grid != null) {
            for (String key : grid.getKeys(false)) {
               try {
                  int slot = Integer.parseInt(key);
                  Material m = Material.matchMaterial(grid.getString(key, "AIR"));
                  if (m != null && !m.isAir()) {
                     recipe.shapedIngredients.put(slot, m);
                  }
               } catch (NumberFormatException var12) {
               }
            }
         }
      }

      return recipe;
   }

   public void save(ConfigurationSection sec) {
      sec.set("name", this.name);
      sec.set("type", this.type.name());
      sec.set("enabled", this.enabled);
      sec.set("result", this.result);
      if (this.type == CustomRecipe.Type.SHAPELESS) {
         List<String> list = new ArrayList<>();

         for (Material m : this.shapelessIngredients) {
            list.add(m.name());
         }

         sec.set("ingredients", list);
         sec.set("grid", null);
      } else {
         sec.set("ingredients", null);
         ConfigurationSection grid = sec.createSection("grid");

         for (Entry<Integer, Material> e : this.shapedIngredients.entrySet()) {
            grid.set(String.valueOf(e.getKey()), e.getValue().name());
         }
      }
   }

   public static enum Type {
      SHAPED_3X3("Con forma 3x3"),
      SHAPED_2X2("Con forma 2x2"),
      SHAPELESS("Sin forma");

      private final String displayName;

      private Type(String displayName) {
         this.displayName = displayName;
      }

      public String displayName() {
         return this.displayName;
      }
   }
}
