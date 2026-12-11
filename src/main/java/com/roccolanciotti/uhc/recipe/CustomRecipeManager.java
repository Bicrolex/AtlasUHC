package com.roccolanciotti.uhc.recipe;

import com.roccolanciotti.uhc.UHCPlugin;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;

public final class CustomRecipeManager implements Listener {
   private final UHCPlugin plugin;
   private final Map<String, CustomRecipe> recipes = new LinkedHashMap<>();
   private File file;
   private YamlConfiguration yaml;

   public CustomRecipeManager(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public void load() {
      this.file = new File(this.plugin.getDataFolder(), "custom_recipes.yml");
      if (!this.file.exists()) {
         try {
            this.file.getParentFile().mkdirs();
            this.file.createNewFile();
         } catch (IOException var7) {
            this.plugin.getLogger().warning("No se pudo crear custom_recipes.yml: " + var7.getMessage());
         }
      }

      this.yaml = YamlConfiguration.loadConfiguration(this.file);
      this.recipes.clear();
      ConfigurationSection sec = this.yaml.getConfigurationSection("recipes");
      if (sec != null) {
         for (String id : sec.getKeys(false)) {
            ConfigurationSection rSec = sec.getConfigurationSection(id);
            if (rSec != null) {
               try {
                  CustomRecipe r = CustomRecipe.load(id, rSec);
                  this.recipes.put(r.id().toLowerCase(Locale.ROOT), r);
               } catch (Exception var6) {
                  this.plugin.getLogger().warning("Error cargando receta personalizada '" + id + "': " + var6.getMessage());
               }
            }
         }
      }

      this.registerAll();
   }

   public void save() {
      if (this.yaml != null && this.file != null) {
         this.yaml.set("recipes", null);
         ConfigurationSection sec = this.yaml.createSection("recipes");

         for (CustomRecipe r : this.recipes.values()) {
            ConfigurationSection rSec = sec.createSection(r.id());
            r.save(rSec);
         }

         try {
            this.yaml.save(this.file);
         } catch (IOException var5) {
            this.plugin.getLogger().warning("Error guardando custom_recipes.yml: " + var5.getMessage());
         }
      }
   }

   /** Interruptor general de los crafteos custom (config.yml: custom-recipes.enabled). */
   public boolean globalEnabled() {
      return this.plugin.getConfig().getBoolean("custom-recipes.enabled", true);
   }

   public void setGlobalEnabled(boolean on) {
      this.plugin.getConfig().set("custom-recipes.enabled", on);
      this.plugin.saveConfig();
   }

   /** Si la receta se puede craftear ahora (activa y con el interruptor general prendido). */
   public boolean usable(CustomRecipe r) {
      return r != null && r.enabled() && this.globalEnabled();
   }

   public List<CustomRecipe> all() {
      return new ArrayList<>(this.recipes.values());
   }

   public List<CustomRecipe> enabledRecipes() {
      List<CustomRecipe> out = new ArrayList<>();

      for (CustomRecipe r : this.recipes.values()) {
         if (r.enabled()) {
            out.add(r);
         }
      }

      return out;
   }

   public CustomRecipe get(String id) {
      return id == null ? null : this.recipes.get(id.toLowerCase(Locale.ROOT));
   }

   public boolean exists(String id) {
      return id != null && this.recipes.containsKey(id.toLowerCase(Locale.ROOT));
   }

   public void addOrUpdate(CustomRecipe r) {
      if (r != null && r.id() != null) {
         String key = r.id().toLowerCase(Locale.ROOT);
         this.unregisterRecipe(key);
         this.recipes.put(key, r);
         if (r.enabled()) {
            this.registerRecipe(r);
         }

         this.save();
      }
   }

   public boolean delete(String id) {
      if (id == null) {
         return false;
      } else {
         String key = id.toLowerCase(Locale.ROOT);
         this.unregisterRecipe(key);
         boolean removed = this.recipes.remove(key) != null;
         if (removed) {
            this.save();
         }

         return removed;
      }
   }

   public void toggle(String id) {
      CustomRecipe r = this.get(id);
      if (r != null) {
         r.setEnabled(!r.enabled());
         if (r.enabled()) {
            this.registerRecipe(r);
         } else {
            this.unregisterRecipe(r.id());
         }

         this.save();
      }
   }

   public CustomRecipe duplicate(String id) {
      CustomRecipe orig = this.get(id);
      if (orig == null) {
         return null;
      } else {
         String newId = orig.id() + "_copia";
         int counter = 1;

         while (this.recipes.containsKey(newId)) {
            newId = orig.id() + "_copia_" + counter++;
         }

         CustomRecipe copy = orig.cloneWithNewId(newId, orig.name() + " (Copia)");
         this.addOrUpdate(copy);
         return copy;
      }
   }

   public void registerAll() {
      for (CustomRecipe r : this.recipes.values()) {
         if (r.enabled()) {
            this.registerRecipe(r);
         }
      }
   }

   public void unregisterAll() {
      for (CustomRecipe r : this.recipes.values()) {
         this.unregisterRecipe(r.id());
      }
   }

   private NamespacedKey recipeKey(String id) {
      return new NamespacedKey(this.plugin, "custom_" + id.toLowerCase(Locale.ROOT));
   }

   private void registerRecipe(CustomRecipe r) {
      NamespacedKey key = this.recipeKey(r.id());
      if (Bukkit.getRecipe(key) != null) {
         Bukkit.removeRecipe(key);
      }

      ItemStack res = r.result();
      if (res != null && !res.getType().isAir()) {
         try {
            if (r.type() == CustomRecipe.Type.SHAPELESS) {
               if (r.shapelessIngredients().isEmpty()) {
                  return;
               }

               ShapelessRecipe sr = new ShapelessRecipe(key, res);

               for (Material m : r.shapelessIngredients()) {
                  sr.addIngredient(m);
               }

               Bukkit.addRecipe(sr);
            } else {
               if (r.shapedIngredients().isEmpty()) {
                  return;
               }

               Map<Character, Material> charMap = new HashMap<>();
               char nextChar = 'A';
               StringBuilder r1 = new StringBuilder();
               StringBuilder r2 = new StringBuilder();
               StringBuilder r3 = new StringBuilder();

               for (int slot = 0; slot < 9; slot++) {
                  Material m = r.shapedIngredients().get(slot);
                  char c;
                  if (m != null && !m.isAir()) {
                     Character existing = null;

                     for (Entry<Character, Material> e : charMap.entrySet()) {
                        if (e.getValue() == m) {
                           existing = e.getKey();
                           break;
                        }
                     }

                     if (existing != null) {
                        c = existing;
                     } else {
                        c = nextChar++;
                        charMap.put(c, m);
                     }
                  } else {
                     c = ' ';
                  }

                  if (slot < 3) {
                     r1.append(c);
                  } else if (slot < 6) {
                     r2.append(c);
                  } else {
                     r3.append(c);
                  }
               }

               ShapedRecipe shaped = new ShapedRecipe(key, res);
               shaped.shape(new String[]{r1.toString(), r2.toString(), r3.toString()});

               for (Entry<Character, Material> ex : charMap.entrySet()) {
                  shaped.setIngredient(ex.getKey(), ex.getValue());
               }

               Bukkit.addRecipe(shaped);
            }
         } catch (Exception var15) {
            this.plugin.getLogger().warning("Error registrando receta Bukkit '" + r.id() + "': " + var15.getMessage());
         }
      }
   }

   private void unregisterRecipe(String id) {
      NamespacedKey key = this.recipeKey(id);
      if (Bukkit.getRecipe(key) != null) {
         Bukkit.removeRecipe(key);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onPrepareCraft(PrepareItemCraftEvent e) {
      Recipe r = e.getRecipe();
      if (r != null) {
         if (this.plugin.scenarios().isEnabled("barebones") && this.plugin.scenarios().bareBones().isCraftBlocked(r.getResult().getType())) {
            e.getInventory().setResult(null);
         } else {
            NamespacedKey key = null;
            if (r instanceof ShapedRecipe sr) {
               key = sr.getKey();
            } else if (r instanceof ShapelessRecipe slr) {
               key = slr.getKey();
            }

            if (key != null && key.getNamespace().equalsIgnoreCase(this.plugin.getName())) {
               String name = key.getKey();
               if (name.startsWith("custom_")) {
                  String id = name.substring("custom_".length());
                  CustomRecipe cr = this.get(id);
                  if (!this.usable(cr)) {
                     e.getInventory().setResult(null);
                  }
               }
            }
         }
      }
   }
}
