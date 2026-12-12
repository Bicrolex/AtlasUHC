package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.command.TeamActions;
import com.roccolanciotti.uhc.game.GameManager;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.settings.Option;
import com.roccolanciotti.uhc.settings.OptionCategory;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Host Menu: el menú principal del staff para armar la partida.
 * Marco de vidrio gris claro y fondo gris. Junta la configuración rápida (host, borde, scenarios,
 * late scatter, equipos, chosen, tiempos) con todo lo que tenía el viejo panel del host
 * (estado, empezar, pausar, cancelar, whitelist, mundo, revivir, vanish, alertas, presets, etc.).
 */
public final class HostMenu extends Menu {
   /** 0 = configuración de la partida (como el otro plugin); 1 = manejo de la partida y herramientas. */
   private final int page;

   public HostMenu(UHCPlugin plugin, Player viewer, Menu parent) {
      this(plugin, viewer, parent, 0);
   }

   public HostMenu(UHCPlugin plugin, Player viewer, Menu parent, int page) {
      super(plugin, viewer, parent);
      this.page = page;
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      return Text.parse("<red>Host Menu");
   }

   private static Component t(String mini) {
      return Text.item(mini);
   }

   private static List<Component> lines(String... mini) {
      List<Component> out = new ArrayList<>();
      for (String s : mini) {
         out.add(s.isEmpty() ? Component.empty() : Text.item(s));
      }

      return out;
   }

   /** Cambia una opción con el sistema de siempre (avisos, registro, efectos en vivo). */
   private void change(Option o, Object value) {
      String error = this.plugin.settings().change(o, this.viewer, st -> {
         st.set(o, value);
         return null;
      });
      if (error != null) {
         this.viewer.sendMessage(Text.parse("<red>" + error));
      }
   }

   private void click() {
      try {
         this.viewer.playSound(this.viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.6F, 1.2F);
      } catch (Throwable ignored) {
      }
   }

   private static String hms(long seconds) {
      long h = seconds / 3600L;
      long m = seconds % 3600L / 60L;
      long s = seconds % 60L;
      return String.format("%02d:%02d:%02d", h, m, s);
   }

   private void category(int slot, Material icon, String name, String l1, String l2, OptionCategory cat) {
      this.set(slot, new ItemBuilder(icon).name(t(name)).lore(lines(l1, l2, "", "<gray>» Click para modificar")).hideAll().build(),
         e -> new ConfigMenu(this.plugin, this.viewer, this, true, cat).open());
   }

   private boolean fill() {
      return this.plugin.getConfig().getBoolean("teams.randomize-fill", true);
   }

   @Override
   protected void build() {
      if (!this.viewer.hasPermission("uhc.admin")) {
         this.viewer.closeInventory();
         return;
      }

      GameManager g = this.plugin.game();
      var s = g.settings();

      // 10 · Host
      String host = g.hostName();
      this.set(10, new ItemBuilder(Material.PLAYER_HEAD).skullOwner(this.viewer.getUniqueId())
         .name(t(host == null ? "<yellow>» Click para ser host «" : "<yellow>Host » " + host))
         .build(), e -> {
         g.setHost(this.viewer, this.viewer);
         this.click();
         this.refresh();
      });

      // 12 · Borde
      this.set(12, new ItemBuilder(Material.BEACON)
         .name(t("<aqua>Ajustes del Borde"))
         .lore(lines("<gray>» Click para modificar"))
         .hideAll().build(), e -> new BorderMenu(this.plugin, this.viewer, this).open());

      // 14 · Scenarios
      int active = this.plugin.scenarios().enabledIds().size();
      int total = this.plugin.scenarios().all().size();
      this.set(14, new ItemBuilder(Material.DIAMOND_SWORD).name(t("<aqua> » Scenarios"))
         .lore(lines("<gold>» " + active + "/" + total + " <gray>Scenarios activos"))
         .hideAll().build(), e -> new ScenariosMenu(this.plugin, this.viewer, this, true).open());

      // 16 · Late scatter
      boolean late = s.integer(Options.LATE_SCATTER_TIME) != 0;
      this.set(16, ItemBuilder.head(late ? Heads.CHECK : Heads.CROSS)
         .name(t("<gold> » Late scatter (ls)"))
         .lore(lines(
            "",
            "<gray>» <b><yellow>Click</yellow> " + (late ? "<red>Desactivar</red>" : "<green>Activar</green>") + " Late scatter</b>",
            "",
            "<yellow>(?) <gray>El ls habilita al jugador poder entrar",
            "<gray>a la partida una vez iniciada y antes del",
            "<gray>comienzo del PvP."))
         .build(), e -> {
         this.change(Options.LATE_SCATTER_TIME, late ? 0 : -1);
         this.click();
         this.refresh();
      });

      // 20 · Tamaño de equipo
      boolean ffa = s.choice(Options.TEAM_MODE).equals("FFA");
      int size = s.integer(Options.TEAM_SIZE);
      this.set(20, new ItemBuilder(Material.NETHER_STAR)
         .name(t("<red> » Team Size: " + (ffa ? "FFA" : s.choice(Options.TEAM_MODE).equals("RED_VS_BLUE") ? "Rojo vs Azul" : String.valueOf(size))))
         .lore(lines(
            "",
            "<gray>» <b><yellow>Click Izquierdo</yellow></b> <white>+1",
            "<gray>» <b><yellow>Click Derecho</yellow></b> <white>-1 <gray>(debajo de 2 pasa a FFA)",
            "<gray>» <b><yellow>Shift + Click</yellow></b> <white>Rojo vs Azul " + (s.choice(Options.TEAM_MODE).equals("RED_VS_BLUE") ? "<green>(activo)" : "<gray>(inactivo)")))
         .build(), e -> {
         if (e.isShiftClick()) {
            this.change(Options.TEAM_MODE, s.choice(Options.TEAM_MODE).equals("RED_VS_BLUE") ? "RANDOM" : "RED_VS_BLUE");
         } else if (e.isRightClick()) {
            if (!ffa && size <= 2) {
               this.change(Options.TEAM_MODE, "FFA");
            } else if (!ffa) {
               this.change(Options.TEAM_SIZE, size - 1);
            }
         } else if (ffa) {
            this.change(Options.TEAM_MODE, "RANDOM");
            this.change(Options.TEAM_SIZE, 2);
         } else {
            this.change(Options.TEAM_SIZE, size + 1);
         }

         this.click();
         this.refresh();
      });

      // 22 · Randomizar equipos
      boolean fill = this.fill();
      this.set(22, new ItemBuilder(Material.NAME_TAG)
         .name(t("<green>» Randomizar Equipos"))
         .lore(lines(
            "",
            "<gray>» <b><yellow>Click Derecho</yellow> " + (fill ? "<red>Desactivar</red>" : "<green>Activar</green>") + " Fill</b>",
            "<gray>» <b><yellow>Click Izquierdo</yellow> <red>Randomizar</red></b>",
            "",
            "<gray><b>» Fill " + (fill ? "<green><b>Activado" : "<red><b>Desactivado") + "</b>",
            "<gray>» Equipos armados: <white>" + this.plugin.teams().teams().size(),
            "",
            "<yellow>(?) <gray>El fill indica si los equipos existentes",
            "<gray>se deben autocompletar o no."))
         .build(), e -> {
         if (e.isRightClick()) {
            this.plugin.getConfig().set("teams.randomize-fill", !fill);
            this.plugin.saveConfig();
            this.click();
            this.refresh();
         } else if (g.state() != GameState.LOBBY) {
            this.viewer.sendMessage(Text.parse(this.plugin.messages().raw("prefix") + "<red>Solo se pueden randomizar equipos en el lobby."));
         } else {
            this.viewer.closeInventory();
            if (fill) {
               TeamActions.randomizeRemaining(this.plugin, this.viewer);
            } else {
               TeamActions.randomize(this.plugin, this.viewer);
            }
         }
      });

      // 28 · Tiempo de PvP (se escribe por el chat)
      int pvp = s.integer(Options.PVP_TIME);
      this.set(28, new ItemBuilder(Material.BOW)
         .name(t(" <dark_green>» Tiempo de PvP: " + pvp + "s"))
         .lore(lines("<green>» " + hms(pvp)))
         .hideAll().build(), e -> OptionInput.time(this.plugin, this.viewer, this, Options.PVP_TIME));

      // 32 · Tiempo de Meetup (se escribe por el chat)
      int meetup = s.integer(Options.MEETUP_TIME);
      this.set(32, new ItemBuilder(Material.NETHERITE_AXE)
         .name(t(" <dark_green>» Tiempo de Meetup: " + meetup + "s"))
         .lore(lines("<green>» " + hms(meetup)))
         .hideAll().build(), e -> OptionInput.time(this.plugin, this.viewer, this, Options.MEETUP_TIME));

      // 34 · Jugadores
      this.set(34, new ItemBuilder(Material.BLUE_WOOL)
         .name(t("<aqua>» Player Manager"))
         .lore(lines("<gray>» Click para abrir menu"))
         .build(), e -> new PlayerManagerMenu(this.plugin, this.viewer, this).open());

      // 24 · Chosen
      boolean chosen = s.choice(Options.TEAM_MODE).equals("CHOSEN");
      this.set(24, ItemBuilder.head(chosen ? Heads.CHECK : Heads.CROSS)
         .name(t("<gold> » Chosen"))
         .lore(lines(
            "",
            "<gray>» <b><yellow>Click</yellow> " + (chosen ? "<red>Desactivar</red>" : "<green>Activar</green>") + " Chosen</b>",
            "",
            "<yellow>(?) <gray>El chosen habilita los comandos",
            "<gray><gold>/team create</gold>, <gold>/team invite</gold> y <gold>/team accept</gold>."))
         .build(), e -> {
         this.change(Options.TEAM_MODE, chosen ? "RANDOM" : "CHOSEN");
         this.click();
         this.refresh();
      });

      // 40 · Capitanes (modo de equipos CAPTAINS)
      boolean capt = s.choice(Options.TEAM_MODE).equals("CAPTAINS");
      int captTeams = s.integer(Options.CAPTAINS_TEAMS);
      int captChosen = this.plugin.captains() != null ? this.plugin.captains().chosenCaptains().size() : 0;
      this.set(40, new ItemBuilder(Material.GOLDEN_HELMET)
         .name(t("<gold> » Capitanes: " + (capt ? "<green>Activado" : "<red>Desactivado")))
         .lore(lines(
            "<gray>» Equipos: <white>" + captTeams,
            "<gray>» Capitanes elegidos: <white>" + captChosen + "/" + captTeams + " <gray>(el resto al azar)",
            "",
            "<gray>» <b><yellow>Click Izquierdo</yellow> " + (capt ? "<red>Desactivar</red>" : "<green>Activar</green>") + "</b>",
            "<gray>» <b><yellow>Click Derecho</yellow></b> <white>+1 equipo",
            "<gray>» <b><yellow>Shift + Click Derecho</yellow></b> <white>-1 equipo",
            "<gray>» <b><yellow>Shift + Click Izquierdo</yellow></b> <white>elegir capitanes",
            "",
            "<yellow>(?) <gray>Al empezar, cada capitán elige de a un",
            "<gray>jugador por turno desde un menú. Cuando se",
            "<gray>elige al último, empieza el scatter."))
         .glow(capt)
         .hideAll().build(), e -> {
         if (e.isShiftClick() && e.isLeftClick()) {
            new com.roccolanciotti.uhc.team.CaptainsDraft.SetupMenu(this.plugin, this.viewer, this, this.plugin.captains()).open();
            return;
         } else if (e.isRightClick()) {
            this.change(Options.CAPTAINS_TEAMS, Math.max(2, Math.min(20, captTeams + (e.isShiftClick() ? -1 : 1))));
         } else {
            this.change(Options.TEAM_MODE, capt ? "RANDOM" : "CAPTAINS");
         }

         this.click();
         this.refresh();
      });

      // 30 · Final Heal (clic izq. activa, clic der. cambia cuándo llega)
      boolean fh = s.bool(Options.FINAL_HEAL);
      int fhTime = s.integer(Options.FINAL_HEAL_TIME);
      this.set(30, new ItemBuilder(Material.GOLDEN_CARROT)
         .name(t(" <dark_green>» Final Heal: " + (fh ? fhTime + "s" : "<red>Desactivado")))
         .lore(lines(
            fh ? "<green>» " + hms(fhTime) : "<gray>» Nadie se cura por completo",
            "",
            "<gray>» <b><yellow>Click Izquierdo</yellow> " + (fh ? "<red>Desactivar</red>" : "<green>Activar</green>") + "</b>",
            "<gray>» <b><yellow>Click Derecho</yellow></b> <gray>cambiar el tiempo",
            "",
            "<yellow>(?) <gray>A esa hora de la partida todos los",
            "<gray>jugadores vivos se curan por completo."))
         .hideAll().build(), e -> {
         if (e.isRightClick()) {
            OptionInput.time(this.plugin, this.viewer, this, Options.FINAL_HEAL_TIME);
         } else {
            this.change(Options.FINAL_HEAL, !fh);
            this.click();
            this.refresh();
         }
      });

      // 38-42 · Reglas por tema
      this.set(39, new ItemBuilder(Material.OBSIDIAN).name(t("<aqua> » Dimensiones")).lore(lines(
         "<gray>Nether, End: cuándo se cierran", "<gray>y en qué dimensión es el meetup.", "", "<gray>» Click para modificar")).hideAll().build(),
         e -> new DimensionsMenu(this.plugin, this.viewer, this).open());
      this.category(41, Material.COMMAND_BLOCK, "<aqua> » Partida", "<gray>Mobs, locator bar, espectadores", "<gray>y arena.", OptionCategory.MATCH);

      // 50 · Presets (en el marco de abajo)
      this.set(50, new ItemBuilder(Material.STRUCTURE_VOID)
         .name(t("<aqua> » Presets"))
         .lore(lines("<gold>» Carga configuraciones predefinidas."))
         .build(), e -> new PresetsMenu(this.plugin, this.viewer, this).open());

      this.buildControls();
      this.fillEmpty();
   }

   /** Lo que antes estaba en el panel del host: estado, empezar/pausar/cancelar, mundo, whitelist, revivir, etc. */
   private void buildControls() {
      Messages m = this.plugin.messages();
      GameManager g = this.plugin.game();
      GameState st = g.state();

      // 4 · Estado de la partida (en el marco de arriba)
      this.set(4, new ItemBuilder(Material.CLOCK)
         .name(m.item("menu.panel.status"))
         .lore(m.itemLines("menu.panel.status-lore",
            "state", m.raw("phase." + st.name().toLowerCase(Locale.ROOT)) + (g.paused() ? " (" + m.raw("menu.panel.paused") + ")" : ""),
            "time", Text.time(g.elapsed()),
            "alive", String.valueOf(g.aliveCount()),
            "online", String.valueOf(Bukkit.getOnlinePlayers().size()),
            "host", g.hostName() == null ? "-" : g.hostName(),
            "world", this.plugin.data().worldReady() && !this.plugin.data().worldUsed() ? m.raw("menu.panel.world-ready") : m.raw("menu.panel.world-not-ready"),
            "border", String.valueOf((int)this.plugin.border().diameter()),
            "scenarios", String.valueOf(this.plugin.scenarios().enabledIds().size())))
         .hideAll().build(), e -> this.refresh());


      // 52 · Crafteos custom
      this.set(52, new ItemBuilder(Material.CRAFTING_TABLE)
         .name(m.item("menu.panel.custom-recipes"))
         .lore(m.itemLines("menu.panel.custom-recipes-lore", "count", String.valueOf(this.plugin.customRecipes().all().size())))
         .build(), e -> new CustomRecipesMenu(this.plugin, this.viewer, this).open());

      // 46 · Empezar / forzar / terminar
      if (st == GameState.LOBBY) {
         this.set(46, new ItemBuilder(Material.LIME_CONCRETE).name(m.item("menu.panel.start")).lore(m.itemLines("menu.panel.start-lore")).build(), e -> {
            this.viewer.closeInventory();
            g.start(this.viewer);
         });
      } else if (st == GameState.FINISHED) {
         this.set(46, new ItemBuilder(Material.ENDER_PEARL).name(m.item("menu.panel.finish")).lore(m.itemLines("menu.panel.finish-lore")).build(), e -> {
            this.viewer.closeInventory();
            com.roccolanciotti.uhc.game.EndGame.finishNow(this.viewer);
         });
      } else if (st != GameState.SCATTERING && st != GameState.FROZEN) {
         this.set(46, new ItemBuilder(Material.GRAY_CONCRETE).name(m.item("menu.panel.started")).build(), null);
      } else {
         this.set(46, new ItemBuilder(Material.YELLOW_CONCRETE).name(m.item("menu.panel.force-start")).build(), e -> {
            g.forceStart(this.viewer);
            this.refresh();
         });
      }

      // 48 · Revivir
      this.set(48, new ItemBuilder(Material.TOTEM_OF_UNDYING)
         .name(m.item("menu.panel.revive"))
         .lore(m.itemLines("menu.panel.revive-lore", "count", String.valueOf(g.revivable().size())))
         .build(), e -> new ReviveMenu(this.plugin, this.viewer, this).open());

   }
}
