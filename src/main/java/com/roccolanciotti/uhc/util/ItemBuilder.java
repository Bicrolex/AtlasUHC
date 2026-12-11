package com.roccolanciotti.uhc.util;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

public final class ItemBuilder {
   private final ItemStack stack;
   private final ItemMeta meta;
   private final List<Component> lore = new ArrayList<>();

   public ItemBuilder(Material material) {
      this(material, 1);
   }

   public ItemBuilder(Material material, int amount) {
      this.stack = new ItemStack(material, Math.max(1, Math.min(64, amount)));
      this.meta = this.stack.getItemMeta();
   }

   public ItemBuilder(ItemStack stack) {
      this.stack = stack != null ? stack.clone() : new ItemStack(Material.AIR);
      this.meta = this.stack.getItemMeta();
      if (this.meta != null && this.meta.hasLore() && this.meta.lore() != null) {
         this.lore.addAll(this.meta.lore());
      }
   }

   public ItemBuilder amount(int amount) {
      this.stack.setAmount(Math.max(1, Math.min(64, amount)));
      return this;
   }

   public ItemBuilder name(Component name) {
      if (this.meta != null) {
         this.meta.displayName(name);
      }

      return this;
   }

   public ItemBuilder lore(Component line) {
      this.lore.add(line);
      return this;
   }

   public ItemBuilder lore(Component... lines) {
      if (lines != null) {
         for (Component c : lines) {
            if (c != null) {
               this.lore.add(c);
            }
         }
      }

      return this;
   }

   public ItemBuilder skullOwner(UUID uuid) {
      if (this.meta instanceof SkullMeta sm && uuid != null) {
         sm.setOwningPlayer(Bukkit.getOfflinePlayer(uuid));
      }

      return this;
   }

   /** Cabeza con textura (valor base64 de "textures", como los de minecraft-heads). */
   public static ItemBuilder head(String textureBase64) {
      ItemBuilder b = new ItemBuilder(Material.PLAYER_HEAD);
      return b.texture(textureBase64);
   }

   public ItemBuilder texture(String textureBase64) {
      if (this.meta instanceof SkullMeta sm && textureBase64 != null) {
         try {
            com.destroystokyo.paper.profile.PlayerProfile profile = Bukkit.createProfile(UUID.nameUUIDFromBytes(textureBase64.getBytes(java.nio.charset.StandardCharsets.UTF_8)), "uhc");
            profile.setProperty(new com.destroystokyo.paper.profile.ProfileProperty("textures", textureBase64));
            sm.setPlayerProfile(profile);
         } catch (Throwable ignored) {
         }
      }

      return this;
   }

   public ItemBuilder lore(List<Component> lines) {
      this.lore.addAll(lines);
      return this;
   }

   public ItemBuilder glow(boolean glow) {
      if (this.meta != null && glow) {
         this.meta.setEnchantmentGlintOverride(true);
      }

      return this;
   }

   public ItemBuilder enchant(Enchantment enchantment, int level) {
      if (this.meta != null) {
         this.meta.addEnchant(enchantment, level, true);
      }

      return this;
   }

   public ItemBuilder tag(NamespacedKey key) {
      if (this.meta != null) {
         this.meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte)1);
      }

      return this;
   }

   public ItemBuilder hideAll() {
      if (this.meta != null) {
         this.meta.addItemFlags(ItemFlag.values());
      }

      return this;
   }

   public ItemStack build() {
      if (this.meta != null) {
         if (!this.lore.isEmpty()) {
            this.meta.lore(this.lore);
         }

         this.stack.setItemMeta(this.meta);
      }

      return this.stack;
   }

   public static boolean hasTag(ItemStack item, NamespacedKey key) {
      return item != null && !item.getType().isAir() && item.hasItemMeta()
         ? item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE)
         : false;
   }
}
