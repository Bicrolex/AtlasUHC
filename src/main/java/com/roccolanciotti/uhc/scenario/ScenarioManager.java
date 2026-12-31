package com.roccolanciotti.uhc.scenario;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.scenario.impl.Anonymous;
import com.roccolanciotti.uhc.scenario.impl.AntiBurn;
import com.roccolanciotti.uhc.scenario.impl.Anvilless;
import com.roccolanciotti.uhc.scenario.impl.ArmoredMobs;
import com.roccolanciotti.uhc.scenario.impl.ArmoredMobsPlus;
import com.roccolanciotti.uhc.scenario.impl.Backpacks;
import com.roccolanciotti.uhc.scenario.impl.Bandits;
import com.roccolanciotti.uhc.scenario.impl.BareBones;
import com.roccolanciotti.uhc.scenario.impl.BattleSiren;
import com.roccolanciotti.uhc.scenario.impl.BestPve;
import com.roccolanciotti.uhc.scenario.impl.BetaZombies;
import com.roccolanciotti.uhc.scenario.impl.BleedingSweets;
import com.roccolanciotti.uhc.scenario.impl.BloodDiamonds;
import com.roccolanciotti.uhc.scenario.impl.Calculator;
import com.roccolanciotti.uhc.scenario.impl.Chicken;
import com.roccolanciotti.uhc.scenario.impl.ChickenFight;
import com.roccolanciotti.uhc.scenario.impl.ChumpCharity;
import com.roccolanciotti.uhc.scenario.impl.Cupid;
import com.roccolanciotti.uhc.scenario.impl.CutClean;
import com.roccolanciotti.uhc.scenario.impl.DeathChest;
import com.roccolanciotti.uhc.scenario.impl.Diamondless;
import com.roccolanciotti.uhc.scenario.impl.DragonRush;
import com.roccolanciotti.uhc.scenario.impl.Encyclopedia;
import com.roccolanciotti.uhc.scenario.impl.Fallout;
import com.roccolanciotti.uhc.scenario.impl.FireballScenario;
import com.roccolanciotti.uhc.scenario.impl.Fireless;
import com.roccolanciotti.uhc.scenario.impl.GappleRoulette;
import com.roccolanciotti.uhc.scenario.impl.CobwebLimit;
import com.roccolanciotti.uhc.scenario.impl.DiamondLimit;
import com.roccolanciotti.uhc.scenario.impl.LimitedEnchants;
import com.roccolanciotti.uhc.scenario.impl.LungeNerf;
import com.roccolanciotti.uhc.scenario.impl.MaceBan;
import com.roccolanciotti.uhc.scenario.impl.NoBookshelves;
import com.roccolanciotti.uhc.scenario.impl.ExplosiveNerf;
import com.roccolanciotti.uhc.scenario.impl.WindChargeLimit;
import com.roccolanciotti.uhc.scenario.impl.FlowerPower;
import com.roccolanciotti.uhc.scenario.impl.GoneFishing;
import com.roccolanciotti.uhc.scenario.impl.HastyBoys;
import com.roccolanciotti.uhc.scenario.impl.LoveAtFirstSight;
import com.roccolanciotti.uhc.scenario.impl.Shieldless;
import com.roccolanciotti.uhc.scenario.impl.HastyBoys;
import com.roccolanciotti.uhc.scenario.impl.Krenzinator;
import com.roccolanciotti.uhc.scenario.impl.LootLlamas;
import com.roccolanciotti.uhc.scenario.impl.LoveAtFirstSight;
import com.roccolanciotti.uhc.scenario.impl.MysteryScenarios;
import com.roccolanciotti.uhc.scenario.impl.NoClean;
import com.roccolanciotti.uhc.scenario.impl.NoFall;
import com.roccolanciotti.uhc.scenario.impl.Permaglow;
import com.roccolanciotti.uhc.scenario.impl.Permakill;
import com.roccolanciotti.uhc.scenario.impl.PlayerSwap;
import com.roccolanciotti.uhc.scenario.impl.Poltergeist;
import com.roccolanciotti.uhc.scenario.impl.PreambleesGraveRobbers;
import com.roccolanciotti.uhc.scenario.impl.RewardingLongshots;
import com.roccolanciotti.uhc.scenario.impl.RiskyRetrieval;
import com.roccolanciotti.uhc.scenario.impl.SecretTeams;
import com.roccolanciotti.uhc.scenario.impl.SkyHigh;
import com.roccolanciotti.uhc.scenario.impl.SkyblockGraveRobbers;
import com.roccolanciotti.uhc.scenario.impl.SuperHeroes;
import com.roccolanciotti.uhc.scenario.impl.Switcheroo;
import com.roccolanciotti.uhc.scenario.impl.TeamRevive;
import com.roccolanciotti.uhc.scenario.impl.Timber;
import com.roccolanciotti.uhc.scenario.impl.TimeBomb;
import com.roccolanciotti.uhc.scenario.impl.TripleOres;
import com.roccolanciotti.uhc.scenario.impl.UhcMeetup;
import com.roccolanciotti.uhc.scenario.impl.Unbreakable;
import com.roccolanciotti.uhc.scenario.impl.Unscramble;
import com.roccolanciotti.uhc.scenario.impl.Upgrades;
import com.roccolanciotti.uhc.scenario.impl.VeinMiner;
import com.roccolanciotti.uhc.scenario.impl.Webcage;
import com.roccolanciotti.uhc.scenario.impl.XMarksTheSpot;
import com.roccolanciotti.uhc.settings.Options;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;

public final class ScenarioManager {
   private final UHCPlugin plugin;
   private final Map<String, Scenario> scenarios = new LinkedHashMap<>();
   private final Set<String> enabled = new LinkedHashSet<>();
   private File file;
   private YamlConfiguration yaml;
   private CutClean cutClean;
   private TripleOres tripleOres;
   private VeinMiner veinMiner;
   private Diamondless diamondless;
   private BloodDiamonds bloodDiamonds;
   private BleedingSweets bleedingSweets;
   private NoClean noClean;
   private DragonRush dragonRush;
   private UhcMeetup uhcMeetup;
   private TimeBomb timeBomb;
   private DeathChest deathChest;
   private TeamRevive teamRevive;
   private Anonymous anonymous;
   private Anvilless anvilless;
   private ArmoredMobs armoredMobs;
   private ArmoredMobsPlus armoredMobsPlus;
   private Backpacks backpacks;
   private Bandits bandits;
   private BattleSiren battleSiren;
   private BestPve bestPve;
   private BetaZombies betaZombies;
   private Calculator calculator;
   private Chicken chicken;
   private ChickenFight chickenFight;
   private BareBones bareBones;
   private ChumpCharity chumpCharity;
   private Cupid cupid;
   private Encyclopedia encyclopedia;
   private FireballScenario fireball;
   private GappleRoulette gappleRoulette;
   private Krenzinator krenzinator;
   private LootLlamas lootLlamas;
   private LoveAtFirstSight loveAtFirstSight;
   private MysteryScenarios mysteryScenarios;
   private NoFall noFall;
   private Permaglow permaglow;
   private Permakill permakill;
   private PlayerSwap playerSwap;
   private Poltergeist poltergeist;
   private PreambleesGraveRobbers preambleesGraveRobbers;
   private RewardingLongshots rewardingLongshots;
   private RiskyRetrieval riskyRetrieval;
   private SecretTeams secretTeams;
   private SkyHigh skyHigh;
   private SkyblockGraveRobbers skyblockGraveRobbers;
   private SuperHeroes superHeroes;
   private Unbreakable unbreakable;
   private Unscramble unscramble;
   private Upgrades upgrades;
   private Webcage webcage;
   private XMarksTheSpot xMarksTheSpot;
   private Switcheroo switcheroo;
   private Fallout fallout;
   private GoneFishing goneFishing;
   private Shieldless shieldless;
   private MaceBan maceBan;
   private FlowerPower flowerPower;
   private DiamondLimit diamondLimit;

   public ScenarioManager(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   private PvpDamageTracker damageTracker;

   /** Daño PvP de la partida (Damage Surge, PvP Rewards y /damage). */
   public PvpDamageTracker damageTracker() {
      if (this.damageTracker == null) {
         this.damageTracker = new PvpDamageTracker(this.plugin);
         Bukkit.getPluginManager().registerEvents(this.damageTracker, this.plugin);
      }

      return this.damageTracker;
   }

   public void load() {
      this.file = new File(this.plugin.getDataFolder(), "scenarios.yml");
      if (!this.file.exists()) {
         this.plugin.saveResource("scenarios.yml", false);
      }

      this.yaml = YamlConfiguration.loadConfiguration(this.file);
      // Una sola vez: explosivos apagados por defecto (Explosive Nerf activo y en 0%)
      if (!this.yaml.getBoolean("migrated.explosives-off", false)) {
         List<String> on = new ArrayList<>(this.yaml.getStringList("enabled"));
         if (!on.contains("explosive-nerf")) {
            on.add("explosive-nerf");
         }

         this.yaml.set("enabled", on);
         this.yaml.set("settings.explosive-nerf.damage-percent", 0);
         this.yaml.set("migrated.explosives-off", true);
         try {
            this.yaml.save(this.file);
         } catch (IOException ex) {
            this.plugin.getLogger().warning("Error guardando scenarios.yml: " + ex.getMessage());
         }
      }

      if (this.scenarios.isEmpty()) {
         this.cutClean = this.register(new CutClean(this.plugin));
         this.tripleOres = this.register(new TripleOres(this.plugin));
         this.veinMiner = this.register(new VeinMiner(this.plugin));
         this.diamondless = this.register(new Diamondless(this.plugin));
         this.bloodDiamonds = this.register(new BloodDiamonds(this.plugin));
         this.register(new Timber(this.plugin));
         this.register(new HastyBoys(this.plugin));
         this.register(new Fireless(this.plugin));
         this.register(new AntiBurn(this.plugin));
         this.bleedingSweets = this.register(new BleedingSweets(this.plugin));
         this.noClean = this.register(new NoClean(this.plugin));
         this.dragonRush = this.register(new DragonRush(this.plugin));
         this.uhcMeetup = this.register(new UhcMeetup(this.plugin));
         this.timeBomb = new TimeBomb(this.plugin);
         this.deathChest = this.register(new DeathChest(this.plugin));
         this.teamRevive = this.register(new TeamRevive(this.plugin));
         this.anonymous = this.register(new Anonymous(this.plugin));
         this.anvilless = this.register(new Anvilless(this.plugin));
         this.armoredMobs = this.register(new ArmoredMobs(this.plugin));
         this.armoredMobsPlus = this.register(new ArmoredMobsPlus(this.plugin));
         this.backpacks = this.register(new Backpacks(this.plugin));
         this.bandits = this.register(new Bandits(this.plugin));
         this.battleSiren = this.register(new BattleSiren(this.plugin));
         this.bestPve = this.register(new BestPve(this.plugin));
         this.betaZombies = this.register(new BetaZombies(this.plugin));
         this.calculator = this.register(new Calculator(this.plugin));
         this.chicken = new Chicken(this.plugin); // eliminado (se mantiene la instancia por compatibilidad)
         this.chickenFight = new ChickenFight(this.plugin); // eliminado
         this.lootLlamas = this.register(new LootLlamas(this.plugin));
         this.loveAtFirstSight = this.register(new LoveAtFirstSight(this.plugin));
         this.noFall = this.register(new NoFall(this.plugin));
         this.permaglow = this.register(new Permaglow(this.plugin));
         this.permakill = this.register(new Permakill(this.plugin));
         this.playerSwap = this.register(new PlayerSwap(this.plugin));
         this.poltergeist = this.register(new Poltergeist(this.plugin));
         this.preambleesGraveRobbers = this.register(new PreambleesGraveRobbers(this.plugin));
         this.riskyRetrieval = new RiskyRetrieval(this.plugin); // eliminado
         this.secretTeams = this.register(new SecretTeams(this.plugin));
         this.skyblockGraveRobbers = this.register(new SkyblockGraveRobbers(this.plugin));
         this.skyHigh = this.register(new SkyHigh(this.plugin));
         this.unbreakable = this.register(new Unbreakable(this.plugin));
         this.upgrades = this.register(new Upgrades(this.plugin));
         this.unscramble = this.register(new Unscramble(this.plugin));
         this.webcage = this.register(new Webcage(this.plugin));
         this.xMarksTheSpot = this.register(new XMarksTheSpot(this.plugin));
         this.rewardingLongshots = this.register(new RewardingLongshots(this.plugin));
         this.mysteryScenarios = this.register(new MysteryScenarios(this.plugin));
         this.krenzinator = this.register(new Krenzinator(this.plugin));
         this.gappleRoulette = this.register(new GappleRoulette(this.plugin));
         this.fireball = new FireballScenario(this.plugin); // eliminado
         this.cupid = this.register(new Cupid(this.plugin));
         this.chumpCharity = this.register(new ChumpCharity(this.plugin));
         this.bareBones = new BareBones(this.plugin); // eliminado
         this.encyclopedia = new Encyclopedia(this.plugin); // eliminado
         this.superHeroes = this.register(new SuperHeroes(this.plugin));
         this.switcheroo = this.register(new Switcheroo(this.plugin));
         this.fallout = this.register(new Fallout(this.plugin));
         this.goneFishing = this.register(new GoneFishing(this.plugin));
         this.shieldless = this.register(new Shieldless(this.plugin));
         this.flowerPower = this.register(new FlowerPower(this.plugin));
         this.diamondLimit = this.register(new DiamondLimit(this.plugin));
         this.register(new CobwebLimit(this.plugin));
         this.register(new com.roccolanciotti.uhc.scenario.impl.BannedEnchants(this.plugin));
         this.register(new LungeNerf(this.plugin));
         this.maceBan = this.register(new MaceBan(this.plugin));
         this.register(new WindChargeLimit(this.plugin));
         this.register(new NoBookshelves(this.plugin));
         this.register(new com.roccolanciotti.uhc.scenario.impl.LightAnvil(this.plugin));
         this.register(new com.roccolanciotti.uhc.scenario.impl.Notchless(this.plugin));
         this.register(new com.roccolanciotti.uhc.scenario.impl.OakOnly(this.plugin));
         this.register(new com.roccolanciotti.uhc.scenario.impl.CobbleOnly(this.plugin));
         this.register(new com.roccolanciotti.uhc.scenario.impl.OptionScenario(this.plugin, "golden-heads", org.bukkit.Material.GOLDEN_APPLE,
            com.roccolanciotti.uhc.settings.Options.GOLDEN_HEADS, com.roccolanciotti.uhc.settings.OptionCategory.HEALING));
         this.register(new com.roccolanciotti.uhc.scenario.impl.SimpleScenario(this.plugin, "no-strength-2", org.bukkit.Material.BLAZE_POWDER));
         this.register(new com.roccolanciotti.uhc.scenario.impl.SimpleScenario(this.plugin, "no-trades", org.bukkit.Material.EMERALD));
         this.register(new com.roccolanciotti.uhc.scenario.impl.OptionScenario(this.plugin, "friendly-fire", org.bukkit.Material.IRON_SWORD,
            com.roccolanciotti.uhc.settings.Options.FRIENDLY_FIRE, null));
         this.register(new com.roccolanciotti.uhc.scenario.impl.OptionScenario(this.plugin, "combat-log", org.bukkit.Material.ARMOR_STAND,
            com.roccolanciotti.uhc.settings.Options.COMBAT_LOG, com.roccolanciotti.uhc.settings.OptionCategory.COMBAT));
         this.register(new com.roccolanciotti.uhc.scenario.impl.CategoryScenario(this.plugin, "apple-rate", org.bukkit.Material.APPLE,
            com.roccolanciotti.uhc.settings.OptionCategory.APPLES));
         this.register(new com.roccolanciotti.uhc.scenario.impl.CategoryScenario(this.plugin, "sculk-nerf", org.bukkit.Material.SCULK,
            com.roccolanciotti.uhc.settings.OptionCategory.SCULK));
         this.register(new ExplosiveNerf(this.plugin));
         this.register(new com.roccolanciotti.uhc.scenario.impl.Bats(this.plugin));
         this.register(new com.roccolanciotti.uhc.scenario.impl.ChunkApocalypse(this.plugin));
         this.register(new com.roccolanciotti.uhc.scenario.impl.NoMobs(this.plugin));
         this.register(new com.roccolanciotti.uhc.scenario.impl.WaterToGlass(this.plugin));
         this.register(new com.roccolanciotti.uhc.scenario.impl.NoDimensions(this.plugin));
         this.register(new com.roccolanciotti.uhc.scenario.impl.DamageSurge(this.plugin));
         this.register(new com.roccolanciotti.uhc.scenario.impl.PvpRewards(this.plugin));
         this.register(new com.roccolanciotti.uhc.scenario.impl.ScenarioGroup(this.plugin, "diamonds", org.bukkit.Material.DIAMOND,
            java.util.List.of("blood-diamonds", "diamond-limit", "diamondless")));
      }

      // copia de la configuración inicial de cada scenario (archivo + migraciones): se vuelve a ella en cada reset
      this.pristine = this.yaml.saveToString();
      this.resetToDefaults();
   }

   private String pristine;

   public void reloadFile() {
      this.yaml = YamlConfiguration.loadConfiguration(this.file);
      this.pristine = this.yaml.saveToString();
      if (this.teamRevive != null && this.isEnabled("team-revive")) {
         this.teamRevive.registerRecipe();
      }

      if (this.krenzinator != null && this.isEnabled("krenzinator")) {
         this.krenzinator.registerRecipe();
      }
   }

   public void resetToDefaults() {
      // las configuraciones de cada scenario (cantidades, tiempos...) también vuelven a las iniciales
      if (this.pristine != null && this.plugin.getConfig().getBoolean("reset-on-restart.enabled", true)) {
         try {
            this.yaml.loadFromString(this.pristine);
         } catch (Exception ex) {
            this.plugin.getLogger().warning("No se pudo restablecer scenarios.yml: " + ex.getMessage());
         }
      }

      // Pociones, Aldeanos, Mace, etc. siguen a su opción (que ya volvió a los valores del config):
      // no se apagan al reiniciar, si no las pociones/aldeanos quedaban desactivados después de cada partida
      for (String id : new ArrayList<>(this.enabled)) {
         Scenario sc = this.scenarios.get(id);
         if (!(sc instanceof com.roccolanciotti.uhc.scenario.impl.OptionScenario) && !(sc instanceof com.roccolanciotti.uhc.scenario.impl.DimensionScenario)) {
            this.deactivate(id);
         }
      }

      for (String rawId : this.yaml.getStringList("enabled")) {
         String id = this.alias(rawId);
         Scenario sc = this.scenarios.get(id);
         if (sc != null && !(sc instanceof com.roccolanciotti.uhc.scenario.impl.OptionScenario) && !(sc instanceof com.roccolanciotti.uhc.scenario.impl.DimensionScenario)) {
            this.activate(id);
         }
      }

      for (Scenario sc : this.scenarios.values()) {
         if (sc instanceof com.roccolanciotti.uhc.scenario.impl.OptionScenario os) {
            os.syncFromOption();
         } else if (sc instanceof com.roccolanciotti.uhc.scenario.impl.DimensionScenario ds) {
            ds.syncFromOption();
         }
      }
   }

   private <T extends Scenario> T register(T s) {
      this.scenarios.put(s.id(), s);
      return s;
   }

   public YamlConfiguration file() {
      return this.yaml;
   }

   /**
    * Las configuraciones de scenarios que el host cambia en el juego son de la partida: con
    * reset-on-restart (por defecto) no se escriben al archivo, así al reiniciar vuelven a los valores iniciales.
    */
   public void save() {
      if (this.plugin.getConfig().getBoolean("reset-on-restart.enabled", true)) {
         return;
      }

      this.saveToDisk();
   }

   public void saveToDisk() {
      if (this.yaml != null && this.file != null) {
         try {
            this.yaml.save(this.file);
         } catch (IOException var2) {
            this.plugin.getLogger().warning("Error guardando scenarios.yml: " + var2.getMessage());
         }
      }
   }

   public List<Scenario> all() {
      return new ArrayList<>(this.scenarios.values());
   }

   public List<Scenario> enabledScenarios() {
      List<Scenario> out = new ArrayList<>();

      for (String id : this.enabled) {
         out.add(this.scenarios.get(id));
      }

      return out;
   }

   public List<String> enabledIds() {
      return new ArrayList<>(this.enabled);
   }

   public Scenario get(String id) {
      return this.scenarios.get(id);
   }

   public boolean isEnabled(String id) {
      return this.enabled.contains(id);
   }

   private void activate(String id) {
      Scenario s = this.scenarios.get(id);
      if (s != null && !(s instanceof com.roccolanciotti.uhc.scenario.impl.ScenarioGroup) && this.enabled.add(id)) {
         Bukkit.getPluginManager().registerEvents(s, this.plugin);
         s.onEnable();
      }
   }

   private void deactivate(String id) {
      Scenario s = this.scenarios.get(id);
      if (s != null && this.enabled.remove(id)) {
         HandlerList.unregisterAll(s);
         s.onDisable();
      }
   }

   public boolean set(String id, boolean on, CommandSender by) {
      id = this.alias(id);
      Scenario s = this.scenarios.get(id);
      if (s == null || s instanceof com.roccolanciotti.uhc.scenario.impl.ScenarioGroup) {
         return false;
      } else if (on == this.enabled.contains(id)) {
         return true;
      } else {
         if (on) {
            String incomp = this.plugin.coordinator().checkIncompatibility(id);
            if (incomp != null) {
               by.sendMessage(incomp);
               return false;
            }

            if (id.equals("armored-mobs") && this.isEnabled("armored-mobs-plus")) {
               this.plugin.messages().send(by, "scenario.incompatible", "other", this.plugin.messages().plain("scenario.armored-mobs-plus.name"));
               return false;
            }

            if (id.equals("armored-mobs-plus") && this.isEnabled("armored-mobs")) {
               this.plugin.messages().send(by, "scenario.incompatible", "other", this.plugin.messages().plain("scenario.armored-mobs.name"));
               return false;
            }

            if (this.plugin.game().state() != GameState.LOBBY && this.plugin.game().settings().choice(Options.TEAM_MODE).equals("FFA")) {
               if (id.equals("team-revive")) {
                  this.plugin.messages().send(by, "validate.teamrevive-needs-teams");
                  return false;
               }

               if (id.equals("chicken-fight")) {
                  this.plugin.messages().send(by, "validate.chickenfight-needs-teams");
                  return false;
               }
            }

            if (id.equals("team-revive") && !this.teamRevive.validateRecipe()) {
               this.plugin.messages().send(by, "validate.teamrevive-invalid-recipe");
               return false;
            }

            this.activate(id);
         } else {
            this.deactivate(id);
         }

         String name = this.plugin.messages().plain("scenario." + id + ".name");
         this.plugin.messages().broadcast(on ? "scenario.enabled" : "scenario.disabled", "scenario", name);
         this.plugin.game().logAdmin(on ? "scenario-on" : "scenario-off", by.getName(), Map.of("scenario", id));
         return true;
      }
   }

   public void setExactly(List<String> rawIds) {
      List<String> ids = new ArrayList<>();
      for (String raw : rawIds) {
         ids.add(this.alias(raw));
      }

      for (String id : new ArrayList<>(this.enabled)) {
         if (!ids.contains(id)) {
            this.deactivate(id);
         }
      }

      for (String idx : ids) {
         if (this.scenarios.containsKey(idx) && (!idx.equals("armored-mobs-plus") || !this.enabled.contains("armored-mobs"))) {
            this.activate(idx);
         }
      }
   }

   public void onKill(Player killer, Player victim, Location where) {
      this.plugin.drops().processPlayerKillRewards(killer, victim, where);
   }

   public void onKill(Player killer) {
      this.onKill(killer, null, killer != null ? killer.getLocation() : null);
   }

   public void tick(long elapsedSeconds) {
      for (Scenario s : this.scenarios.values()) {
         if (s instanceof PeriodicScenario ps && s.enabled()) {
            ps.tick(elapsedSeconds);
         }
      }
   }

   public void onPvpEnabled() {
      if (this.isEnabled("poltergeist")) {
         this.poltergeist.onPvpEnabled();
      }
   }

   public void onPause() {
      if (this.isEnabled("death-chest")) {
         this.timeBomb.onPause();
      }
   }

   public void onResume() {
      if (this.isEnabled("death-chest")) {
         this.timeBomb.onResume();
      }
   }

   public void onMeetupStarted() {
   }

   public void onGameStart() {
      if (this.isEnabled("risky-retrieval")) {
         this.riskyRetrieval.spawnChests();
      }

      if (this.isEnabled("anonymous")) {
         this.anonymous.disguiseAllLiving();
      }
   }

   public boolean deathChestEnabled() {
      return this.isEnabled("death-chest");
   }

   public Runnable spawnDeathChest(Location where, String owner, List<ItemStack> items) {
      return this.deathChest.spawn(where, owner, items);
   }

   public void onPrepared(Player p) {
      if (this.isEnabled("uhc-meetup")) {
         this.uhcMeetup.giveKit(p);
      }

      if (this.isEnabled("chicken")) {
         this.chicken.applyTo(p);
      }

      if (this.isEnabled("best-pve")) {
         this.bestPve.onPlayerPrepared(p);
      }

      if (this.isEnabled("superheroes")) {
         this.superHeroes.applyTo(p);
      }

      if (this.isEnabled("poltergeist")) {
         this.poltergeist.onPlayerPrepared(p);
      }

      if (this.isEnabled("permaglow") && this.permaglow.isGlowingActive()) {
         this.permaglow.applyTo(p);
      }

      if (this.isEnabled("gone-fishing")) {
         this.goneFishing.giveKit(p);
      }

      if (this.isEnabled("sky-high")) {
         this.skyHigh.giveDirt(p);
      }

      if (this.isEnabled("flower-power")) {
         this.flowerPower.giveKit(p);
      }

      if (this.isEnabled("mace-ban")) {
         this.maceBan.strip(p);
      }

      if (this.isEnabled("shieldless")) {
         this.shieldless.strip(p);
      }
   }

   public void resetRuntime() {
      this.damageTracker().reset();
      this.scenarios.values().forEach(Scenario::reset);
      this.timeBomb.reset();
      if (this.plugin.reviveGuard() != null) {
         this.plugin.reviveGuard().reset();
      }

      if (this.plugin.lootNerf() != null) {
         this.plugin.lootNerf().reset();
      }

      com.roccolanciotti.uhc.game.ResultTracker.reset();
      com.roccolanciotti.uhc.game.EndGame.reset();
   }

   public CutClean cutClean() {
      return this.cutClean;
   }

   public TripleOres tripleOres() {
      return this.tripleOres;
   }

   public VeinMiner veinMiner() {
      return this.veinMiner;
   }

   public Diamondless diamondless() {
      return this.diamondless;
   }

   public BloodDiamonds bloodDiamonds() {
      return this.bloodDiamonds;
   }

   public NoClean noClean() {
      return this.noClean;
   }

   public DragonRush dragonRush() {
      return this.dragonRush;
   }

   public TeamRevive teamRevive() {
      return this.teamRevive;
   }

   public Anonymous anonymous() {
      return this.anonymous;
   }

   public Anvilless anvilless() {
      return this.anvilless;
   }

   public ArmoredMobs armoredMobs() {
      return this.armoredMobs;
   }

   public ArmoredMobsPlus armoredMobsPlus() {
      return this.armoredMobsPlus;
   }

   public Backpacks backpacks() {
      return this.backpacks;
   }

   public Bandits bandits() {
      return this.bandits;
   }

   public BattleSiren battleSiren() {
      return this.battleSiren;
   }

   public BestPve bestPve() {
      return this.bestPve;
   }

   public BetaZombies betaZombies() {
      return this.betaZombies;
   }

   public BleedingSweets bleedingSweets() {
      return this.bleedingSweets;
   }

   public Calculator calculator() {
      return this.calculator;
   }

   public Chicken chicken() {
      return this.chicken;
   }

   public ChickenFight chickenFight() {
      return this.chickenFight;
   }

   public BareBones bareBones() {
      return this.bareBones;
   }

   public ChumpCharity chumpCharity() {
      return this.chumpCharity;
   }

   public Cupid cupid() {
      return this.cupid;
   }

   public Encyclopedia encyclopedia() {
      return this.encyclopedia;
   }

   public FireballScenario fireball() {
      return this.fireball;
   }

   public GappleRoulette gappleRoulette() {
      return this.gappleRoulette;
   }

   public Krenzinator krenzinator() {
      return this.krenzinator;
   }

   public LootLlamas lootLlamas() {
      return this.lootLlamas;
   }

   public LoveAtFirstSight loveAtFirstSight() {
      return this.loveAtFirstSight;
   }

   public MysteryScenarios mysteryScenarios() {
      return this.mysteryScenarios;
   }

   public NoFall noFall() {
      return this.noFall;
   }

   public Permaglow permaglow() {
      return this.permaglow;
   }

   public Permakill permakill() {
      return this.permakill;
   }

   public PlayerSwap playerSwap() {
      return this.playerSwap;
   }

   public Poltergeist poltergeist() {
      return this.poltergeist;
   }

   public PreambleesGraveRobbers preambleesGraveRobbers() {
      return this.preambleesGraveRobbers;
   }

   public RewardingLongshots rewardingLongshots() {
      return this.rewardingLongshots;
   }

   public RiskyRetrieval riskyRetrieval() {
      return this.riskyRetrieval;
   }

   public SecretTeams secretTeams() {
      return this.secretTeams;
   }

   public SkyHigh skyHigh() {
      return this.skyHigh;
   }

   public SkyblockGraveRobbers skyblockGraveRobbers() {
      return this.skyblockGraveRobbers;
   }

   public SuperHeroes superHeroes() {
      return this.superHeroes;
   }

   public Unbreakable unbreakable() {
      return this.unbreakable;
   }

   public Unscramble unscramble() {
      return this.unscramble;
   }

   public Upgrades upgrades() {
      return this.upgrades;
   }

   public Webcage webcage() {
      return this.webcage;
   }

   public XMarksTheSpot xMarksTheSpot() {
      return this.xMarksTheSpot;
   }

   public Switcheroo switcheroo() {
      return this.switcheroo;
   }

   public Fallout fallout() {
      return this.fallout;
   }

   public GoneFishing goneFishing() {
      return this.goneFishing;
   }

   public TimeBomb timeBomb() {
      return this.timeBomb;
   }

   public UhcMeetup uhcMeetup() {
      return this.uhcMeetup;
   }

   public DeathChest deathChest() {
      return this.deathChest;
   }

   public HastyBoys hastyBoys() {
      return (HastyBoys)this.scenarios.get("hasty-boys");
   }

   public Shieldless shieldless() {
      return this.shieldless;
   }

   public FlowerPower flowerPower() {
      return this.flowerPower;
   }

   public DiamondLimit diamondLimit() {
      return this.diamondLimit;
   }

   /** "time-bomb" ya no existe como scenario aparte: es Death Chest con explosión. */
   private String alias(String id) {
      if ("time-bomb".equals(id)) {
         if (this.yaml != null) {
            this.yaml.set("settings.death-chest.explode", true);
         }

         return "death-chest";
      } else {
         return id;
      }
   }
}
