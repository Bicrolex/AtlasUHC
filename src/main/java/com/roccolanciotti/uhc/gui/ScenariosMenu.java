package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.scenario.ScenarioCatalog;
import com.roccolanciotti.uhc.scenario.ScenarioCategory;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public final class ScenariosMenu extends Menu {
   private static final int[] CONTENT_SLOTS = new int[]{
      10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43
   };
   private final boolean admin;
   private ScenarioCategory currentCategory = ScenarioCategory.ALL;
   private boolean onlyActive = false;
   private int page = 0;
   /** Submenú de un grupo (ej. Diamantes): solo muestra sus scenarios. */
   private final com.roccolanciotti.uhc.scenario.impl.ScenarioGroup group;

   public ScenariosMenu(UHCPlugin plugin, Player viewer, Menu parent, boolean admin) {
      this(plugin, viewer, parent, admin, null);
   }

   public ScenariosMenu(UHCPlugin plugin, Player viewer, Menu parent, boolean admin, com.roccolanciotti.uhc.scenario.impl.ScenarioGroup group) {
      super(plugin, viewer, parent);
      this.admin = admin;
      this.group = group;
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().get(this.admin ? "menu.scenarios.title-admin" : "menu.scenarios.title");
   }

   private String name(String id) {
      return this.plugin.messages().plain("scenario." + id + ".name");
   }

   @Override
   protected void build() {
      Messages m = this.plugin.messages();
      boolean mystery = !this.admin && this.plugin.scenarios().isEnabled("mystery-scenarios") && this.plugin.game().state().running();
      if (mystery) {
         this.set(
            22,
            new ItemBuilder(Material.ENDER_EYE)
               .name(m.item("scenario.mystery-scenarios.hidden-title"))
               .lore(m.itemLines("scenario.mystery-scenarios.hidden-lore"))
               .build(),
            null
         );
         this.set(this.admin ? 48 : 49, new ItemBuilder(Material.BARRIER).name(m.item("menu.back")).build(), e -> this.back());
         this.fillEmpty();
         return;
      }

      ScenarioCategory[] categories = ScenarioCategory.values();
      int[] catSlots = new int[]{1, 2, 3, 4, 5, 6};
      List<Scenario> source = this.admin && !this.onlyActive ? this.plugin.scenarios().all() : this.plugin.scenarios().enabledScenarios();
      if (this.group != null) {
         source = new ArrayList<>();
         for (String id : this.group.members()) {
            Scenario member = this.plugin.scenarios().get(id);
            if (member != null) {
               source.add(member);
            }
         }
      } else if (this.admin && !this.onlyActive) {
         // los scenarios de un grupo se muestran dentro de su grupo, no sueltos
         java.util.Set<String> grouped = new java.util.HashSet<>();
         for (Scenario sc : source) {
            if (sc instanceof com.roccolanciotti.uhc.scenario.impl.ScenarioGroup g) {
               grouped.addAll(g.members());
            }
         }

         source.removeIf(sc -> grouped.contains(sc.id()));
      }

      source.sort(Comparator.comparing((Scenario sc) -> !(sc.enabled() || sc instanceof com.roccolanciotti.uhc.scenario.impl.ScenarioGroup g && g.anyEnabled()))
         .thenComparing(sc -> this.name(sc.id())));

      // Sin barra de arriba (categorías y resumen): queda todo enmarcado en cristal y centrado
      List<Scenario> filtered = new ArrayList<>();
      for (Scenario sc : source) {
         if (this.currentCategory == ScenarioCategory.ALL || ScenarioCatalog.category(sc) == this.currentCategory) {
            filtered.add(sc);
         }
      }

      if (filtered.isEmpty()) {
         this.set(22, new ItemBuilder(Material.GRASS_BLOCK).name(m.item("menu.scenarios.vanilla")).lore(m.itemLines("menu.scenarios.vanilla-lore")).build(), null);
      }

      int pageSize = CONTENT_SLOTS.length;
      int totalPages = Math.max(1, (filtered.size() + pageSize - 1) / pageSize);
      this.page = Math.min(this.page, totalPages - 1);
      int startIndex = this.page * pageSize;

      // Centrado: la última fila incompleta queda en el medio
      int onPage = Math.max(0, Math.min(pageSize, filtered.size() - startIndex));
      int[] centered = centeredSlots(54, onPage);
      int[] slots = CONTENT_SLOTS.clone();
      System.arraycopy(centered, 0, slots, 0, centered.length);

      for (int i = 0; i < pageSize; i++) {
         int slot = slots[i];
         int idx = startIndex + i;
         if (idx >= filtered.size() && i >= onPage) {
            continue;
         }
         if (idx < filtered.size()) {
            Scenario sc = filtered.get(idx);
            if (sc instanceof com.roccolanciotti.uhc.scenario.impl.ScenarioGroup g) {
               this.set(slot, this.groupItem(m, g), e -> {
                  new ScenariosMenu(this.plugin, this.viewer, this, this.admin, g).open();
                  this.playClickSound(1.2F);
               });
               continue;
            }

            this.set(slot, this.scenarioItem(m, sc), e -> {
               if (this.admin) {
                  if (e.isRightClick() && sc.isConfigurable()) {
                     sc.openConfigMenu(this.viewer, this);
                     this.playClickSound(1.3F);
                  } else {
                     this.plugin.scenarios().set(sc.id(), !sc.enabled(), this.viewer);
                     this.playClickSound(sc.enabled() ? 1.4F : 0.8F);
                     this.refresh();
                  }
               }
            });
         } else {
            this.set(slot, null, null);
         }
      }

      if (this.page > 0) {
         this.set(45, ItemBuilder.head(Heads.ARROW_LEFT).name(m.item("menu.previous")).build(), e -> {
            this.page--;
            this.playClickSound(1.0F);
            this.refresh();
         });
      }

      if (this.page < totalPages - 1) {
         this.set(53, ItemBuilder.head(Heads.ARROW_RIGHT).name(m.item("menu.next")).build(), e -> {
            this.page++;
            this.playClickSound(1.0F);
            this.refresh();
         });
      }

      if (this.admin) {
         this.set(
            50,
            new ItemBuilder(this.onlyActive ? Material.LIME_DYE : Material.GRAY_DYE)
               .name(m.item(this.onlyActive ? "menu.scenarios.filter-active" : "menu.scenarios.filter-all"))
               .lore(m.itemLines("menu.scenarios.filter-lore"))
               .build(),
            e -> {
               this.onlyActive = !this.onlyActive;
               this.page = 0;
               this.playClickSound(1.1F);
               this.refresh();
            }
         );
      }

      this.set(49, new ItemBuilder(Material.BARRIER).name(m.item("menu.back")).build(), e -> this.back());
      this.fillEmpty();
   }

   private org.bukkit.inventory.ItemStack groupItem(Messages m, com.roccolanciotti.uhc.scenario.impl.ScenarioGroup g) {
      List<Component> lore = new ArrayList<>();
      lore.addAll(m.itemLines("scenario." + g.id() + ".desc"));
      lore.add(Component.empty());
      for (String id : g.members()) {
         boolean on = this.plugin.scenarios().isEnabled(id);
         lore.add(Text.item((on ? "<green>✔ " : "<red>✘ ") + "<white>" + this.name(id)));
      }

      lore.add(Component.empty());
      lore.add(Text.item("<yellow>Click para abrir"));
      return new ItemBuilder(ScenarioCatalog.icon(g)).name(Text.item("<aqua><b>" + this.name(g.id()))).lore(lore).glow(g.anyEnabled()).hideAll().build();
   }

   private org.bukkit.inventory.ItemStack scenarioItem(Messages m, Scenario sc) {
      boolean on = sc.enabled();
      List<Component> lore = new ArrayList<>();
      lore.add(m.item("menu.scenarios.category-line", "category", ScenarioCatalog.category(sc).displayName()));
      lore.add(Component.empty());
      lore.addAll(m.itemLines("scenario." + sc.id() + ".desc"));
      List<String> conflicts = ScenarioCatalog.incompatibleWith(sc.id());
      if (!conflicts.isEmpty() || ScenarioCatalog.needsTeams(sc.id()) || sc.isConfigurable()) {
         lore.add(Component.empty());
      }

      for (String other : conflicts) {
         lore.add(m.item("menu.scenarios.incompatible", "other", this.name(other)));
      }

      if (ScenarioCatalog.needsTeams(sc.id())) {
         lore.add(m.item("menu.scenarios.needs-teams"));
      }

      if (sc.isConfigurable()) {
         lore.add(m.item("menu.scenarios.has-settings"));
      }

      if (this.admin) {
         lore.add(Component.empty());
         lore.add(m.item(on ? "menu.scenarios.state-on" : "menu.scenarios.state-off"));
         lore.add(m.item(on ? "menu.scenarios.click-disable" : "menu.scenarios.click-enable"));
         if (sc.isConfigurable()) {
            lore.add(m.item("menu.scenarios.configure-right"));
         }
      }

      return new ItemBuilder(ScenarioCatalog.icon(sc))
         .name(m.item(on ? "menu.scenarios.item-name-on" : "menu.scenarios.item-name-off", "scenario", this.name(sc.id())))
         .lore(lore)
         .glow(on)
         .hideAll()
         .build();
   }

   private void back() {
      if (this.parent != null) {
         this.parent.open();
      } else {
         this.viewer.closeInventory();
      }
   }

   private void playClickSound(float pitch) {
      try {
         this.viewer.playSound(this.viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.7F, pitch);
      } catch (Throwable var3) {
      }
   }
}
