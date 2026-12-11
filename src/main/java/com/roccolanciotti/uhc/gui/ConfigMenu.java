package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Option;
import com.roccolanciotti.uhc.settings.OptionCategory;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.Durations;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

/**
 * Menú de reglas de la partida. Cada categoría muestra arriba un resumen en lenguaje
 * simple de lo que va a pasar (línea de tiempo, cómo se cierra el borde, etc.) y cada
 * opción explica qué significa su valor actual, si no se está usando y cómo cambiarla.
 */
public final class ConfigMenu extends Menu {
   private static final int[] CATEGORY_SLOTS = new int[]{10, 11, 12, 13, 14, 15, 16, 20, 21, 22, 23, 24};
   private static final int[] OPTION_SLOTS_SMALL = new int[]{19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
   /** Categorías con muchas opciones (Partida): cuatro filas. */
   private static final int[] OPTION_SLOTS_BIG = new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};
   private final boolean admin;
   private final OptionCategory category;

   public ConfigMenu(UHCPlugin plugin, Player viewer, Menu parent, boolean admin) {
      this(plugin, viewer, parent, admin, null);
   }

   public ConfigMenu(UHCPlugin plugin, Player viewer, Menu parent, boolean admin, OptionCategory category) {
      super(plugin, viewer, parent);
      this.admin = admin;
      this.category = category;
   }

   @Override
   protected int size() {
      if (this.category == null) {
         return 45;
      } else {
         return this.category.options().size() > 7 ? 54 : 45;
      }
   }

   @Override
   protected Component title() {
      Messages m = this.plugin.messages();
      return this.category != null
         ? m.get(this.admin ? "menu.config.category-title-admin" : "menu.config.category-title", "category", m.plain(this.category.messageKey() + ".name"))
         : m.get(this.admin ? "menu.config.title-admin" : "menu.config.title");
   }

   @Override
   protected void build() {
      if (this.category == null) {
         this.buildCategories();
      } else {
         this.buildOptions();
      }

      this.fillEmpty();
   }

   // ------------------------------------------------------------------ raíz

   private void buildCategories() {
      Messages m = this.plugin.messages();
      GameSettings s = this.plugin.game().settings();
      OptionCategory[] all = java.util.Arrays.stream(OptionCategory.values())
         .filter(c -> c != OptionCategory.MATCH && c != OptionCategory.APPLES && c != OptionCategory.SCULK && c != OptionCategory.POTIONS && c != OptionCategory.VILLAGERS && (!this.admin || c != OptionCategory.HEALING))
         .toArray(OptionCategory[]::new);
      int[] catSlots = centeredSlots(45, Math.min(all.length, 21));

      for (int i = 0; i < all.length && i < catSlots.length; i++) {
         OptionCategory c = all[i];
         ItemBuilder b = new ItemBuilder(c.icon())
            .name(m.item(c.messageKey() + ".name"))
            .lore(m.itemLines(c.messageKey() + ".desc"))
            .lore(Component.empty())
            .hideAll();

         for (Option o : c.options()) {
            b.lore(m.item("menu.config.summary-line", "option", m.plain(o.messageKey() + ".name"), "value", OptionFormat.shortValue(m, s, o)));
         }

         b.lore(Component.empty()).lore(m.item("menu.config.open-category"));
         this.set(catSlots[i], b.build(), e -> new ConfigMenu(this.plugin, this.viewer, this, this.admin, c).open());
      }

      List<Component> quick = new ArrayList<>();
      quick.addAll(this.timeline(s));
      quick.add(Component.empty());
      quick.add(this.line("menu.config.explain-line", "text", this.teamModeText(s)));
      quick.add(this.line("menu.config.explain-line", "text", this.raw("menu.config.border-summary.now", "size", String.valueOf(s.integer(Options.BORDER_INITIAL)))));
      quick.add(this.line("menu.config.explain-line", "text", this.raw("menu.config.border-summary.final", "size", String.valueOf(s.integer(Options.BORDER_FINAL)))));
      if (this.admin) {
         quick.add(Component.empty());
         quick.addAll(m.itemLines("menu.config.live-info-lore"));
      }

      this.set(4, new ItemBuilder(Material.WRITABLE_BOOK).name(m.item("menu.config.quick-summary-name")).lore(quick).hideAll().build(), null);
      if (this.parent() != null) {
         this.set(36, new ItemBuilder(Material.ARROW).name(m.item("menu.back")).build(), e -> this.parent().open());
      }

      if (this.admin) {
         this.set(
            38,
            new ItemBuilder(Material.BOOK).name(m.item("menu.config.open-scenarios")).build(),
            e -> new ScenariosMenu(this.plugin, this.viewer, this, true).open()
         );
         this.set(
            40,
            new ItemBuilder(Material.BOOKSHELF).name(m.item("menu.config.open-presets")).lore(m.itemLines("menu.config.open-presets-lore")).build(),
            e -> new PresetsMenu(this.plugin, this.viewer, this).open()
         );
         this.set(42, new ItemBuilder(Material.LAVA_BUCKET).name(m.item("menu.config.reset")).lore(m.itemLines("menu.config.reset-lore")).build(), e -> {
            if (!e.isShiftClick()) {
               this.plugin.messages().send(this.viewer, "menu.config.reset-confirm");
            } else if (this.plugin.game().state() != GameState.LOBBY) {
               this.plugin.messages().send(this.viewer, "config.reset-lobby-only");
            } else {
               this.plugin.settings().resetToDefaults();
               this.plugin.scenarios().resetToDefaults();
               this.plugin.game().afterChange(Options.BORDER_INITIAL, this.viewer);
               this.plugin.messages().broadcast("config.reset-done", "player", this.viewer.getName());
               this.refresh();
            }
         });
      }
   }

   // ------------------------------------------------------------- categoría

   private void buildOptions() {
      Messages m = this.plugin.messages();
      GameSettings s = this.plugin.game().settings();
      this.set(4, new ItemBuilder(Material.WRITABLE_BOOK).name(m.item("menu.config.summary-name")).lore(this.categorySummary(s)).hideAll().build(), null);
      List<Option> options = this.category.options();

      int[] OPTION_SLOTS = options.size() > OPTION_SLOTS_SMALL.length ? OPTION_SLOTS_BIG : OPTION_SLOTS_SMALL;
      for (int i = 0; i < options.size() && i < OPTION_SLOTS.length; i++) {
         Option o = options.get(i);
         String warn = this.warning(s, o);
         List<Component> lore = new ArrayList<>(m.itemLines(o.messageKey() + ".desc"));
         lore.add(Component.empty());
         if (o.type() == Option.Type.CHOICE) {
            lore.addAll(this.choiceLines(s, o));
         } else {
            lore.add(m.item("menu.config.current", "value", OptionFormat.value(m, s, o)));
            for (String text : this.explain(s, o)) {
               lore.add(this.line("menu.config.explain-line", "text", text));
            }
         }

         if (warn != null) {
            lore.add(Component.empty());
            lore.add(this.line("menu.config.warn", "text", warn));
         }

         lore.add(Component.empty());
         boolean submenu = o == Options.POTIONS_DISABLED_EFFECTS || o == Options.TRADES_BOOK_LIMITS || o == Options.BORDER_JUMPS;
         if (submenu) {
            lore.add(m.item(this.admin ? "menu.config.controls-editor" : "menu.config.hint-submenu-view"));
         } else if (this.admin) {
            lore.addAll(this.controls(m, o));
         } else {
            lore.add(m.item("menu.config.controls-view-only"));
         }

         Material icon = warn != null ? Material.GRAY_DYE : o.icon();
         if (o.type() == Option.Type.BOOL && warn == null) {
            icon = s.bool(o) ? o.icon() : Material.GRAY_DYE;
         }

         ItemBuilder b = new ItemBuilder(icon)
            .name(m.item("menu.config.item-name-value", "option", m.plain(o.messageKey() + ".name"), "value", OptionFormat.shortValue(m, s, o)))
            .lore(lore)
            .glow(o.type() == Option.Type.BOOL && s.bool(o) && warn == null)
            .hideAll();
         this.set(OPTION_SLOTS[i], b.build(), !submenu && !this.admin ? null : e -> this.click(o, e));
      }


      this.set(this.size() - 5, new ItemBuilder(Material.ARROW).name(m.item("menu.back")).build(), e -> this.parent().open());
   }

   /** Acceso directo a Love at First Sight desde Configuración » Combate. */
   private void loveShortcut(Messages m) {
      com.roccolanciotti.uhc.scenario.Scenario love = this.plugin.scenarios().get("love-at-first-sight");
      if (love == null) {
         return;
      }

      boolean on = love.enabled();
      List<Component> lore = new ArrayList<>(m.itemLines("scenario.love-at-first-sight.desc"));
      lore.add(Component.empty());
      lore.add(m.item(on ? "menu.scenarios.state-on" : "menu.scenarios.state-off"));
      if (this.admin) {
         lore.add(m.item(on ? "menu.scenarios.click-disable" : "menu.scenarios.click-enable"));
         lore.add(m.item("menu.scenarios.configure-right"));
      }

      this.set(
         this.size() - 1,
         new ItemBuilder(Material.POPPY)
            .name(m.item(on ? "menu.scenarios.item-name-on" : "menu.scenarios.item-name-off", "scenario", m.plain("scenario.love-at-first-sight.name")))
            .lore(lore)
            .glow(on)
            .hideAll()
            .build(),
         !this.admin ? null : e -> {
            if (e.isRightClick()) {
               love.openConfigMenu(this.viewer, this);
            } else {
               this.plugin.scenarios().set(love.id(), !love.enabled(), this.viewer);
               this.refresh();
            }
         }
      );
   }

   private List<Component> controls(Messages m, Option o) {
      List<Component> out = new ArrayList<>();
      switch (o.type()) {
         case BOOL:
            out.add(m.item("menu.config.controls-bool"));
            break;
         case CHOICE:
            out.add(m.item("menu.config.controls-choice"));
            break;
         case INT:
         case DOUBLE:
         case DURATION:
            out.add(m.item("menu.config.controls-number", "step", this.stepText(m, o, 1)));
            out.add(m.item("menu.config.controls-number-shift", "big", this.stepText(m, o, 10)));
            break;
         default:
            out.add(m.item("menu.config.hint-list"));
      }

      return out;
   }

   private String stepText(Messages m, Option o, int mult) {
      double step = o.step() * mult;
      if (o.type() == Option.Type.DURATION) {
         return Durations.display((int)step);
      } else {
         String num = step == Math.rint(step) ? String.valueOf((long)step) : String.format(Locale.ROOT, "%.1f", step);
         String key = "unit." + o.key();
         String unit = m.raw(key);
         return num + (unit.equals(key) ? "" : unit);
      }
   }

   private List<Component> choiceLines(GameSettings s, Option o) {
      Messages m = this.plugin.messages();
      List<Component> out = new ArrayList<>();
      String current = s.choice(o);
      for (String c : o.choices()) {
         String lc = c.toLowerCase(Locale.ROOT);
         String name = m.raw("value.choice." + lc);
         String descKey = "menu.config.choice-desc." + o.key() + "." + lc;
         String desc = m.raw(descKey);
         if (desc.equals(descKey)) {
            desc = "";
         }

         if (desc.isEmpty()) {
            out.add(c.equals(current) ? Text.item("<green>▶ " + Text.escape(name)) : Text.item("<dark_gray>   " + Text.escape(name)));
         } else {
            out.add(m.item(c.equals(current) ? "menu.config.choice-current" : "menu.config.choice-other", "name", name, "desc", desc));
         }
      }

      for (String text : this.explain(s, o)) {
         out.add(this.line("menu.config.explain-line", "text", text));
      }

      return out;
   }

   // --------------------------------------------------------------- textos

   private String raw(String key, String... placeholders) {
      String v = this.plugin.messages().raw(key);
      for (int i = 0; i + 1 < placeholders.length; i += 2) {
         v = v.replace("{" + placeholders[i] + "}", placeholders[i + 1]);
      }

      return v;
   }

   private Component line(String key, String... placeholders) {
      return this.plugin.messages().item(key, placeholders);
   }

   private static String hearts(double hp) {
      double h = hp / 2.0;
      return h == Math.rint(h) ? String.valueOf((long)h) : String.format(Locale.ROOT, "%.1f", h);
   }

   private static String time(int seconds) {
      return Durations.display(seconds);
   }

   private String jumpsText(GameSettings s) {
      List<String> parts = new ArrayList<>();
      for (String j : s.list(Options.BORDER_JUMPS)) {
         String[] p = j.split(":");
         if (p.length == 2) {
            parts.add(this.raw("menu.config.meetup-detail.jump-item", "minute", p[0].trim(), "size", p[1].trim()));
         }
      }

      return parts.isEmpty() ? this.raw("menu.config.meetup-detail.no-jumps") : String.join(", ", parts);
   }

   private String meetupDetail(GameSettings s) {
      int from = s.integer(Options.BORDER_INITIAL);
      int to = s.integer(Options.BORDER_FINAL);
      String mode = s.choice(Options.MEETUP_MODE);
      switch (mode) {
         case "JUMPS":
            return this.raw("menu.config.meetup-detail.jumps", "jumps", this.jumpsText(s));
         case "TP_CENTER":
            return this.raw("menu.config.meetup-detail.tp_center", "to", String.valueOf(to));
         default:
            return this.raw("menu.config.meetup-detail.gradual", "from", String.valueOf(from), "to", String.valueOf(to), "duration", this.shrinkDuration(s));
      }
   }

   private String shrinkDuration(GameSettings s) {
      double speed = com.roccolanciotti.uhc.game.BorderService.gradualSpeed(s);
      long secs = Math.max(0L, Math.round((s.integer(Options.BORDER_INITIAL) - s.integer(Options.BORDER_FINAL)) / speed));
      return Text.time(secs);
   }

   private String teamModeText(GameSettings s) {
      String mode = s.choice(Options.TEAM_MODE).toLowerCase(Locale.ROOT);
      String name = this.plugin.messages().raw("value.choice." + mode);
      String desc = this.raw("menu.config.choice-desc.team-mode." + mode);
      String text = name + " — " + desc;
      if (mode.equals("chosen") || mode.equals("random")) {
         text = text + " (" + s.integer(Options.TEAM_SIZE) + ")";
      }

      return text;
   }

   private record Event(int at, String text, String detail) {
   }

   private List<Component> timeline(GameSettings s) {
      List<Event> events = new ArrayList<>();
      int pvp = s.integer(Options.PVP_TIME);
      int meetup = s.integer(Options.MEETUP_TIME);
      events.add(new Event(0, this.raw("menu.config.timeline.start"), null));
      events.add(pvp <= 0 ? new Event(0, this.raw("menu.config.timeline.pvp-start"), null) : new Event(pvp, this.raw("menu.config.timeline.pvp"), null));
      if (s.bool(Options.FINAL_HEAL)) {
         events.add(new Event(s.integer(Options.FINAL_HEAL_TIME), this.raw("menu.config.timeline.final-heal"), null));
      }

      int late = s.integer(Options.LATE_SCATTER_TIME);
      int lateAt = late < 0 ? pvp : late;
      if (lateAt > 0) {
         events.add(new Event(lateAt, this.raw("menu.config.timeline.late-scatter"), null));
      }

      events.add(new Event(meetup, this.raw("menu.config.timeline.meetup"), this.meetupDetail(s)));
      String finalDim = s.choice(Options.FINAL_DIMENSION);
      if (!finalDim.equals("OVERWORLD")) {
         int fat = s.integer(Options.FINAL_DIMENSION_TIME);
         events.add(new Event(fat < 0 ? meetup : fat, this.raw("menu.config.timeline.final-" + finalDim.toLowerCase(Locale.ROOT)), null));
      }
      if (s.bool(Options.NETHER) && s.integer(Options.NETHER_CLOSE_TIME) >= 0) {
         events.add(new Event(s.integer(Options.NETHER_CLOSE_TIME), this.raw("menu.config.timeline.nether-close"), null));
      }

      if (s.bool(Options.END) && s.integer(Options.END_CLOSE_TIME) >= 0) {
         events.add(new Event(s.integer(Options.END_CLOSE_TIME), this.raw("menu.config.timeline.end-close"), null));
      }

      events.sort(Comparator.comparingInt(Event::at));
      List<Component> out = new ArrayList<>();
      out.add(this.line("menu.config.timeline-title"));
      String startLabel = this.raw("menu.config.timeline-start-time");
      for (Event ev : events) {
         out.add(this.line("menu.config.timeline-line", "time", ev.at() <= 0 ? startLabel : time(ev.at()), "text", ev.text()));
         if (ev.detail() != null) {
            out.add(this.line("menu.config.timeline-detail", "text", ev.detail()));
         }
      }

      return out;
   }

   private List<Component> categorySummary(GameSettings s) {
      Messages m = this.plugin.messages();
      List<Component> out = new ArrayList<>();
      switch (this.category) {
         case TIMES:
            out.addAll(this.timeline(s));
            break;
         case BORDER: {
            int size = s.integer(Options.BORDER_INITIAL);
            int cx = s.integer(Options.BORDER_CENTER_X);
            int cz = s.integer(Options.BORDER_CENTER_Z);
            out.add(this.line("menu.config.explain-line", "text", this.raw("menu.config.border-summary.now", "size", String.valueOf(size))));
            out.add(this.line("menu.config.explain-line", "text", this.raw(
               "menu.config.border-summary.range", "min", String.valueOf((cx == cz ? cx : 0) - size / 2), "max", "+" + ((cx == cz ? cx : 0) + size / 2)
            )));
            out.add(Component.empty());
            out.add(this.line("menu.config.explain-line", "text", this.raw("menu.config.border-summary.meetup", "time", time(s.integer(Options.MEETUP_TIME)))));
            out.add(this.line("menu.config.timeline-detail", "text", this.meetupDetail(s)));
            out.add(this.line("menu.config.explain-line", "text", this.raw("menu.config.border-summary.final", "size", String.valueOf(s.integer(Options.BORDER_FINAL)))));
            out.add(Component.empty());
            out.add(this.line("menu.config.explain-line", "text", s.bool(Options.BORDER_TELEPORT)
               ? this.raw("menu.config.border-summary.outside-tp")
               : this.raw("menu.config.border-summary.outside-damage", "hearts", hearts(s.decimal(Options.BORDER_DAMAGE)))));
            break;
         }
         case TEAMS:
         case COMBAT:
         case SPECTATORS:
         case GAME:
            for (Option o : this.category.options()) {
               if (this.warning(s, o) != null) {
                  continue;
               }

               if (o == Options.TEAM_MODE) {
                  out.add(this.line("menu.config.explain-line", "text", this.teamModeText(s)));
               } else if (o.type() == Option.Type.CHOICE) {
                  String lc = s.choice(o).toLowerCase(Locale.ROOT);
                  String key = "menu.config.choice-desc." + o.key() + "." + lc;
                  String desc = m.raw(key);
                  out.add(this.line("menu.config.explain-line", "text", m.raw("value.choice." + lc) + (desc.equals(key) ? "" : " — " + desc)));
               } else {
                  for (String text : this.explain(s, o)) {
                     out.add(this.line("menu.config.explain-line", "text", text));
                  }
               }
            }
            break;
         default:
            out.addAll(m.itemLines("menu.config.summary-generic"));
      }

      if (out.isEmpty()) {
         out.addAll(m.itemLines("menu.config.summary-generic"));
      }

      return out;
   }

   /** Frases que explican qué significa el valor actual de la opción. */
   private List<String> explain(GameSettings s, Option o) {
      List<String> out = new ArrayList<>();
      String p = "menu.config.explain.";
      if (o == Options.PVP_TIME) {
         int v = s.integer(o);
         out.add(v <= 0 ? this.raw(p + "pvp-time-zero") : this.raw(p + "pvp-time", "time", time(v)));
      } else if (o == Options.MEETUP_TIME) {
         out.add(this.raw(p + "meetup-time", "time", time(s.integer(o))));
         out.add(this.meetupDetail(s));
      } else if (o == Options.FINAL_HEAL) {
         out.add(s.bool(o) ? this.raw(p + "final-heal-on", "time", time(s.integer(Options.FINAL_HEAL_TIME))) : this.raw(p + "final-heal-off"));
      } else if (o == Options.FINAL_HEAL_TIME) {
         out.add(this.raw(p + "final-heal-time", "time", time(s.integer(o))));
      } else if (o == Options.LATE_SCATTER_TIME) {
         int v = s.integer(o);
         out.add(v < 0
            ? this.raw(p + "late-scatter-pvp", "time", time(s.integer(Options.PVP_TIME)))
            : (v == 0 ? this.raw(p + "late-scatter-zero") : this.raw(p + "late-scatter-time", "time", time(v))));
      } else if (o == Options.BORDER_INITIAL) {
         int size = s.integer(o);
         out.add(this.raw(p + "border-initial", "min", String.valueOf(-size / 2), "max", "+" + size / 2));
      } else if (o == Options.BORDER_FINAL) {
         out.add(this.raw(p + "border-final", "size", String.valueOf(s.integer(o))));
      } else if (o == Options.MEETUP_MODE) {
         out.add(this.meetupDetail(s));
      } else if (o == Options.BORDER_SPEED) {
         out.add(this.raw(p + "border-speed", "duration", this.shrinkDuration(s)));
      } else if (o == Options.BORDER_JUMPS) {
         out.add(this.raw(p + "border-jumps", "jumps", this.jumpsText(s)));
      } else if (o == Options.BORDER_DAMAGE) {
         double d = s.decimal(o);
         out.add(d <= 0.0 ? this.raw(p + "border-damage-zero") : this.raw(p + "border-damage", "hearts", hearts(d)));
      } else if (o == Options.BORDER_TELEPORT) {
         out.add(this.raw(p + (s.bool(o) ? "border-teleport-on" : "border-teleport-off")));
      } else if (o == Options.BORDER_CENTER_X || o == Options.BORDER_CENTER_Z) {
         out.add(this.raw(p + "border-center", "x", String.valueOf(s.integer(Options.BORDER_CENTER_X)), "z", String.valueOf(s.integer(Options.BORDER_CENTER_Z))));
      } else if (o == Options.TEAM_SIZE) {
         out.add(this.raw(p + "team-size", "size", String.valueOf(s.integer(o))));
      } else if (o == Options.FRIENDLY_FIRE) {
         out.add(this.raw(p + (s.bool(o) ? "friendly-fire-on" : "friendly-fire-off")));
      } else if (o == Options.TEAM_INVENTORY_VIEW) {
         out.add(this.raw(p + (s.bool(o) ? "team-inventory-view-on" : "team-inventory-view-off")));
      } else if (o == Options.SPECTATOR_INVENTORY_VIEW) {
         out.add(this.raw(p + (s.bool(o) ? "spectator-inventory-view-on" : "spectator-inventory-view-off")));
      } else if (o == Options.COMBAT_LOG_SECONDS) {
         int v = s.integer(o);
         out.add(v <= 0 ? this.raw(p + "combat-log-zero") : this.raw(p + "combat-log-seconds", "seconds", String.valueOf(v)));
      } else if (o == Options.COMBAT_LOG_NPC) {
         out.add(this.raw(p + (s.bool(o) ? "combat-log-npc-on" : "combat-log-npc-off")));
      } else if (o == Options.PEARL_DAMAGE) {
         double d = s.decimal(o);
         out.add(d <= 0.0 ? this.raw(p + "pearl-damage-zero") : this.raw(p + "pearl-damage", "hearts", hearts(d)));
      } else if (o == Options.ANTI_DIG_DOWN) {
         out.add(s.bool(o) ? this.raw(p + "anti-dig-down-on", "max", String.valueOf(s.integer(Options.DIG_DOWN_MAX))) : this.raw(p + "anti-dig-down-off"));
      } else if (o == Options.DIG_DOWN_MAX) {
         out.add(this.raw(p + "dig-down-max", "max", String.valueOf(s.integer(o))));
      } else if (o == Options.REVIVE_PROTECTION_SECONDS) {
         int v = s.integer(o);
         out.add(v <= 0 ? this.raw(p + "revive-protection-zero") : this.raw(p + "revive-protection", "seconds", String.valueOf(v)));
      } else if (o == Options.SPECTATOR_CHAT) {
         out.add(this.raw(p + (s.bool(o) ? "spectator-chat-on" : "spectator-chat-off")));
      } else if (o == Options.ARENA_ENABLED) {
         out.add(this.raw(p + (s.bool(o) ? "arena-on" : "arena-off")));
      } else if (o == Options.GAME_VERSION) {
         out.add(this.raw(p + "game-version", "version", s.choice(o)));
      } else if (o == Options.DEVELOPER_MODE) {
         out.add(this.raw(p + (s.bool(o) ? "developer-on" : "developer-off")));
      } else if (o == Options.SCULK_XP_PERCENT) {
         int v = s.integer(o);
         out.add(v >= 100 ? this.raw(p + "sculk-full") : (v <= 0 ? this.raw(p + "sculk-none") : this.raw(p + "sculk-xp", "percent", String.valueOf(v))));
      } else if (o == Options.ANCIENT_CITY_NERF) {
         out.add(this.raw(p + (s.bool(o) ? "ancient-on" : "ancient-off")));
      } else if (o == Options.ANCIENT_GAPPLE_PERCENT || o == Options.ANCIENT_LEGGINGS_PERCENT || o == Options.ANCIENT_REGEN_PERCENT) {
         int v = s.integer(o);
         if (!s.bool(Options.ANCIENT_CITY_NERF)) {
            out.add(this.raw(p + "ancient-item-nerf-off"));
         } else {
            out.add(v >= 100 ? this.raw(p + "ancient-item-full") : (v <= 0 ? this.raw(p + "ancient-item-none") : this.raw(p + "ancient-item", "percent", String.valueOf(v))));
         }
      } else if (o == Options.HEAD_POLE) {
         out.add(this.raw(p + (s.bool(o) ? "head-pole-on" : "head-pole-off")));
      } else if (o == Options.TEAM_CUSTOMIZATION) {
         out.add(this.raw(p + (s.bool(o) ? "team-custom-on" : "team-custom-off")));
      } else if (o == Options.HUD_ACTIONBAR) {
         out.add(this.raw(p + (s.bool(o) ? "actionbar-on" : "actionbar-off")));
      } else if (o == Options.IRONMAN) {
         out.add(this.raw(p + (s.bool(o) ? "ironman-on" : "ironman-off")));
      } else if (o == Options.APPLE_ALL_LEAVES) {
         out.add(this.raw(p + (s.bool(o) ? "apple-all-on" : "apple-all-off")));
      } else if (o == Options.HUD_BOSSBAR) {
         out.add(this.raw(p + (s.bool(o) ? "bossbar-on" : "bossbar-off")));
      } else if (o == Options.FINAL_DIMENSION_TIME) {
         int v = s.integer(o);
         out.add(v < 0 ? this.raw(p + "final-dimension-meetup", "time", time(s.integer(Options.MEETUP_TIME))) : this.raw(p + "final-dimension-time", "time", time(v)));
      }

      return out;
   }

   /** Si la opción no tiene efecto con la configuración actual, explica por qué. */
   private String warning(GameSettings s, Option o) {
      String p = "menu.config.warn-text.";
      String mode = s.choice(Options.MEETUP_MODE);
      String teams = s.choice(Options.TEAM_MODE);
      if (o == Options.FINAL_HEAL_TIME && !s.bool(Options.FINAL_HEAL)) {
         return this.raw(p + "final-heal-off");
      } else if (o == Options.BORDER_SPEED && !mode.equals("GRADUAL")) {
         return this.raw(p + "not-gradual");
      } else if (o == Options.BORDER_JUMPS && !mode.equals("JUMPS")) {
         return this.raw(p + "not-jumps");
      } else if (o == Options.BORDER_DAMAGE && s.bool(Options.BORDER_TELEPORT)) {
         return this.raw(p + "border-tp");
      } else if (o == Options.BORDER_FINAL && s.integer(Options.BORDER_FINAL) >= s.integer(Options.BORDER_INITIAL)) {
         return this.raw(p + "final-bigger");
      } else if (o == Options.MEETUP_TIME && s.integer(Options.MEETUP_TIME) < s.integer(Options.PVP_TIME)) {
         return this.raw(p + "meetup-before-pvp");
      } else if ((o == Options.TEAM_SIZE || o == Options.FRIENDLY_FIRE || o == Options.TEAM_INVENTORY_VIEW || o == Options.TEAM_CUSTOMIZATION) && teams.equals("FFA")) {
         return this.raw(p + "needs-teams");
      } else if (o == Options.TEAM_SIZE && teams.equals("RED_VS_BLUE")) {
         return this.raw(p + "team-size-rvb");
      } else if (o == Options.DIG_DOWN_MAX && !s.bool(Options.ANTI_DIG_DOWN)) {
         return this.raw(p + "dig-off");
      } else if (o == Options.HEAD_POLE && !s.bool(Options.GOLDEN_HEADS)) {
         return this.raw(p + "head-pole-no-heads");
      } else if (o == Options.HEAD_POLE && s.bool(o) && this.plugin.scenarios().deathChestEnabled()) {
         return this.raw(p + "head-pole-death-chest");
      } else if ((o == Options.ANCIENT_GAPPLE_PERCENT || o == Options.ANCIENT_LEGGINGS_PERCENT || o == Options.ANCIENT_REGEN_PERCENT) && !s.bool(Options.ANCIENT_CITY_NERF)) {
         return this.raw(p + "ancient-nerf-off");
      } else if (o == Options.APPLE_ALL_LEAVES && s.decimal(Options.APPLE_RATE) < 0.0) {
         return this.raw(p + "apple-vanilla");
      } else if (o == Options.FINAL_DIMENSION_TIME && s.choice(Options.FINAL_DIMENSION).equals("OVERWORLD")) {
         return this.raw(p + "final-overworld");
      } else if (o == Options.FINAL_DIMENSION && s.choice(o).equals("NETHER") && !s.bool(Options.NETHER)) {
         return this.raw(p + "final-nether-off");
      } else if (o == Options.FINAL_DIMENSION && s.choice(o).equals("END") && !s.bool(Options.END)) {
         return this.raw(p + "final-end-off");
      } else {
         return o == Options.COMBAT_LOG_NPC && s.integer(Options.COMBAT_LOG_SECONDS) <= 0 ? this.raw(p + "npc-no-window") : null;
      }
   }

   // ----------------------------------------------------------------- clics

   private void click(Option o, InventoryClickEvent e) {
      if (o == Options.POTIONS_DISABLED_EFFECTS) {
         new EffectsMenu(this.plugin, this.viewer, this, this.admin).open();
      } else if (o == Options.TRADES_BOOK_LIMITS) {
         new BookLimitsMenu(this.plugin, this.viewer, this, this.admin).open();
      } else if (o == Options.BORDER_JUMPS) {
         new BorderJumpsMenu(this.plugin, this.viewer, this, this.admin).open();
      } else if (o.type() == Option.Type.LIST) {
         this.viewer.closeInventory();
         this.plugin.messages().send(this.viewer, "config.list-hint", "key", o.key());
      } else {
         int steps = e.isShiftClick() ? 10 : 1;
         if (e.isRightClick()) {
            steps = -steps;
         }

         int finalSteps = steps;
         String error = this.plugin.settings().change(o, this.viewer, st -> {
            st.adjust(o, finalSteps);
            return null;
         });
         this.plugin.game().reportChange(this.viewer, o, error, false);
         this.refresh();
      }
   }
}
