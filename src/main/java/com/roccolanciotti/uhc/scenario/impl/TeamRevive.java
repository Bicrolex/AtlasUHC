package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.gui.TeamReviveMenu;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.util.ItemBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;

public final class TeamRevive extends Scenario {
   private final NamespacedKey recipeKey;

   public TeamRevive(UHCPlugin plugin) {
      super(plugin, "team-revive", Material.END_CRYSTAL);
      this.recipeKey = new NamespacedKey(plugin, "revive_crystal");
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public int maxRevivesPerPlayer() {
      return Math.max(1, this.settings().getInt("max-revives-per-player", 1));
   }

   public boolean allowInMeetup() {
      return this.settings().getBoolean("allow-in-meetup", false);
   }

   public int spawnProtectionSeconds() {
      return Math.max(1, this.settings().getInt("spawn-protection-seconds", 10));
   }

   public Material crystalMaterial() {
      String raw = this.settings().getString("material", "END_CRYSTAL");
      Material m = raw == null ? null : Material.matchMaterial(raw.trim().toUpperCase(Locale.ROOT));
      return m != null && !m.isAir() ? m : Material.END_CRYSTAL;
   }

   public ItemStack createCrystal() {
      return new ItemBuilder(this.crystalMaterial())
         .name(this.plugin.messages().item("team-revive.crystal-name"))
         .lore(this.plugin.messages().itemLines("team-revive.crystal-lore"))
         .glow(true)
         .tag(this.plugin.reviveCrystalKey())
         .build();
   }

   public boolean isCrystal(ItemStack item) {
      return ItemBuilder.hasTag(item, this.plugin.reviveCrystalKey());
   }

   public boolean consumeCrystal(Player p) {
      ItemStack main = p.getInventory().getItemInMainHand();
      if (this.isCrystal(main)) {
         if (main.getAmount() <= 1) {
            p.getInventory().setItemInMainHand(null);
         } else {
            main.setAmount(main.getAmount() - 1);
         }

         return true;
      } else {
         ItemStack off = p.getInventory().getItemInOffHand();
         if (this.isCrystal(off)) {
            if (off.getAmount() <= 1) {
               p.getInventory().setItemInOffHand(null);
            } else {
               off.setAmount(off.getAmount() - 1);
            }

            return true;
         } else {
            ItemStack[] contents = p.getInventory().getContents();

            for (int i = 0; i < contents.length; i++) {
               ItemStack it = contents[i];
               if (this.isCrystal(it)) {
                  if (it.getAmount() <= 1) {
                     p.getInventory().setItem(i, null);
                  } else {
                     it.setAmount(it.getAmount() - 1);
                     p.getInventory().setItem(i, it);
                  }

                  return true;
               }
            }

            return false;
         }
      }
   }

   public List<String> recipeShape() {
      return this.settings().getStringList("recipe.shape");
   }

   public Map<Character, Material> recipeIngredients() {
      ConfigurationSection ingSec = this.settings().getConfigurationSection("recipe.ingredients");
      if (ingSec == null) {
         return Map.of();
      } else {
         Map<Character, Material> map = new HashMap<>();

         for (String key : ingSec.getKeys(false)) {
            if (key.length() == 1) {
               String val = ingSec.getString(key, "");
               Material ingMat = Material.matchMaterial(val.trim().toUpperCase(Locale.ROOT));
               if (ingMat != null && !ingMat.isAir()) {
                  map.put(key.charAt(0), ingMat);
               }
            }
         }

         return map;
      }
   }

   public boolean validateRecipe() {
      String rawMat = this.settings().getString("material", "END_CRYSTAL");
      Material mat = rawMat == null ? null : Material.matchMaterial(rawMat.trim().toUpperCase(Locale.ROOT));
      if (mat != null && !mat.isAir()) {
         List<String> shape = this.recipeShape();
         if (!shape.isEmpty() && shape.size() <= 3) {
            ConfigurationSection ingSec = this.settings().getConfigurationSection("recipe.ingredients");
            if (ingSec == null) {
               return false;
            } else {
               Map<Character, Material> map = new HashMap<>();

               for (String key : ingSec.getKeys(false)) {
                  if (key.length() != 1) {
                     return false;
                  }

                  String val = ingSec.getString(key, "");
                  Material ingMat = Material.matchMaterial(val.trim().toUpperCase(Locale.ROOT));
                  if (ingMat == null || ingMat.isAir()) {
                     return false;
                  }

                  map.put(key.charAt(0), ingMat);
               }

               boolean hasChar = false;

               for (String row : shape) {
                  if (row == null || row.isEmpty() || row.length() > 3) {
                     return false;
                  }

                  for (char c : row.toCharArray()) {
                     if (c != ' ') {
                        hasChar = true;
                        if (!map.containsKey(c)) {
                           return false;
                        }
                     }
                  }
               }

               return hasChar;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public void registerRecipe() {
      this.unregisterRecipe();
      if (!this.validateRecipe()) {
         this.plugin.getLogger().warning("[UHC] Receta de team-revive inválida en scenarios.yml.");
      } else {
         ShapedRecipe recipe = new ShapedRecipe(this.recipeKey, this.createCrystal());
         List<String> shape = this.settings().getStringList("recipe.shape");
         recipe.shape(shape.toArray(new String[0]));
         ConfigurationSection ingSec = this.settings().getConfigurationSection("recipe.ingredients");
         if (ingSec != null) {
            for (String key : ingSec.getKeys(false)) {
               char c = key.charAt(0);
               Material ingMat = Material.matchMaterial(ingSec.getString(key, "").trim().toUpperCase(Locale.ROOT));
               if (ingMat != null) {
                  recipe.setIngredient(c, ingMat);
               }
            }
         }

         Bukkit.addRecipe(recipe);
      }
   }

   public void unregisterRecipe() {
      if (Bukkit.getRecipe(this.recipeKey) != null) {
         Bukkit.removeRecipe(this.recipeKey);
      }
   }

   @Override
   public void onEnable() {
      this.registerRecipe();
   }

   @Override
   public void onDisable() {
      this.unregisterRecipe();
      if (this.plugin.game() != null && this.plugin.game().state().running()) {
         this.plugin.game().clearAllPendingTeamRevives();
      }
   }

   public boolean isPhaseAllowed() {
      GameState st = this.plugin.game().state();
      return st != GameState.GRACE && st != GameState.PVP ? st == GameState.MEETUP && this.allowInMeetup() : true;
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onCraft(PrepareItemCraftEvent e) {
      if (e.getRecipe() instanceof ShapedRecipe shaped
         && shaped.getKey().equals(this.recipeKey)
         && (!this.enabled() || e.getViewers().isEmpty() || !this.inGame(((HumanEntity)e.getViewers().get(0)).getWorld()))) {
         e.getInventory().setResult(null);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onInteract(PlayerInteractEvent e) {
      ItemStack item = e.getItem();
      if (this.isCrystal(item)) {
         e.setCancelled(true);
         if (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            Player p = e.getPlayer();
            if (this.enabled() && this.inGame(p.getWorld()) && this.plugin.game().isAlive(p.getUniqueId()) && !this.plugin.game().frozen()) {
               if (!this.isPhaseAllowed()) {
                  this.plugin.messages().send(p, "team-revive.not-in-meetup");
               } else {
                  new TeamReviveMenu(this.plugin, p).open();
               }
            }
         }
      }
   }
}
