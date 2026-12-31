package com.roccolanciotti.uhc;

import com.roccolanciotti.uhc.arena.PracticeArenaService;
import com.roccolanciotti.uhc.combatlog.CombatLoggerService;
import com.roccolanciotti.uhc.command.PlayerCommands;
import com.roccolanciotti.uhc.command.UhcCommand;
import com.roccolanciotti.uhc.command.WorldCommand;
import com.roccolanciotti.uhc.data.DataStore;
import com.roccolanciotti.uhc.game.BorderService;
import com.roccolanciotti.uhc.game.CombatTracker;
import com.roccolanciotti.uhc.game.GameManager;
import com.roccolanciotti.uhc.game.ScatterService;
import com.roccolanciotti.uhc.game.WorldService;
import com.roccolanciotti.uhc.gui.MenuListener;
import com.roccolanciotti.uhc.hook.SkinsRestorerHook;
import com.roccolanciotti.uhc.hud.HudService;
import com.roccolanciotti.uhc.listener.AntiDigDownListener;
import com.roccolanciotti.uhc.listener.ChatListener;
import com.roccolanciotti.uhc.listener.CombatListener;
import com.roccolanciotti.uhc.listener.ConnectionListener;
import com.roccolanciotti.uhc.listener.DeathListener;
import com.roccolanciotti.uhc.listener.FreezeListener;
import com.roccolanciotti.uhc.listener.LobbyListener;
import com.roccolanciotti.uhc.listener.MaceListener;
import com.roccolanciotti.uhc.listener.MobRulesListener;
import com.roccolanciotti.uhc.listener.PortalListener;
import com.roccolanciotti.uhc.listener.RulesListener;
import com.roccolanciotti.uhc.listener.SpectatorListener;
import com.roccolanciotti.uhc.recipe.CustomRecipeManager;
import com.roccolanciotti.uhc.scenario.DropPipeline;
import com.roccolanciotti.uhc.scenario.ScenarioCoordinator;
import com.roccolanciotti.uhc.scenario.ScenarioManager;
import com.roccolanciotti.uhc.settings.PresetManager;
import com.roccolanciotti.uhc.settings.SettingsManager;
import com.roccolanciotti.uhc.staff.ReducedDebug;
import com.roccolanciotti.uhc.staff.VanishService;
import com.roccolanciotti.uhc.team.TeamManager;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.version.VersionService;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

public final class UHCPlugin extends JavaPlugin {
   private Messages messages;
   private SettingsManager settings;
   private PresetManager presets;
   private DataStore data;
   private TeamManager teams;
   private CombatTracker combat;
   private GameManager game;
   private ScenarioManager scenarios;
   private ScenarioCoordinator coordinator;
   private DropPipeline drops;
   private com.roccolanciotti.uhc.game.ReviveGuard reviveGuard;
   private com.roccolanciotti.uhc.listener.ExtraListener extraListener;
   private com.roccolanciotti.uhc.game.IronmanService ironman;
   private com.roccolanciotti.uhc.listener.LootNerfListener lootNerf;
   private MobRulesListener mobRules;
   private com.roccolanciotti.uhc.game.WorldRules worldRules;
   private com.roccolanciotti.uhc.kit.KitManager kits;
   private com.roccolanciotti.uhc.hud.CustomScoreboard customScoreboard;
   private CustomRecipeManager customRecipes;
   private WorldService worlds;
   private BorderService border;
   private ScatterService scatter;
   private VersionService versions;
   private VanishService vanish;
   private HudService hud;
   private RulesListener rules;
   private MaceListener mace;
   private ChatListener chat;
   private CombatLoggerService combatLogger;
   private PracticeArenaService arena;
   private AntiDigDownListener antiDigDown;
   private SkinsRestorerHook skinsRestorer;
   private NamespacedKey starKey;
   private NamespacedKey goldenHeadKey;
   private NamespacedKey reviveCrystalKey;
   private NamespacedKey armoredMobKey;
   private NamespacedKey chickenAppleKey;
   private NamespacedKey staffCompassKey;

   public void onEnable() {
      this.saveDefaultConfig();
      // Desde 1.15.0: sección de la API web de estadísticas (apagada por defecto)
      if (!this.getConfig().isConfigurationSection("stats-api")) {
         this.getConfig().set("stats-api.enabled", false);
         this.getConfig().set("stats-api.port", 8085);
         this.getConfig().set("stats-api.bind", "0.0.0.0");
         this.getConfig().set("stats-api.token", "");
         this.getConfig().set("stats-api.cors", true);
         this.saveConfig();
      }
      // Desde 1.9.0 el servidor ya no se reinicia solo al terminar la partida: lo hace un admin con /uhc restart.
      if (!this.getConfig().getBoolean("restart-migrated", false)) {
         this.getConfig().set("restart-after-game", false);
         this.getConfig().set("restart-migrated", true);
         this.saveConfig();
      }
      // Desde 1.9.7 la paleta de equipos usa los colores de Minecraft (nombre sobre la cabeza del mismo color).
      if (this.getConfig().getStringList("teams.colors").contains("#FF8FB1") && this.getConfig().getStringList("teams.colors").contains("#A0522D")) {
         this.getConfig().set("teams.colors", java.util.List.of(
            "#FF5555", "#5555FF", "#55FF55", "#FFFF55", "#FF55FF", "#55FFFF", "#FFAA00",
            "#AA00AA", "#00AA00", "#00AAAA", "#AA0000", "#0000AA", "#FFFFFF", "#AAAAAA"));
         this.saveConfig();
      }

      // Desde 1.9.5 los eliminados pueden espectear la partida desde que mueren.
      if (!this.getConfig().getBoolean("spectators-migrated", false)) {
         this.getConfig().set("game.spectators", "ALWAYS");
         this.getConfig().set("spectators-migrated", true);
         this.saveConfig();
      }
      this.starKey = new NamespacedKey(this, "star");
      this.goldenHeadKey = new NamespacedKey(this, "golden_head");
      this.reviveCrystalKey = new NamespacedKey(this, "revive_crystal");
      this.armoredMobKey = new NamespacedKey(this, "armored_mob");
      this.chickenAppleKey = new NamespacedKey(this, "chicken_apple");
      this.staffCompassKey = new NamespacedKey(this, "staff_compass");
      this.messages = new Messages(this);
      this.messages.load(this.getConfig().getString("language", "es"));
      // Golden Heads: curan más que una manzana de oro (antes duraban lo mismo: 5 s de Regeneración II)
      if (!this.getConfig().getBoolean("migrated.golden-heads-heal", false)) {
         if (this.getConfig().getInt("game.golden-heads-regen-seconds", 5) <= 5) {
            this.getConfig().set("game.golden-heads-regen-seconds", 8);
         }

         if (this.getConfig().getInt("game.golden-heads-absorption-points", 4) <= 4) {
            this.getConfig().set("game.golden-heads-absorption-points", 8);
         }

         this.getConfig().set("migrated.golden-heads-heal", true);
         this.saveConfig();
      }

      // Golden Heads v2: Regeneración II 8 s y 4 corazones de absorción
      if (!this.getConfig().getBoolean("migrated.golden-heads-v2", false)) {
         if (this.getConfig().getInt("game.golden-heads-regen-seconds", 8) == 10) {
            this.getConfig().set("game.golden-heads-regen-seconds", 8);
         }

         this.getConfig().set("migrated.golden-heads-v2", true);
         this.saveConfig();
      }

      this.settings = new SettingsManager(this);
      this.settings.load();
      this.presets = new PresetManager(this);
      this.presets.load();
      this.data = new DataStore(this);
      this.data.load();
      this.teams = new TeamManager(this.messages);
      this.combat = new CombatTracker();
      this.worlds = new WorldService(this);
      this.border = new BorderService(this);
      this.scatter = new ScatterService(this);
      this.game = new GameManager(this);
      this.vanish = new VanishService(this);
      this.drops = new DropPipeline(this);
      this.reviveGuard = new com.roccolanciotti.uhc.game.ReviveGuard(this);
      this.extraListener = new com.roccolanciotti.uhc.listener.ExtraListener(this);
      this.ironman = new com.roccolanciotti.uhc.game.IronmanService(this);
      this.lootNerf = new com.roccolanciotti.uhc.listener.LootNerfListener(this);
      this.customScoreboard = new com.roccolanciotti.uhc.hud.CustomScoreboard(this);
      this.hud = new HudService(this);
      this.versions = new VersionService(this);
      this.rules = new RulesListener(this);
      this.mace = new MaceListener(this);
      this.chat = new ChatListener(this);
      this.coordinator = new ScenarioCoordinator(this);
      boolean resetOnRestart = this.getConfig().getBoolean("reset-on-restart.enabled", true);
      if (resetOnRestart && this.getConfig().getBoolean("reset-on-restart.scenario-settings", false)) {
         this.restoreScenarioSettings();
      }

      this.scenarios = new ScenarioManager(this);
      this.scenarios.load();
      this.kits = new com.roccolanciotti.uhc.kit.KitManager(this);
      this.kits.load();
      this.scenarios.uhcMeetup().seedLibrary();
      this.customRecipes = new CustomRecipeManager(this);
      this.customRecipes.load();
      ReducedDebug.init(this);
      if (this.data.gameRunning()) {
         this.getLogger().warning("El servidor se apagó con una partida en curso: se descarta y se vuelve al lobby.");
         this.data.setGameRunning(false);
      }

      if (resetOnRestart) {
         // Reglas, scenarios, equipos y host empiezan siempre en sus valores predeterminados al prender el server
         this.settings.resetToDefaults();
         this.scenarios.resetToDefaults();
         this.teams.clear();
         if (this.getConfig().getBoolean("reset-on-restart.whitelist-off", true)) {
            org.bukkit.Bukkit.setWhitelist(false);
         }

         this.getLogger().info("Servidor iniciado: configuración de partida restablecida a los valores predeterminados.");
      }

      this.worlds.loadCurrent();
      if (resetOnRestart) {
         // el borde del mundo también vuelve a su tamaño y centro iniciales
         try {
            this.border().applyInitial(this.settings.current());
         } catch (Throwable ex) {
            this.getLogger().warning("No se pudo restablecer el borde: " + ex.getMessage());
         }
      }
      this.loadLobbyWorld();
      this.rules.registerRecipe();
      this.combatLogger = new CombatLoggerService(this);
      this.arena = new PracticeArenaService(this);
      this.antiDigDown = new AntiDigDownListener(this);
      this.mobRules = new MobRulesListener(this);
      this.worldRules = new com.roccolanciotti.uhc.game.WorldRules(this);
      this.worldRules.applyWaitingAll();
      this.skinsRestorer = new SkinsRestorerHook(this);
      this.disenchant = new com.roccolanciotti.uhc.command.Disenchant(this);
      this.register(
         new com.roccolanciotti.uhc.listener.AdvancementListener(this),
         new ConnectionListener(this),
         new DeathListener(this),
         new CombatListener(this),
         new com.roccolanciotti.uhc.listener.FireGuardListener(this),
         new FreezeListener(this),
         new LobbyListener(this),
         new PortalListener(this),
         new SpectatorListener(this),
         this.rules,
         this.mace,
         this.chat,
         this.drops,
         this.reviveGuard,
         this.extraListener,
         this.ironman,
         this.lootNerf,
         this.vanish,
         this.hud,
         this.versions,
         new MenuListener(this),
         this.customRecipes,
         this.combatLogger,
         this.arena,
         this.antiDigDown,
         this.mobRules,
         this.worldRules,
         this.kits,
         this.disenchant,
         new com.roccolanciotti.uhc.gui.ChatInput(this)
      );
      UhcCommand uhc = new UhcCommand(this);
      this.bind("uhc", uhc, uhc);
      this.bind("revive", uhc, uhc);
      // /world (como el otro plugin) = /uhc world
      this.bind("world", (sender, cmd, label, args) -> {
         String[] full = new String[args.length + 1];
         full[0] = "world";
         System.arraycopy(args, 0, full, 1, args.length);
         return uhc.onCommand(sender, this.getCommand("uhc"), "uhc", full);
      }, (sender, cmd, alias, args) -> {
         String[] full = new String[args.length + 1];
         full[0] = "world";
         System.arraycopy(args, 0, full, 1, args.length);
         return uhc.onTabComplete(sender, this.getCommand("uhc"), "uhc", full);
      });
      com.roccolanciotti.uhc.command.AnnounceCommand announce = new com.roccolanciotti.uhc.command.AnnounceCommand(this);
      this.bind("anuncio", announce, announce);
      com.roccolanciotti.uhc.command.DamageCommand damage = new com.roccolanciotti.uhc.command.DamageCommand(this);
      this.bind("damage", damage, damage);
      PlayerCommands player = new PlayerCommands(this, this.chat);

      for (String c : new String[]{"config", "scenarios", "team", "teammsg", "ti", "inv", "kt", "craft", "arena", "coords", "c", "stats", "jugar", "espectar", "dis"}) {
         this.bind(c, player, player);
      }

      this.game.startTimer();
      this.hud.start();
      new com.roccolanciotti.uhc.hud.HeadLocator(this).start();
      this.customScoreboard.start();
      this.ironman.start();
      this.stats = new com.roccolanciotti.uhc.stats.StatsService(this);
      this.stats.start();
      this.statsApi = new com.roccolanciotti.uhc.stats.StatsApi(this, this.stats);
      this.statsApi.start();
      this.captains = new com.roccolanciotti.uhc.team.CaptainsDraft(this);
      this.captains.start();
      new com.roccolanciotti.uhc.hud.SpectatorCoords(this).start();
      this.nametags = new com.roccolanciotti.uhc.hud.NametagService(this);
      this.nametags.start();
      this.mace.start();
      this.getServer().getOnlinePlayers().forEach(this.game::sendToLobby);
      this.getLogger().info("UHC v" + this.getDescription().getVersion() + " habilitado correctamente.");
   }

   public void onDisable() {
      if (this.statsApi != null) {
         this.statsApi.stop();
      }

      if (this.nametags != null) {
         this.nametags.stop();
      }

      com.roccolanciotti.uhc.game.EndGame.stopSlowmo();
      if (this.arena != null) {
         this.arena.clearAllPlaced();
      }

      // Que nadie quede brillando guardado en sus datos al apagar el server
      for (org.bukkit.entity.Player p : org.bukkit.Bukkit.getOnlinePlayers()) {
         p.setGlowing(false);
      }

      if (this.game != null) {
         this.game.stopTimer();
         if (this.game.state().running()) {
            this.getLogger().warning("Se apagó el servidor con una partida en curso: quedará descartada.");
         }
      }

      if (this.customScoreboard != null) {
         this.customScoreboard.stop();
      }

      if (this.hud != null) {
         this.hud.stop();
      }

      if (this.mace != null) {
         this.mace.stop();
      }

      if (this.rules != null) {
         this.rules.unregisterRecipe();
      }

      if (this.scenarios != null && this.scenarios.teamRevive() != null) {
         this.scenarios.teamRevive().unregisterRecipe();
      }

      if (this.customRecipes != null) {
         this.customRecipes.unregisterAll();
      }

      if (this.combatLogger != null) {
         this.combatLogger.removeAll();
      }

      if (this.arena != null) {
         this.arena.closeAndEvacuateAll();
      }
   }

   /**
    * Carga el mundo del lobby si el servidor no lo cargó solo (por ejemplo un lobby en el End
    * con allow-end: false en bukkit.yml, o en el Nether con allow-nether: false).
    */
   /** Vuelve los ajustes de los scenarios (scenarios.yml » settings) a los que trae el plugin. */
   private void restoreScenarioSettings() {
      try {
         java.io.File f = new java.io.File(this.getDataFolder(), "scenarios.yml");
         java.io.InputStream in = this.getResource("scenarios.yml");
         if (in == null || !f.exists()) {
            return;
         }

         org.bukkit.configuration.file.YamlConfiguration jar = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
         org.bukkit.configuration.file.YamlConfiguration disk = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(f);
         disk.set("settings", jar.get("settings"));
         disk.save(f);
         this.getLogger().info("Ajustes de scenarios restablecidos (reset-on-restart.scenario-settings).");
      } catch (Throwable t) {
         this.getLogger().warning("No se pudieron restablecer los ajustes de scenarios: " + t);
      }
   }

   private void loadLobbyWorld() {
      String name = this.getConfig().getString("lobby-world", "world");
      if (name != null && org.bukkit.Bukkit.getWorld(name) == null && com.roccolanciotti.uhc.game.WorldService.worldExists(name)) {
         org.bukkit.World.Environment env = name.endsWith("_the_end")
            ? org.bukkit.World.Environment.THE_END
            : (name.endsWith("_nether") ? org.bukkit.World.Environment.NETHER : org.bukkit.World.Environment.NORMAL);
         try {
            new org.bukkit.WorldCreator(name).environment(env).createWorld();
            this.getLogger().info("Mundo del lobby '" + name + "' cargado.");
         } catch (Throwable t) {
            this.getLogger().warning("No se pudo cargar el mundo del lobby '" + name + "': " + t.getMessage());
         }
      }
   }

   private void register(Listener... listeners) {
      for (Listener l : listeners) {
         this.getServer().getPluginManager().registerEvents(l, this);
      }
   }

   private void bind(String name, CommandExecutor executor, TabCompleter completer) {
      PluginCommand cmd = this.getCommand(name);
      if (cmd == null) {
         this.getLogger().warning("Falta el comando " + name + " en plugin.yml");
      } else {
         cmd.setExecutor(executor);
         cmd.setTabCompleter(completer);
      }
   }

   public void reloadAll() {
      this.reloadConfig();
      if (this.customScoreboard != null) {
         this.customScoreboard.load();
      }

      this.messages.load(this.getConfig().getString("language", "es"));
      this.settings.reloadDefaults();
      this.presets.load();
      this.scenarios.reloadFile();
      if (this.kits != null) {
         this.kits.load();
      }
      if (this.customRecipes != null) {
         this.customRecipes.load();
      }
   }

   public Messages messages() {
      return this.messages;
   }

   public SettingsManager settings() {
      return this.settings;
   }

   public PresetManager presets() {
      return this.presets;
   }

   public DataStore data() {
      return this.data;
   }

   public TeamManager teams() {
      return this.teams;
   }

   public ScenarioManager scenarios() {
      return this.scenarios;
   }

   public WorldService worlds() {
      return this.worlds;
   }

   public BorderService border() {
      return this.border;
   }

   public ScatterService scatter() {
      return this.scatter;
   }

   public CombatTracker combat() {
      return this.combat;
   }

   public GameManager game() {
      return this.game;
   }

   public DropPipeline drops() {
      return this.drops;
   }

   public com.roccolanciotti.uhc.listener.LootNerfListener lootNerf() {
      return this.lootNerf;
   }

   public com.roccolanciotti.uhc.game.IronmanService ironman() {
      return this.ironman;
   }

   public com.roccolanciotti.uhc.hud.CustomScoreboard customScoreboard() {
      return this.customScoreboard;
   }

   public com.roccolanciotti.uhc.game.ReviveGuard reviveGuard() {
      return this.reviveGuard;
   }

   public VanishService vanish() {
      return this.vanish;
   }

   private com.roccolanciotti.uhc.command.Disenchant disenchant;

   public com.roccolanciotti.uhc.command.Disenchant disenchant() {
      return this.disenchant;
   }

   public com.roccolanciotti.uhc.kit.KitManager kits() {
      return this.kits;
   }

   public com.roccolanciotti.uhc.game.WorldRules worldRules() {
      return this.worldRules;
   }

   public MobRulesListener mobRules() {
      return this.mobRules;
   }

   public HudService hud() {
      return this.hud;
   }

   public VersionService versions() {
      return this.versions;
   }

   public RulesListener rules() {
      return this.rules;
   }

   public MaceListener mace() {
      return this.mace;
   }

   public ChatListener chat() {
      return this.chat;
   }

   public NamespacedKey starKey() {
      return this.starKey;
   }

   private com.roccolanciotti.uhc.stats.StatsService stats;

   private com.roccolanciotti.uhc.team.CaptainsDraft captains;
   private com.roccolanciotti.uhc.stats.StatsApi statsApi;
   private com.roccolanciotti.uhc.hud.NametagService nametags;

   public com.roccolanciotti.uhc.stats.StatsApi statsApi() {
      return this.statsApi;
   }

   public com.roccolanciotti.uhc.team.CaptainsDraft captains() {
      return this.captains;
   }

   public com.roccolanciotti.uhc.stats.StatsService stats() {
      return this.stats;
   }

   public NamespacedKey goldenHeadKey() {
      return this.goldenHeadKey;
   }

   public NamespacedKey reviveCrystalKey() {
      return this.reviveCrystalKey;
   }

   public NamespacedKey armoredMobKey() {
      return this.armoredMobKey;
   }

   public NamespacedKey chickenAppleKey() {
      return this.chickenAppleKey;
   }

   public NamespacedKey staffCompassKey() {
      return this.staffCompassKey;
   }

   public ScenarioCoordinator coordinator() {
      return this.coordinator;
   }

   public CustomRecipeManager customRecipes() {
      return this.customRecipes;
   }

   public CombatLoggerService combatLogger() {
      return this.combatLogger;
   }

   public PracticeArenaService arena() {
      return this.arena;
   }

   public AntiDigDownListener antiDigDown() {
      return this.antiDigDown;
   }

   public SkinsRestorerHook skinsRestorer() {
      return this.skinsRestorer;
   }
}
