package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffectType;

public final class EffectsMenu extends Menu {
   private static final int CONTENT = 28;
   private final boolean admin;
   private int page;

   public EffectsMenu(UHCPlugin plugin, Player viewer, Menu parent, boolean admin) {
      super(plugin, viewer, parent);
      this.admin = admin;
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().get(this.admin ? "menu.effects.title-admin" : "menu.effects.title");
   }

   static List<PotionEffectType> effects() {
      List<PotionEffectType> out = new ArrayList<>();
      RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT).forEach(out::add);
      out.sort(Comparator.comparing(t -> t.getKey().getKey()));
      return out;
   }

   private Set<String> disabled() {
      Set<String> out = new HashSet<>();

      for (String d : this.plugin.game().settings().list(Options.POTIONS_DISABLED_EFFECTS)) {
         out.add(d.toLowerCase(Locale.ROOT).replace("minecraft:", ""));
      }

      return out;
   }

   @Override
   protected void build() {
      Messages m = this.plugin.messages();
      List<PotionEffectType> all = effects();
      Set<String> off = this.disabled();
      int pages = Math.max(1, (all.size() + 28 - 1) / 28);
      this.page = Math.min(this.page, pages - 1);
      int from = this.page * 28;
      int[] slots = centeredSlots(54, Math.min(all.size() - from, 28));

      for (int i = from; i < Math.min(all.size(), from + 28); i++) {
         PotionEffectType type = all.get(i);
         String key = type.getKey().getKey();
         boolean enabled = !off.contains(key);
         this.set(slots[i - from], this.icon(m, type, enabled), this.admin ? e -> {
            String error = this.plugin.settings().change(Options.POTIONS_DISABLED_EFFECTS, this.viewer, s -> {
               s.toggleInList(Options.POTIONS_DISABLED_EFFECTS, key);
               return null;
            });
            this.plugin.game().reportChange(this.viewer, Options.POTIONS_DISABLED_EFFECTS, error, false);
            this.refresh();
         } : null);
      }

      if (this.page > 0) {
         this.set(45, ItemBuilder.head(Heads.ARROW_LEFT).name(m.item("menu.previous")).build(), e -> {
            this.page--;
            this.refresh();
         });
      }

      if (this.page < pages - 1) {
         this.set(53, ItemBuilder.head(Heads.ARROW_RIGHT).name(m.item("menu.next")).build(), e -> {
            this.page++;
            this.refresh();
         });
      }

      this.set(49, new ItemBuilder(Material.ARROW).name(m.item("menu.back")).build(), e -> this.parent().open());
      if (this.admin) {
         this.set(47, new ItemBuilder(Material.MILK_BUCKET).name(m.item("menu.effects.enable-all")).build(), e -> {
            String error = this.plugin.settings().change(Options.POTIONS_DISABLED_EFFECTS, this.viewer, s -> {
               s.setList(Options.POTIONS_DISABLED_EFFECTS, List.of());
               return null;
            });
            this.plugin.game().reportChange(this.viewer, Options.POTIONS_DISABLED_EFFECTS, error, false);
            this.refresh();
         });
         this.set(
            51,
            new ItemBuilder(Material.PAPER)
               .name(m.item("menu.effects.info"))
               .lore(m.itemLines("menu.effects.info-lore", "count", String.valueOf(off.size())))
               .build(),
            null
         );
      }

      this.fillEmpty();
   }

   private ItemStack icon(Messages m, PotionEffectType type, boolean enabled) {
      ItemStack item = new ItemStack(enabled ? Material.POTION : Material.GLASS_BOTTLE);
      ItemMeta meta = item.getItemMeta();
      if (enabled && meta instanceof PotionMeta pm) {
         pm.setColor(type.getColor());
      }

      meta.displayName(
         ((TranslatableComponent)Component.translatable(type).color(enabled ? NamedTextColor.GREEN : NamedTextColor.RED))
            .decoration(TextDecoration.ITALIC, false)
      );
      List<Component> lore = new ArrayList<>();
      lore.add(m.item("menu.effects.key", "key", type.getKey().getKey()));
      lore.add(m.item(enabled ? "menu.effects.enabled" : "menu.effects.disabled"));
      if (this.admin) {
         lore.add(m.item("menu.effects.toggle-hint"));
      }

      meta.lore(lore);
      meta.addItemFlags(ItemFlag.values());
      item.setItemMeta(meta);
      return item;
   }
}
