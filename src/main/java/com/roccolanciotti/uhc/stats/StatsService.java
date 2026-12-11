package com.roccolanciotti.uhc.stats;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.PlayerData;
import com.roccolanciotti.uhc.util.Text;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/**
 * Estadísticas globales de cada jugador (stats.yml): asesinatos, partidas jugadas, ironmans y papermans,
 * más el Top Killers. Se ven con la tecla de Acciones rápidas (G) o con /stats.
 * Las partidas en Modo Pruebas no cuentan.
 */
public final class StatsService implements Listener {
   public static final Key MENU = Key.key("uhc", "menu");
   public static final Key MY = Key.key("uhc", "stats");
   public static final Key TOP = Key.key("uhc", "top");
   private final UHCPlugin plugin;
   private final File file;
   private YamlConfiguration yaml;

   public StatsService(UHCPlugin plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "stats.yml");
   }

   public void start() {
      this.yaml = YamlConfiguration.loadConfiguration(this.file);
      Bukkit.getPluginManager().registerEvents(this, this.plugin);
      this.installDatapack();
   }

   // ---------------- datos ----------------

   private ConfigurationSection sec(UUID u) {
      ConfigurationSection s = this.yaml.getConfigurationSection("players." + u);
      return s != null ? s : this.yaml.createSection("players." + u);
   }

   public int get(UUID u, String key) {
      return this.yaml.getInt("players." + u + "." + key, 0);
   }

   /** Al terminar una partida (que no sea de prueba). */
   public void recordGame(List<PlayerData> players, UUID paperman, UUID ironman) {
      for (PlayerData d : players) {
         ConfigurationSection s = this.sec(d.uuid());
         s.set("name", d.name());
         s.set("games", s.getInt("games") + 1);
         s.set("kills", s.getInt("kills") + d.kills());
      }

      if (paperman != null) {
         ConfigurationSection s = this.sec(paperman);
         s.set("papermans", s.getInt("papermans") + 1);
      }

      if (ironman != null) {
         ConfigurationSection s = this.sec(ironman);
         s.set("ironmans", s.getInt("ironmans") + 1);
      }

      this.save();
   }

   private void save() {
      try {
         this.yaml.save(this.file);
      } catch (IOException ex) {
         this.plugin.getLogger().warning("No se pudo guardar stats.yml: " + ex.getMessage());
      }
   }

   private record Row(String name, int kills) {
   }

   public List<Row> topKillers(int n) {
      List<Row> rows = new ArrayList<>();
      ConfigurationSection all = this.yaml.getConfigurationSection("players");
      if (all != null) {
         for (String k : all.getKeys(false)) {
            ConfigurationSection s = all.getConfigurationSection(k);
            if (s != null && s.getInt("kills") > 0) {
               rows.add(new Row(s.getString("name", "?"), s.getInt("kills")));
            }
         }
      }

      rows.sort((a, b) -> Integer.compare(b.kills(), a.kills()));
      return rows.subList(0, Math.min(n, rows.size()));
   }

   // ---------------- diálogos ----------------

   private static Component t(String mini) {
      return Text.parse(mini);
   }

   private ActionButton button(String label, Key action) {
      return ActionButton.builder(t(label)).width(200).action(DialogAction.customClick(action, null)).build();
   }

   public void openMenu(Player p) {
      p.showDialog(Dialog.create(b -> b.empty()
         .base(DialogBase.builder(t("<gradient:#FEE679:#E5BF18><b>ATLAS UHC</b></gradient>")).externalTitle(t("Estadísticas UHC"))
            .body(List.of(DialogBody.plainMessage(t("<gray>¿Qué querés ver?</gray>"))))
            .build())
         .type(DialogType.multiAction(List.of(this.button("<yellow>📊 Mis estadísticas", MY), this.button("<gold>🏆 Top Killers", TOP))).columns(1).build())));
   }

   public void openStats(Player viewer, UUID target, String targetName) {
      int games = this.get(target, "games");
      int kills = this.get(target, "kills");
      String avg = games > 0 ? String.format(Locale.ROOT, "%.2f", kills / (double)games) : "0";
      List<DialogBody> body = List.of(DialogBody.plainMessage(t(
         "<white><b>" + targetName.replace("<", "") + "</b></white>\n\n"
            + "<red>⚔ Asesinatos: <white>" + kills + "</white></red>\n"
            + "<aqua>🎮 Partidas jugadas: <white>" + games + "</white></aqua>\n"
            + "<gray>  (" + avg + " asesinatos por partida)</gray>\n"
            + "<gold>🛡 Ironmans: <white>" + this.get(target, "ironmans") + "</white></gold>\n"
            + "<yellow>📄 Papermans: <white>" + this.get(target, "papermans") + "</white></yellow>"), 260));
      viewer.showDialog(Dialog.create(b -> b.empty()
         .base(DialogBase.builder(t("<gradient:#FEE679:#E5BF18><b>Estadísticas</b></gradient>")).body(body).build())
         .type(DialogType.multiAction(List.of(this.button("<gold>🏆 Top Killers", TOP), this.button("<gray>← Volver", MENU))).columns(1).build())));
   }

   public void openTop(Player viewer) {
      List<Row> top = this.topKillers(10);
      StringBuilder sb = new StringBuilder();
      if (top.isEmpty()) {
         sb.append("<gray>Todavía no hay asesinatos registrados.</gray>");
      }

      String[] medals = {"#FFD700", "#C0C0C0", "#CD7F32"};
      for (int i = 0; i < top.size(); i++) {
         Row r = top.get(i);
         String color = i < 3 ? medals[i] : "#FFFFFF";
         sb.append("<color:").append(color).append(">#").append(i + 1).append("  ").append(r.name().replace("<", "")).append("</color>")
            .append(" <gray>— <red>").append(r.kills()).append(" kills</red></gray>");
         if (i < top.size() - 1) {
            sb.append("\n");
         }
      }

      Component body = t(sb.toString());
      viewer.showDialog(Dialog.create(b -> b.empty()
         .base(DialogBase.builder(t("<gradient:#FEE679:#E5BF18><b>🏆 Top Killers</b></gradient>")).body(List.of(DialogBody.plainMessage(body, 260))).build())
         .type(DialogType.multiAction(List.of(this.button("<yellow>📊 Mis estadísticas", MY), this.button("<gray>← Volver", MENU))).columns(1).build())));
   }

   @EventHandler
   public void onClick(PlayerCustomClickEvent e) {
      if (!(e.getCommonConnection() instanceof PlayerGameConnection conn)) {
         return;
      }

      Player p = conn.getPlayer();
      Key id = e.getIdentifier();
      Bukkit.getScheduler().runTask(this.plugin, () -> {
         if (id.equals(MENU)) {
            this.openMenu(p);
         } else if (id.equals(MY)) {
            this.openStats(p, p.getUniqueId(), p.getName());
         } else if (id.equals(TOP)) {
            this.openTop(p);
         }
      });
   }

   /** /stats [jugador|top] */
   public void command(Player p, String[] args) {
      if (args.length == 0) {
         this.openStats(p, p.getUniqueId(), p.getName());
      } else if (args[0].equalsIgnoreCase("top")) {
         this.openTop(p);
      } else {
         @SuppressWarnings("deprecation")
         OfflinePlayer op = Bukkit.getOfflinePlayer(args[0]);
         String name = this.yaml.getString("players." + op.getUniqueId() + ".name", args[0]);
         this.openStats(p, op.getUniqueId(), name);
      }
   }

   // ---------------- tecla G (Acciones rápidas) ----------------

   /**
    * La tecla G abre los diálogos del tag #minecraft:quick_actions. Eso solo se puede agregar con un
    * datapack, así que el plugin lo crea en la carpeta datapacks del mundo (hace falta reiniciar una vez).
    */
   private void installDatapack() {
      try {
         Path level;
         try {
            level = Bukkit.getServer().getLevelDirectory();
         } catch (Throwable t) {
            level = Bukkit.getWorlds().get(0).getWorldFolder().toPath();
         }

         Path root = level.resolve("datapacks").resolve("uhc-estadisticas");
         String mcmeta = "{\"pack\":{\"description\":\"UHC: estadisticas con la tecla G\",\"min_format\":88,\"max_format\":999}}";
         String dialog = "{\"type\":\"minecraft:multi_action\","
            + "\"title\":{\"text\":\"ATLAS UHC\",\"color\":\"gold\",\"bold\":true},"
            + "\"external_title\":\"Estadisticas UHC\","
            + "\"body\":{\"type\":\"minecraft:plain_message\",\"contents\":{\"text\":\"¿Qué querés ver?\",\"color\":\"gray\"}},"
            + "\"columns\":1,"
            + "\"actions\":["
            + "{\"label\":{\"text\":\"📊 Mis estadísticas\",\"color\":\"yellow\"},\"width\":200,\"action\":{\"type\":\"minecraft:custom\",\"id\":\"uhc:stats\"}},"
            + "{\"label\":{\"text\":\"🏆 Top Killers\",\"color\":\"gold\"},\"width\":200,\"action\":{\"type\":\"minecraft:custom\",\"id\":\"uhc:top\"}}"
            + "]}";
         String tag = "{\"values\":[\"uhc:menu\"]}";
         boolean fresh = !Files.exists(root.resolve("pack.mcmeta"));
         write(root.resolve("pack.mcmeta"), mcmeta);
         write(root.resolve("data/uhc/dialog/menu.json"), dialog);
         write(root.resolve("data/minecraft/tags/dialog/quick_actions.json"), tag);
         if (fresh) {
            this.plugin.getLogger().info("Se creó el datapack de estadísticas (tecla G). Reiniciá el server una vez para que funcione.");
         }
      } catch (Throwable t) {
         this.plugin.getLogger().warning("No se pudo crear el datapack de la tecla G: " + t);
      }
   }

   private static void write(Path p, String content) throws IOException {
      Files.createDirectories(p.getParent());
      if (!Files.exists(p) || !Files.readString(p, StandardCharsets.UTF_8).equals(content)) {
         Files.writeString(p, content, StandardCharsets.UTF_8);
      }
   }
}
