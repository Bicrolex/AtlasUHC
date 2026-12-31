package com.roccolanciotti.uhc.game;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.gui.OptionFormat;
import com.roccolanciotti.uhc.gui.StaffCompass;
import com.roccolanciotti.uhc.gui.StarItem;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Option;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.staff.ReducedDebug;
import com.roccolanciotti.uhc.team.Team;
import com.roccolanciotti.uhc.util.Durations;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.SafeLocations;
import com.roccolanciotti.uhc.util.Sounds;
import com.roccolanciotti.uhc.util.Text;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.title.Title.Times;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.World.Environment;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class GameManager {
   private static final long TIMER_TICKS = 5L;
   private static final int REVIVE_PROTECTION_TICKS = 1800;
   private final UHCPlugin plugin;
   private volatile GameState state = GameState.LOBBY;
   private volatile boolean paused;
   private final GameClock clock = new GameClock();
   private final Map<UUID, PlayerData> players = new LinkedHashMap<>();
   private final Set<UUID> aliveView = ConcurrentHashMap.newKeySet();
   private final Set<UUID> revivingInProgress = ConcurrentHashMap.newKeySet();
   private final Map<UUID, Location> deathLocations = new HashMap<>();
   private final Set<UUID> staffSpectators = new HashSet<>();
   private final Set<String> fired = new HashSet<>();
   private final Map<UUID, Boolean> debugSent = new HashMap<>();
   private UUID host;
   private String hostName;
   private GameLog log;
   private final UnifiedGameTicker ticker;
   private boolean dragonDead;
   private long finishAt;
   private boolean restarting;
   private int pveKills;
   private long freezeStartMillis;
   private long stableSinceMillis = -1L;
   private long lastFreezeSecond = -1L;
   private long countdownEndMillis = -1L;
   private long lastCountdownShown = -1L;
   private boolean forceRequested;

   public GameManager(UHCPlugin plugin) {
      this.plugin = plugin;
      this.ticker = new UnifiedGameTicker(plugin, this);
   }

   public void startTimer() {
      this.ticker.start();
   }

   public void stopTimer() {
      this.ticker.stop();
   }

   public UnifiedGameTicker ticker() {
      return this.ticker;
   }

   public GameState state() {
      return this.state;
   }

   public boolean paused() {
      return this.paused;
   }

   public boolean isDeveloperMode() {
      return this.settings().bool(Options.DEVELOPER_MODE);
   }

   public void setDeveloperMode(boolean value) {
      this.settings().set(Options.DEVELOPER_MODE, value);
   }

   public GameSettings settings() {
      return this.plugin.settings().current();
   }

   public long elapsed() {
      return this.clock.seconds();
   }

   public long clockMillis() {
      return this.clock.millis();
   }

   public UUID host() {
      return this.host;
   }

   public String hostName() {
      return this.hostName;
   }

   public int countdown() {
      return this.countdownEndMillis < 0L ? -1 : (int)Math.max(0L, (this.countdownEndMillis - System.currentTimeMillis() + 999L) / 1000L);
   }

   public boolean dragonDead() {
      return this.dragonDead;
   }

   public int pveKills() {
      return this.pveKills;
   }

   public boolean frozen() {
      return this.state == GameState.SCATTERING || this.state == GameState.FROZEN || this.paused && this.state.playing();
   }

   public PlayerData data(UUID uuid) {
      return this.players.get(uuid);
   }

   public boolean isParticipant(UUID uuid) {
      return this.players.containsKey(uuid);
   }

   public boolean isAlive(UUID uuid) {
      PlayerData d = this.players.get(uuid);
      return d != null && d.alive() && this.state.running();
   }

   public boolean isAliveAsync(UUID uuid) {
      return this.state.running() && this.aliveView.contains(uuid);
   }

   public List<PlayerData> participants() {
      return new ArrayList<>(this.players.values());
   }

   public int aliveCount() {
      return (int)this.players.values().stream().filter(PlayerData::alive).count();
   }

   public Set<UUID> aliveUuids() {
      return Collections.unmodifiableSet(this.aliveView);
   }

   public List<PlayerData> topKills(int n) {
      return this.players.values().stream().filter(d -> d.kills() > 0).sorted(Comparator.comparingInt(PlayerData::kills).reversed()).limit(n).toList();
   }

   public Set<Team> aliveTeams() {
      Set<Team> alive = new LinkedHashSet<>();

      for (PlayerData d : this.players.values()) {
         if (d.alive()) {
            Team t = this.plugin.teams().teamOf(d.uuid());
            if (t != null) {
               alive.add(t);
            }
         }
      }

      return alive;
   }

   public boolean isStaffSpectator(UUID uuid) {
      return this.staffSpectators.contains(uuid);
   }

   public boolean hasFired(String event) {
      return this.fired.contains(event);
   }

   private static boolean isAdmin(CommandSender s) {
      return s.hasPermission("uhc.admin");
   }

   private Messages msg() {
      return this.plugin.messages();
   }

   private long lateLimitSeconds() {
      int late = this.settings().integer(Options.LATE_SCATTER_TIME);
      return late < 0 ? this.settings().integer(Options.PVP_TIME) : late;
   }

   public boolean lateJoinOpen() {
      return this.state.playing() && !this.paused && this.elapsed() < this.lateLimitSeconds();
   }

   private void refreshAliveView() {
      this.aliveView.clear();

      for (PlayerData d : this.players.values()) {
         if (d.alive()) {
            this.aliveView.add(d.uuid());
         }
      }
   }

   public boolean canSpectate(Player p) {
      if (!isAdmin(p) && this.state != GameState.FINISHED) {
         String var2 = this.settings().choice(Options.SPECTATORS);

         return switch (var2) {
            case "ALWAYS" -> true;
            case "AFTER_BORDER" -> this.plugin.border().closed();
            default -> false;
         };
      } else {
         return true;
      }
   }

   public boolean restrictedSpectator(Player p) {
      return this.state.running() && p.getGameMode() == GameMode.SPECTATOR && !isAdmin(p) && this.plugin.worlds().isUhcWorld(p.getWorld());
   }

   public void refreshDebugInfo(Player p, boolean force) {
      if (ReducedDebug.available()) {
         boolean worldRule = Boolean.TRUE.equals(p.getWorld().getGameRuleValue(GameRules.REDUCED_DEBUG_INFO));
         boolean reduced = this.restrictedSpectator(p) || worldRule;
         Boolean last = this.debugSent.get(p.getUniqueId());
         if (force || last == null || last != reduced) {
            this.debugSent.put(p.getUniqueId(), reduced);
            ReducedDebug.set(p, reduced);
         }
      }
   }

   public void forgetDebugInfo(UUID u) {
      this.debugSent.remove(u);
   }

   private void enforceSpectators() {
      if (this.state.running()) {
         for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR
               && !this.isAlive(p.getUniqueId())
               && !isAdmin(p)
               && this.plugin.worlds().isUhcWorld(p.getWorld())
               && !this.canSpectate(p)) {
               this.sendToLobby(p);
               this.msg().send(p, "spectate.revoked");
            }
         }
      }
   }

   public void setHost(Player target, CommandSender by) {
      this.host = target.getUniqueId();
      this.hostName = target.getName();
      this.msg().broadcast("host.assigned", "player", target.getName());
      this.logAdmin("host", by.getName(), Map.of("host", target.getName()));
   }

   public void start(CommandSender sender) {
      if (this.state != GameState.LOBBY) {
         this.msg().send(sender, "game.already-running");
      } else if (this.plugin.worlds().busy()) {
         this.msg().send(sender, "world.busy");
      } else {
         List<Player> candidates = new ArrayList<>();

         for (Player p : Bukkit.getOnlinePlayers()) {
            if (!this.staffSpectators.contains(p.getUniqueId()) && !this.plugin.vanish().isVanished(p)) {
               candidates.add(p);
            }
         }

         GameSettings s = this.settings();
         List<Component> errors = Validator.validate(this.plugin, s, candidates.size());
         if (!errors.isEmpty()) {
            this.msg().send(sender, "validate.header", "count", String.valueOf(errors.size()));
            errors.forEach(e -> sender.sendMessage(Component.text(" - ").append(e)));
         } else if ("CAPTAINS".equals(s.choice(Options.TEAM_MODE)) && this.plugin.captains() != null && !this.plugin.captains().consumeCompleted()) {
            // Modo capitanes: primero se eligen los equipos por turnos; al terminar vuelve a llamar a start()
            this.plugin.captains().begin(sender, candidates.stream().<UUID>map(OfflinePlayer::getUniqueId).toList());
         } else {
            this.paused = false;
            if (this.plugin.arena() != null) {
               this.plugin.arena().closeAndEvacuateAll();
            }

            this.clock.reset();
            this.dragonDead = false;
            this.pveKills = 0;
            this.fired.clear();
            this.players.clear();
            this.deathLocations.clear();
            this.plugin.combat().clearAll();
            this.plugin.border().reset();
            List<UUID> ids = candidates.stream().<UUID>map(OfflinePlayer::getUniqueId).toList();
            this.plugin.teams().assignForStart(s.choice(Options.TEAM_MODE), s.integer(Options.TEAM_SIZE), ids,
               this.plugin.getConfig().getBoolean("teams.randomize-fill", true));

            for (Player px : candidates) {
               this.players.put(px.getUniqueId(), new PlayerData(px.getUniqueId(), px.getName()));
            }

            this.refreshAliveView();
            String id = Integer.toHexString(ThreadLocalRandom.current().nextInt(1048576, 16777215));
            this.log = new GameLog(id);
            this.log.header("host", this.hostName);
            this.log.header("world", this.plugin.worlds().overworldName());
            this.log.header("world-type", this.plugin.data().currentWorldType());
            this.log.header("world-selected", this.plugin.data().worldSelected());
            this.log.header("seed", this.plugin.data().currentSeed());
            this.log.header("settings", s.asMap());
            this.log.header("scenarios-at-start", this.plugin.scenarios().enabledIds());
            this.plugin.data().setWorldUsed(true);
            this.plugin.data().setGameRunning(true);
            World over = this.plugin.worlds().overworld();
            this.plugin.border().applyInitial(s);
            this.plugin.mobRules().refresh(true);
            if (this.plugin.scenarios().isEnabled("dragon-rush")) {
               this.plugin.scenarios().dragonRush().buildPortal(over);
            }

            this.state = GameState.SCATTERING;
            this.msg().broadcast("game.scattering", "count", String.valueOf(candidates.size()));
            if (this.plugin.scenarios().isEnabled("anonymous")) {
               this.plugin.scenarios().anonymous().disguiseAllLiving();
            }

            List<List<Player>> groups = new ArrayList<>();

            for (Team t : this.plugin.teams().teams()) {
               List<Player> online = new ArrayList<>();

               for (UUID u : new ArrayList<>(t.members())) {
                  Player px = Bukkit.getPlayer(u);
                  if (px != null) {
                     online.add(px);
                  }
               }

               if (!online.isEmpty()) {
                  groups.add(online);
               }
            }

            WorldBorder b = over.getWorldBorder();
            double half = b.getSize() / 2.0 - 10.0;
            this.plugin
               .scatter()
               .scatter(
                  over,
                  b.getCenter().getX(),
                  b.getCenter().getZ(),
                  half,
                  this.plugin.getConfig().getInt("scatter.min-distance", 100),
                  groups,
                  this::preparePlayer,
                  this::enterFrozen
               );

            for (UUID ux : this.staffSpectators) {
               Player px = Bukkit.getPlayer(ux);
               if (px != null) {
                  this.makeSpectator(px);
               }
            }
         }
      }
   }

   private void enterFrozen() {
      if (this.state == GameState.SCATTERING) {
         this.state = GameState.FROZEN;
         this.freezeStartMillis = System.currentTimeMillis();
         this.stableSinceMillis = -1L;
         this.lastFreezeSecond = -1L;
         this.countdownEndMillis = -1L;
         this.msg().broadcast("game.frozen");
         if (this.forceRequested) {
            this.forceRequested = false;
            this.startCountdown();
         }
      }
   }

   public void forceStart(CommandSender sender) {
      if (this.state == GameState.SCATTERING) {
         this.forceRequested = true;
         this.msg().send(sender, "game.force-queued");
      } else {
         if (this.state != GameState.FROZEN || this.countdownEndMillis >= 0L) {
            this.msg().send(sender, "game.force-invalid");
            return;
         }

         this.startCountdown();
      }

      this.logAdmin("force-start", sender.getName(), Map.of());
   }

   private void startCountdown() {
      int seconds = Math.max(1, this.plugin.getConfig().getInt("freeze.countdown-seconds", 10));
      this.countdownEndMillis = System.currentTimeMillis() + seconds * 1000L;
      this.lastCountdownShown = -1L;
   }

   private void beginGame() {
      this.state = GameState.GRACE;
      this.choseSpectate.clear();
      this.lateJoiners.clear();
      this.plugin.scenarios().damageTracker().reset();
      this.plugin.scenarios().get("damage-surge").reset();
      this.plugin.scenarios().get("pvp-rewards").reset();
      if (this.plugin.stats() != null) {
         this.plugin.stats().onGameStart();
      }

      this.clock.start();
      this.countdownEndMillis = -1L;
      this.msg().broadcast("game.started", "pvp", Durations.display(this.settings().integer(Options.PVP_TIME)));
      Title title = Title.title(
         this.msg().get("title.go"), this.msg().get("title.go-sub"), Times.times(Duration.ofMillis(200L), Duration.ofSeconds(2L), Duration.ofMillis(500L))
      );

      for (Player p : Bukkit.getOnlinePlayers()) {
         if (this.plugin.worlds().isUhcWorld(p.getWorld())) {
            p.showTitle(title);
         }
      }

      this.plugin.worldRules().onGameBegin();
      this.log.event(0L, "START", Map.of("players", this.players.size(), "teams", this.plugin.teams().teams().size()));
      this.plugin.scenarios().onGameStart();
   }

   void tick() {
      switch (this.state) {
         case FROZEN:
            this.freezeTick();
            break;
         case GRACE:
         case PVP:
         case MEETUP:
            if (!this.paused) {
               this.gameTick();
            }
            break;
         case FINISHED:
            if (!this.restarting && System.currentTimeMillis() >= this.finishAt) {
               this.endOfGame();
            }
      }
   }

   private void freezeTick() {
      long now = System.currentTimeMillis();
      if (this.countdownEndMillis >= 0L) {
         long left = (this.countdownEndMillis - now + 999L) / 1000L;
         if (left <= 0L) {
            this.beginGame();
         } else {
            if (left != this.lastCountdownShown) {
               this.lastCountdownShown = left;
               Title t = Title.title(
                  this.msg().get("title.countdown", "seconds", String.valueOf(left)),
                  Component.empty(),
                  Times.times(Duration.ZERO, Duration.ofMillis(1100L), Duration.ZERO)
               );

               for (UUID u : this.players.keySet()) {
                  Player p = Bukkit.getPlayer(u);
                  if (p != null) {
                     p.showTitle(t);
                  }
               }
            }
         }
      } else {
         long second = now / 1000L;
         if (second != this.lastFreezeSecond) {
            this.lastFreezeSecond = second;
            double tps = currentTps();
            double minTps = this.plugin.getConfig().getDouble("freeze.min-tps", 19.5);
            if (tps >= minTps) {
               if (this.stableSinceMillis < 0L) {
                  this.stableSinceMillis = now;
               }
            } else {
               this.stableSinceMillis = -1L;
            }

            Component bar = this.msg().get("freeze.waiting", "tps", String.format("%.1f", tps));

            for (Player p : Bukkit.getOnlinePlayers()) {
               p.sendActionBar(bar);
            }

            long stableNeeded = this.plugin.getConfig().getInt("freeze.stable-seconds", 5) * 1000L;
            if (this.stableSinceMillis >= 0L && now - this.stableSinceMillis >= stableNeeded) {
               this.startCountdown();
            } else if (now - this.freezeStartMillis >= this.plugin.getConfig().getInt("freeze.max-wait-seconds", 60) * 1000L) {
               this.log.event(0L, "WARNING", Map.of("message", "TPS bajo al iniciar", "tps", tps));
               this.msg().broadcast("freeze.timeout");
               this.startCountdown();
            }
         }
      }
   }

   public static double currentTps() {
      double mspt = Bukkit.getServer().getAverageTickTime();
      return mspt <= 50.0 ? 20.0 : 1000.0 / mspt;
   }

   private boolean once(String key, boolean condition) {
      return condition && this.fired.add(key);
   }

   private void gameTick() {
      long ms = this.clock.millis();
      long now = ms / 1000L;
      GameSettings s = this.settings();
      long pvp = s.integer(Options.PVP_TIME);
      long meetup = s.integer(Options.MEETUP_TIME);

      for (int warn : new int[]{300, 60}) {
         if (this.once("pvp-warn-" + warn, !this.fired.contains("pvp") && pvp - warn > 0L && now >= pvp - warn && now < pvp)) {
            this.msg().broadcast("announce.pvp-soon", "minutes", String.valueOf(warn / 60));
         }

         if (this.once("meetup-warn-" + warn, !this.fired.contains("meetup") && meetup - warn > 0L && now >= meetup - warn && now < meetup)) {
            this.msg().broadcast("announce.meetup-soon", "minutes", String.valueOf(warn / 60));
         }
      }

      if (this.once("pvp", this.state == GameState.GRACE && now >= pvp)) {
         this.state = GameState.PVP;
         Announcements.fire("pvp", false);
         Sounds.play(this.plugin, "pvp");
         this.log.event(now, "PVP", Map.of());
         this.plugin.scenarios().onPvpEnabled();
         if (this.plugin.hud() != null) {
            this.plugin.hud().forceRefreshAnonymous();
         }
      }

      if (this.once("late-closed", now >= this.lateLimitSeconds())) {
         this.msg().broadcast("announce.late-closed");
         this.autoSpectateLobby();
      }

      if (this.once("final-heal", s.bool(Options.FINAL_HEAL) && now >= s.integer(Options.FINAL_HEAL_TIME))) {
         this.finalHeal();
      }

      if (this.once("meetup", now >= meetup)) {
         this.state = GameState.MEETUP;
         Announcements.fire("meetup", false);
         Sounds.play(this.plugin, "meetup");
         this.log.event(now, "MEETUP", Map.of("mode", s.choice(Options.MEETUP_MODE)));
         long deadline = now + this.plugin.getConfig().getInt("meetup-reconnect-seconds", 300);

         for (PlayerData d : this.players.values()) {
            if (d.alive() && !d.online()) {
               d.setOfflineDeadline(deadline);
            }
         }

         if (this.plugin.scenarios().isEnabled("team-revive") && !this.plugin.scenarios().teamRevive().allowInMeetup()) {
            this.clearAllPendingTeamRevives();
         }

         this.plugin.border().startMeetup(s, ms);
         this.plugin.scenarios().onMeetupStarted();
      }

      this.plugin.border().tick(s, ms);
      this.plugin.scenarios().tick(now);

      for (PlayerData dx : new ArrayList<>(this.players.values())) {
         if (dx.alive() && !dx.online() && dx.offlineDeadline() >= 0L && now >= dx.offlineDeadline()) {
            this.eliminateOffline(dx);
         }
      }
   }

   private void finalHeal() {
      for (PlayerData d : this.players.values()) {
         Player p = Bukkit.getPlayer(d.uuid());
         if (d.alive() && p != null) {
            this.heal(p);
         }
      }

      this.msg().broadcast("announce.final-heal");
      this.log.event(this.elapsed(), "FINAL_HEAL", Map.of());
   }

   public void pause(CommandSender sender) {
      if (this.state.playing() && !this.paused) {
         this.paused = true;
         this.clock.pause();
         this.plugin.border().pause();
         this.plugin.scenarios().onPause();
         this.msg().broadcast("game.paused");
         this.logAdmin("pause", sender.getName(), Map.of());
      } else {
         this.msg().send(sender, "game.pause-invalid");
      }
   }

   public void resume(CommandSender sender) {
      if (!this.paused) {
         this.msg().send(sender, "game.resume-invalid");
      } else {
         this.paused = false;
         this.clock.resume();
         this.plugin.border().resume(this.settings(), this.clock.millis());
         this.plugin.scenarios().onResume();
         this.msg().broadcast("game.resumed");
         this.logAdmin("resume", sender.getName(), Map.of());
      }
   }

   public void cancel(CommandSender sender) {
      if (!this.state.running() && this.state != GameState.FINISHED) {
         this.msg().send(sender, "game.not-running");
      } else {
         this.logAdmin("cancel", sender.getName(), Map.of());
         this.saveLog("CANCELLED", null);
         Bukkit.setWhitelist(true);
         this.resetToLobby();
         boolean kickAdmins = this.plugin.getConfig().getBoolean("cancel.kick-admins", true);
         Component reason = this.msg().get("game.cancel-kick", "discord", this.plugin.getConfig().getString("discord-link", ""));

         for (Player p : new ArrayList<>(Bukkit.getOnlinePlayers())) {
            if (kickAdmins || !isAdmin(p)) {
               p.kick(reason);
            }
         }

         this.msg().broadcast("game.cancelled");
      }
   }

   private void checkVictory() {
      if (this.state.running()) {
         Set<Team> alive = this.aliveTeams();
         if (this.plugin.scenarios().isEnabled("dragon-rush")) {
            if (alive.isEmpty()) {
               this.finish(null, "DRAGON_WINS");
            }
         } else {
            if (alive.size() <= 1) {
               this.finish(alive.isEmpty() ? null : alive.iterator().next(), alive.isEmpty() ? "NO_WINNER" : "ELIMINATION");
            }
         }
      }
   }

   public void dragonKilled(Player killer) {
      if (this.state.running() && !this.dragonDead && this.plugin.scenarios().isEnabled("dragon-rush")) {
         this.dragonDead = true;
         Team t = killer == null ? null : this.plugin.teams().teamOf(killer.getUniqueId());
         this.log.event(this.elapsed(), "DRAGON_KILLED", Map.of("killer", killer == null ? "-" : killer.getName()));
         this.finish(t, t == null ? "NO_WINNER" : "DRAGON_KILL");
      }
   }

   /**
    * /uhc game end <jugador|equipo>: termina la partida ya con ese ganador.
    * Acepta el nombre de un jugador de la partida (gana su equipo) o el nombre/número de un equipo.
    */
   public void forceWin(CommandSender sender, String target) {
      if (!this.state.running()) {
         this.msg().send(sender, "game.not-running");
         return;
      }

      Team winner = null;
      for (PlayerData d : this.players.values()) {
         if (d.name().equalsIgnoreCase(target)) {
            winner = this.plugin.teams().teamOf(d.uuid());
            if (winner == null) {
               // FFA sin equipo armado: se le arma uno de 1 para poder anunciarlo
               winner = this.plugin.teams().group(List.of(d.uuid()));
            }
            break;
         }
      }

      if (winner == null) {
         String t = target.startsWith("#") ? target.substring(1) : target;
         for (Team tx : this.plugin.teams().teams()) {
            if (tx.name().equalsIgnoreCase(t) || String.valueOf(tx.id()).equals(t)
               || net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(com.roccolanciotti.uhc.util.Text.parse(tx.name())).equalsIgnoreCase(t)) {
               winner = tx;
               break;
            }
         }
      }

      if (winner == null) {
         sender.sendMessage(com.roccolanciotti.uhc.util.Text.parse(this.msg().raw("prefix") + "<red>No encontré un jugador ni un equipo llamado <white>" + target + "</white>."));
         return;
      }

      this.logAdmin("force-win", sender.getName(), Map.of("winner", winner.name()));
      this.finish(winner, "FORCED");
   }

   /** Cartel de victoria en el chat: la cabeza (skin) de cada ganador, su nombre y sus kills, más el equipo. */
   private void winBanner(Team winner, boolean isTeam, int totalKills) {
      net.kyori.adventure.text.format.TextColor c = winner.color();
      Component line = Component.text("━━━━━━━━━━━━━━━━━━━━━━━━", net.kyori.adventure.text.format.NamedTextColor.GOLD);
      Component title = Component.text("  ✦ ", net.kyori.adventure.text.format.NamedTextColor.YELLOW)
         .append(Component.text("¡VICTORIA!", net.kyori.adventure.text.format.NamedTextColor.GOLD).decorate(net.kyori.adventure.text.format.TextDecoration.BOLD))
         .append(Component.text(" ✦", net.kyori.adventure.text.format.NamedTextColor.YELLOW));
      List<Component> rows = new ArrayList<>();
      rows.add(line);
      rows.add(title);
      if (isTeam) {
         rows.add(Component.text("  ").append(winner.prefix()).append(Component.text(winner.name(), c).decorate(net.kyori.adventure.text.format.TextDecoration.BOLD))
            .append(Component.text("  ·  " + totalKills + " kills", net.kyori.adventure.text.format.NamedTextColor.GRAY)));
      }

      for (UUID u : new ArrayList<>(winner.members())) {
         PlayerData d = this.players.get(u);
         String name = d != null ? d.name() : String.valueOf(Bukkit.getOfflinePlayer(u).getName());
         int k = d != null ? d.kills() : 0;
         rows.add(Component.text("  ")
            .append(Component.object(net.kyori.adventure.text.object.ObjectContents.playerHead(u)))
            .append(Component.text(" " + name, c).decorate(net.kyori.adventure.text.format.TextDecoration.BOLD))
            .append(Component.text("  " + k + " kill" + (k == 1 ? "" : "s"), net.kyori.adventure.text.format.NamedTextColor.GRAY)));
      }

      rows.add(line);
      for (Player p : Bukkit.getOnlinePlayers()) {
         for (Component r : rows) {
            p.sendMessage(r);
         }
      }
   }

   private void finish(Team winner, String result) {
      ResultTracker.onFinish(winner);
      this.state = GameState.FINISHED;
      this.paused = false;
      this.clock.pause();
      this.clearAllPendingTeamRevives();
      this.finishAt = System.currentTimeMillis() + this.plugin.getConfig().getLong("finish-return-seconds", 30L) * 1000L;
      Title title = null;
      if (result.equals("DRAGON_WINS")) {
         if (Announcements.chatOn("win")) {
            this.msg().broadcast("win.dragon");
         }

         title = Title.title(this.msg().get("title.dragon-wins"), Component.empty());
      } else if (winner == null) {
         if (Announcements.chatOn("win")) {
            this.msg().broadcast("win.none");
         }

         title = Title.title(this.msg().get("title.no-winner"), Component.empty());
      } else {
         List<String> names = new ArrayList<>();
         int kills = 0;

         for (UUID u : new ArrayList<>(winner.members())) {
            PlayerData d = this.players.get(u);
            names.add(d != null ? d.name() : u.toString());
            kills += d != null ? d.kills() : 0;
         }

         String joined = String.join(", ", names);
         boolean isTeam = winner.size() > 1;
         Announcements.fire("win", isTeam, "team", winner.name(), "players", joined, "winner", isTeam ? winner.name() : joined, "kills", String.valueOf(kills));
         if (this.plugin.getConfig().getBoolean("win-banner", true)) {
            this.winBanner(winner, isTeam, kills);
         }

         Sounds.play(this.plugin, "win");
      }

      if (title != null && Announcements.titleOn("win")) {
         for (Player p : Bukkit.getOnlinePlayers()) {
            p.showTitle(title);
         }
      }

      this.saveLog(result, winner);
      this.plugin.data().setGameRunning(false);
      if (this.plugin.getConfig().getBoolean("restart-after-game", true)) {
         this.msg().broadcast("game.restart-soon", "seconds", String.valueOf(this.plugin.getConfig().getLong("finish-return-seconds", 30L)));
      }
   }

   private void endOfGame() {
      if (this.plugin.getConfig().getBoolean("restart-after-game", true)) {
         this.restarting = true;
         this.msg().broadcast("game.restarting");
         this.plugin.getLogger().info("Partida terminada: reiniciando el servidor (restart-after-game).");
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> Bukkit.getServer().restart(), 40L);
      } else {
         this.resetToLobby();
         this.plugin.settings().resetToDefaults();
         this.plugin.scenarios().resetToDefaults();
         this.msg().broadcast("config.reset-after-game");
      }
   }

   private void saveLog(String result, Team winner) {
      if (this.log != null) {
         List<Map<String, Object>> parts = new ArrayList<>();

         for (PlayerData d : this.players.values()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", d.name());
            m.put("uuid", d.uuid().toString());
            Team t = this.plugin.teams().teamOf(d.uuid());
            m.put("team", t == null ? "-" : t.name());
            m.put("kills", d.kills());
            m.put("alive", d.alive());
            parts.add(m);
         }

         List<Map<String, Object>> teams = new ArrayList<>();

         for (Team t : this.plugin.teams().teams()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", t.name());
            m.put("color", t.color().asHexString());
            m.put("symbol", t.symbol());
            List<String> members = new ArrayList<>();

            for (UUID u : new ArrayList<>(t.members())) {
               PlayerData d = this.players.get(u);
               members.add(d != null ? d.name() : u.toString());
            }

            m.put("members", members);
            teams.add(m);
         }

         Object winnerData = null;
         if (winner != null) {
            List<String> names = new ArrayList<>();
            new ArrayList<>(winner.members()).forEach(ux -> names.add(this.players.containsKey(ux) ? this.players.get(ux).name() : ux.toString()));
            winnerData = Map.of("team", winner.name(), "players", names);
         } else if (result.equals("DRAGON_WINS")) {
            winnerData = "ENDER_DRAGON";
         }

         this.log.header("settings-at-end", this.settings().asMap());
         this.log.header("scenarios-at-end", this.plugin.scenarios().enabledIds());
         this.log.header("pve-kills", this.pveKills);
         this.log.save(this.plugin, this.elapsed(), result, winnerData, parts, teams);
         this.log = null;
      }
   }

   public void resetToLobby() {
      this.state = GameState.LOBBY;
      this.paused = false;
      if (this.plugin.arena() != null) {
         this.plugin.arena().closeAndEvacuateAll();
      }

      this.clock.reset();
      this.pveKills = 0;
      this.countdownEndMillis = -1L;
      this.forceRequested = false;
      this.players.clear();
      this.aliveView.clear();
      this.deathLocations.clear();
      this.staffSpectators.clear();
      this.revivingInProgress.clear();
      this.plugin.teams().clear();
      this.plugin.combat().clearAll();
      this.plugin.border().reset();
      this.plugin.scenarios().resetRuntime();
      this.plugin.data().setGameRunning(false);
      // al terminar o cancelar una partida, toda la configuración vuelve a los valores por defecto
      if (this.plugin.getConfig().getBoolean("reset-on-restart.enabled", true)) {
         this.plugin.settings().resetToDefaults();
         this.plugin.scenarios().resetToDefaults();
         try {
            this.plugin.border().applyInitial(this.settings());
         } catch (Throwable ignored) {
         }
      }

      for (Player p : Bukkit.getOnlinePlayers()) {
         this.sendToLobby(p);
      }
   }

   public String checkChange(Option o) {
      if (this.state == GameState.LOBBY) {
         return null;
      } else if (this.state == GameState.FINISHED) {
         return "config.game-finished";
      } else {
         GameSettings s = this.settings();
         if (o == Options.TEAM_MODE || o == Options.TEAM_SIZE) {
            return "config.teams-locked";
         } else if (o == Options.GAME_VERSION) {
            return "config.version-locked";
         } else if ((o != Options.PVP_TIME || !this.fired.contains("pvp"))
            && (o != Options.MEETUP_TIME || !this.fired.contains("meetup"))
            && (o != Options.FINAL_HEAL && o != Options.FINAL_HEAL_TIME || !this.fired.contains("final-heal"))) {
            if ((o == Options.MEETUP_MODE || o == Options.BORDER_INITIAL || o == Options.BORDER_CENTER_X || o == Options.BORDER_CENTER_Z)
               && this.fired.contains("meetup")) {
               return "config.meetup-started";
            } else if ((o == Options.NETHER || o == Options.NETHER_CLOSE_TIME || o == Options.NETHER_CLOSE_BORDER) && this.plugin.border().netherClosed()) {
               return "config.already-happened";
            } else if ((o == Options.END || o == Options.END_CLOSE_TIME || o == Options.END_CLOSE_BORDER) && this.plugin.border().endClosed()) {
               return "config.already-happened";
            } else {
               return (o == Options.PVP_TIME || o == Options.MEETUP_TIME)
                     && !this.fired.contains("pvp")
                     && s.integer(Options.PVP_TIME) > s.integer(Options.MEETUP_TIME)
                  ? "timer.order"
                  : null;
            }
         } else {
            return "config.already-happened";
         }
      }
   }

   public void afterChange(Option o, CommandSender by) {
      GameSettings s = this.settings();
      if (this.plugin.scenarios() != null) {
         for (com.roccolanciotti.uhc.scenario.Scenario sc : this.plugin.scenarios().all()) {
            if (sc instanceof com.roccolanciotti.uhc.scenario.impl.OptionScenario os && os.master() == o) {
               os.syncFromOption();
            } else if (o == Options.FINAL_DIMENSION && sc instanceof com.roccolanciotti.uhc.scenario.impl.DimensionScenario ds) {
               ds.syncFromOption();
            }
         }
      }

      boolean live = this.state.playing() || this.state == GameState.SCATTERING || this.state == GameState.FROZEN;
      if ((o == Options.BORDER_INITIAL || o == Options.NETHER_BORDER_INITIAL || o == Options.BORDER_CENTER_X || o == Options.BORDER_CENTER_Z)
         && !this.plugin.border().meetupStarted()
         && !this.plugin.worlds().busy()
         && (this.state == GameState.LOBBY || live)) {
         this.plugin.border().applyInitial(s);
      }

      if (o == Options.BORDER_DAMAGE) {
         this.plugin.border().applyDamage(s);
      }

      if (o == Options.SPECTATORS) {
         this.enforceSpectators();
      }

      if (o == Options.LOCATOR_BAR || o == Options.LOCATOR_STYLE) {
         this.plugin.worldRules().applyLocatorBarAll();
      }

      if (o == Options.MOB_CAP_PERCENT || o == Options.HOSTILE_MOBS) {
         this.plugin.mobRules().refresh(live && o == Options.HOSTILE_MOBS);
      }

      if (live && o == Options.NETHER && !s.bool(Options.NETHER)) {
         this.plugin.border().closeNetherNow();
      }

      if (live && o == Options.END && !s.bool(Options.END)) {
         this.plugin.border().closeEndNow();
      }

      this.logAdmin("config", by.getName(), Map.of("key", o.key(), "value", String.valueOf(s.get(o))));
      if (this.state.playing() && (o == Options.PVP_TIME || o == Options.MEETUP_TIME)) {
         int seconds = s.integer(o);
         long left = Math.max(0L, seconds - this.elapsed());
         this.msg()
            .broadcast(o == Options.PVP_TIME ? "timer.pvp-changed" : "timer.meetup-changed", "time", Durations.display(seconds), "left", Text.time(left));
      } else if (live) {
         this.plugin.settings().announceLater(o);
      }
   }

   public void adjustTimer(CommandSender sender, boolean pvpTimer, int seconds) {
      Option o = pvpTimer ? Options.PVP_TIME : Options.MEETUP_TIME;
      if (seconds >= 0 && !(seconds > o.max())) {
         String error = this.plugin.settings().change(o, sender, s -> {
            s.setSeconds(o, seconds);
            return null;
         });
         if (error != null) {
            this.msg().send(sender, error);
         } else {
            if (!this.state.playing()) {
               this.msg()
                  .send(sender, "timer.set", "event", this.msg().raw(pvpTimer ? "timer.pvp-name" : "timer.meetup-name"), "time", Durations.display(seconds));
            }
         }
      } else {
         this.msg().send(sender, "timer.invalid");
      }
   }

   public void reportChange(CommandSender to, Option o, String error, boolean confirm) {
      if (error != null) {
         this.msg().send(to, error, "min", String.valueOf(o.min()), "max", String.valueOf(o.max()), "choices", String.join(", ", o.choices()));
      } else if (confirm) {
         this.msg().send(to, "config.updated", "key", o.key(), "value", OptionFormat.value(this.msg(), this.settings(), o));
      }
   }

   private boolean hasAliveTeammate(Team team) {
      if (team == null) {
         return false;
      } else {
         for (UUID u : team.members()) {
            PlayerData d = this.players.get(u);
            if (d != null && d.alive()) {
               return true;
            }
         }

         return false;
      }
   }

   private void clearTeamPendingRevives(Team team) {
      if (team != null) {
         for (UUID u : team.members()) {
            PlayerData pd = this.players.get(u);
            if (pd != null && pd.pendingTeamRevive()) {
               pd.setPendingTeamRevive(false);
               Player p = Bukkit.getPlayer(u);
               if (p != null) {
                  this.msg().send(p, "team-revive.team-eliminated");
               }
            }
         }
      }
   }

   public void clearAllPendingTeamRevives() {
      for (PlayerData pd : this.players.values()) {
         if (pd.pendingTeamRevive()) {
            pd.setPendingTeamRevive(false);
            Player p = Bukkit.getPlayer(pd.uuid());
            if (p != null && this.state == GameState.MEETUP) {
               this.msg().send(p, "team-revive.expired-meetup");
            }
         }
      }
   }

   public void eliminate(UUID victim, UUID killer, String cause, Location where, GameManager.Belongings stuff) {
      PlayerData d = this.players.get(victim);
      if (d != null && d.alive() && this.state.running()) {
         d.setAlive(false);
         ResultTracker.onEliminate(victim, killer, cause);
         this.announceDeathCoords(d.name(), where);
         this.aliveView.remove(victim);
         d.clearOfflineSnapshot();
         this.plugin.combat().clear(victim);
         if (where != null) {
            this.deathLocations.put(victim, where.clone());
         }

         PlayerData k = killer != null && !killer.equals(victim) ? this.players.get(killer) : null;
         boolean pve = k == null && !cause.startsWith("disconnect") && !cause.equals("combat-log");
         if (pve) {
            this.pveKills++;
         }

         Player vp = Bukkit.getPlayer(victim);
         if (this.plugin.stats() != null) {
            this.plugin.stats().onDeath(victim, k != null ? Bukkit.getPlayer(killer) : null);
         }

         if (k != null) {
            k.addKill();
            Player kp = Bukkit.getPlayer(killer);
            this.plugin.scenarios().onKill(kp, vp, where);
         } else {
            this.plugin.scenarios().onKill(null, vp, where);
         }

         Team vTeam = this.plugin.teams().teamOf(victim);
         boolean teamStillAlive = this.hasAliveTeammate(vTeam);
         List<ItemStack> dropItems = new ArrayList<>();
         if (stuff != null && stuff.drop() != null) {
            dropItems.addAll(stuff.drop());
         }

         ItemStack[] bpSnapshot = null;
         List<ItemStack> teamInvDrops = new ArrayList<>();
         if (this.plugin.scenarios().isEnabled("backpacks")) {
            bpSnapshot = this.plugin.scenarios().backpacks().snapshot(victim);
            List<ItemStack> bp = this.plugin.scenarios().backpacks().drain(victim, false);
            if (this.plugin.scenarios().deathChestEnabled()) {
               // /ti: como en una muerte normal, lo del inventario de equipo sale expulsado al suelo (no va al cofre)
               teamInvDrops.addAll(bp);
            } else {
               dropItems.addAll(bp);
            }
         }

         if (this.plugin.scenarios().isEnabled("team-revive") && !this.settings().choice(Options.TEAM_MODE).equals("FFA")) {
            boolean phaseAllowed = this.state != GameState.MEETUP || this.plugin.scenarios().teamRevive().allowInMeetup();
            if (teamStillAlive && phaseAllowed && d.teamReviveCount() < this.plugin.scenarios().teamRevive().maxRevivesPerPlayer()) {
               d.setPendingTeamRevive(true);
            } else {
               d.setPendingTeamRevive(false);
            }

            if (!teamStillAlive) {
               this.clearTeamPendingRevives(vTeam);
            }
         } else {
            d.setPendingTeamRevive(false);
         }

         List<Item> dropped = new ArrayList<>();
         Runnable chestRemover = this.dropBelongings(victim, d.name(), where, dropItems, dropped);
         if (where != null && !teamInvDrops.isEmpty()) {
            for (ItemStack it : teamInvDrops) {
               if (it != null && !it.getType().isAir()) {
                  Item drop = where.getWorld().dropItemNaturally(where, it);
                  dropped.add(drop);
                  if (this.plugin.reviveGuard() != null) {
                     this.plugin.reviveGuard().tagDrop(drop);
                  }
               }
            }
         }
         d.setDeath(
            new PlayerData.DeathRecord(
               stuff == null ? null : stuff.contents(),
               bpSnapshot,
               stuff == null ? 0 : stuff.level(),
               stuff == null ? 0.0F : stuff.exp(),
               where == null ? null : where.clone(),
               k == null ? null : k.uuid(),
               pve,
               dropped,
               chestRemover
            )
         );
         Sounds.play(this.plugin, "death");
         Map<String, Object> event = new LinkedHashMap<>();
         event.put("victim", d.name());
         event.put("killer", k == null ? "-" : k.name());
         event.put("cause", cause);
         if (this.log != null) {
            this.log.event(this.elapsed(), k == null ? "DEATH" : "KILL", event);
         }

         this.msg().broadcast("elimination.remaining", "alive", String.valueOf(this.aliveCount()));
         this.checkVictory();
      }
   }

   public void onCombatLoggerKilled(
      UUID victimId, String victimName, Player killer, String cause, Location deathLoc, List<ItemStack> drops, ItemStack[] contents, int level, float exp
   ) {
      PlayerData d = this.players.get(victimId);
      if (d != null) {
         d.setOnline(false);
         d.setAlive(false);
         this.refreshAliveView();
         this.deathLocations.put(victimId, deathLoc.clone());
         PlayerData k = null;
         if (this.plugin.stats() != null) {
            this.plugin.stats().onDeath(victimId, killer);
         }

         if (killer != null) {
            k = this.players.get(killer.getUniqueId());
            if (k != null) {
               k.addKill();
            }
         }

         List<Item> dropped = new ArrayList<>();
         Runnable chestRemover = this.dropBelongings(victimId, victimName, deathLoc, drops, dropped);
         d.setDeath(
            new PlayerData.DeathRecord(contents, null, level, exp, deathLoc.clone(), k == null ? null : k.uuid(), killer == null, dropped, chestRemover)
         );
         Sounds.play(this.plugin, "death");
         this.msg().broadcast("combatlog.killed", "player", victimName, "killer", killer != null ? killer.getName() : "entorno");
         this.msg().broadcast("elimination.remaining", "alive", String.valueOf(this.aliveCount()));
         this.checkVictory();
      }
   }

   /** Aviso de cada golpe para los espectadores (apagado por defecto: config spectators-combat-feed). */
   public void notifySpectatorsCombat(Player attacker, Player victim, double damage, double remainingHealth) {
      if (attacker != null && victim != null && this.state.running() && this.plugin.getConfig().getBoolean("spectators-combat-feed", false)) {
         ItemStack weapon = attacker.getInventory().getItemInMainHand();
         String weaponName = weapon != null && !weapon.getType().isAir() ? weapon.getType().name().replace('_', ' ').toLowerCase(Locale.ROOT) : "mano";
         double hearts = Math.round(damage / 2.0 * 10.0) / 10.0;
         double remHearts = Math.max(0.0, Math.round(remainingHealth / 2.0 * 10.0) / 10.0);
         Component spectatorMsg = Text.parse(
            "<dark_gray>[<yellow>⚔ Espectador<dark_gray>] <white>"
               + attacker.getName()
               + " <gray>atacó a <white>"
               + victim.getName()
               + " <gray>con <yellow>"
               + weaponName
               + " <gray>(<red>-"
               + hearts
               + "♥<gray> | Vida: <green>"
               + remHearts
               + "♥<gray>)"
         );

         for (Player p : Bukkit.getOnlinePlayers()) {
            if (this.isStaffSpectator(p.getUniqueId()) || p.getGameMode() == GameMode.SPECTATOR) {
               p.sendMessage(spectatorMsg);
            }
         }
      }
   }

   private Runnable dropBelongings(UUID victim, String name, Location where, List<ItemStack> items, List<Item> dropped) {
      return this.plugin.drops().processPlayerDeathLoot(victim, name, where, items, dropped);
   }

   private ItemStack playerHead(UUID owner, String name) {
      ItemStack head = new ItemStack(Material.PLAYER_HEAD);
      SkullMeta meta = (SkullMeta)head.getItemMeta();
      meta.setOwningPlayer(Bukkit.getOfflinePlayer(owner));
      meta.displayName(this.msg().item("golden-head.head-name", "player", name));
      head.setItemMeta(meta);
      return head;
   }

   private static ItemStack[] cloneContents(ItemStack[] contents) {
      if (contents == null) {
         return null;
      } else {
         ItemStack[] copy = new ItemStack[contents.length];

         for (int i = 0; i < contents.length; i++) {
            copy[i] = contents[i] == null ? null : contents[i].clone();
         }

         return copy;
      }
   }

   private static List<ItemStack> nonEmpty(ItemStack[] contents) {
      List<ItemStack> out = new ArrayList<>();
      if (contents != null) {
         for (ItemStack it : contents) {
            if (it != null && !it.getType().isAir()) {
               out.add(it.clone());
            }
         }
      }

      return out;
   }

   public void onDeath(Player victim, Player directKiller, String cause, List<ItemStack> drops, ItemStack[] contents) {
      if (this.isAlive(victim.getUniqueId())) {
         UUID killer = directKiller != null
            ? directKiller.getUniqueId()
            : this.plugin.combat().lastAttacker(victim.getUniqueId(), this.settings().integer(Options.COMBAT_LOG_SECONDS));
         this.eliminate(
            victim.getUniqueId(),
            killer,
            cause,
            victim.getLocation(),
            new GameManager.Belongings(drops, cloneContents(contents), victim.getLevel(), victim.getExp())
         );
      }
   }

   private void eliminateOnQuit(Player p, String cause, UUID killer) {
      Location where = p.getLocation();
      ItemStack[] contents = cloneContents(p.getInventory().getContents());
      GameManager.Belongings stuff = new GameManager.Belongings(nonEmpty(contents), contents, p.getLevel(), p.getExp());
      p.getInventory().clear();
      PlayerData d = this.players.get(p.getUniqueId());
      if (d != null) {
         d.setClearOnReturn(true);
      }

      this.msg().broadcast(cause.equals("combat-log") ? "elimination.combat-log" : "elimination.disconnect", "player", p.getName());
      this.eliminate(p.getUniqueId(), killer, cause, where, stuff);
   }

   private void eliminateOffline(PlayerData d) {
      Location where = d.offlineLocation();
      ItemStack[] contents = cloneContents(d.offlineItems());
      d.setClearOnReturn(true);
      this.msg().broadcast("elimination.timeout", "player", d.name());
      this.eliminate(d.uuid(), null, "disconnect-timeout", where, new GameManager.Belongings(nonEmpty(contents), contents, 0, 0.0F));
   }

   public void revive(CommandSender by, Player target, boolean withInventory) {
      this.revive(by, target, withInventory, GameManager.ReviveLocation.DEATH);
   }

   public void revive(CommandSender by, Player target, boolean withInventory, GameManager.ReviveLocation dest) {
      if (!this.state.playing()) {
         this.msg().send(by, "revive.not-playing");
      } else {
         PlayerData d = this.players.get(target.getUniqueId());
         if (d == null) {
            this.msg().send(by, "revive.not-participant", "player", target.getName());
         } else if (d.alive()) {
            this.msg().send(by, "revive.alive", "player", target.getName());
         } else {
            World over = this.plugin.worlds().overworld();
            if (over == null) {
               this.msg().send(by, "world.not-created");
            } else if (!this.revivingInProgress.add(target.getUniqueId())) {
               this.msg().send(by, "revive.in-progress", "player", target.getName());
            } else {
               PlayerData.DeathRecord r = d.death();
               if (r != null) {
                  if (r.killer() != null && this.players.containsKey(r.killer())) {
                     this.players.get(r.killer()).removeKill();
                  } else if (r.pve()) {
                     this.pveKills = Math.max(0, this.pveKills - 1);
                  }

                  if (withInventory) {
                     for (Item it : r.drops()) {
                        if (it.isValid()) {
                           it.remove();
                        }
                     }

                     if (r.chestRemover() != null) {
                        r.chestRemover().run();
                     }

                     if (r.backpack() != null && this.plugin.scenarios().isEnabled("backpacks")) {
                        this.plugin.scenarios().backpacks().restore(d.uuid(), d.name(), r.backpack());
                     }
                  }
               }

               d.setAlive(true);
               com.roccolanciotti.uhc.util.ReviveHelper.onRevive(target, withInventory);
               d.setOnline(true);
               d.setPendingTeamRevive(false);
               d.clearOfflineSnapshot();
               d.setClearOnReturn(false);
               d.setDeath(null);
               this.aliveView.add(d.uuid());
               this.staffSpectators.remove(d.uuid());
               this.deathLocations.remove(d.uuid());
               this.plugin.combat().clear(d.uuid());
               this.resetPlayer(target);
               this.anonymize(target);
               target.setGameMode(GameMode.SURVIVAL);
               StarItem.remove(this.plugin, target);
               com.roccolanciotti.uhc.gui.ArenaItem.remove(this.plugin, target);
               if (withInventory && r != null && r.contents() != null) {
                  target.getInventory().setContents(cloneContents(r.contents()));
                  target.setLevel(r.level());
                  target.setExp(r.exp());
                  if (this.plugin.scenarios().isEnabled("best-pve")) {
                     this.plugin.scenarios().bestPve().onPlayerPrepared(target);
                  }
               } else {
                  this.plugin.scenarios().onPrepared(target);
               }

               int protectionTicks = com.roccolanciotti.uhc.util.ReviveHelper.protectionTicks();
               if (protectionTicks > 0) {
                  target.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, protectionTicks, 4));
                  target.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, protectionTicks, 0));
               }

               this.refreshDebugInfo(target, true);
               GameManager.ReviveLocation effectiveDest = dest == null ? GameManager.ReviveLocation.DEATH : dest;
               Player mate = null;
               if (effectiveDest == GameManager.ReviveLocation.TEAM) {
                  Team t = this.plugin.teams().teamOf(d.uuid());
                  if (t != null) {
                     for (UUID u : new ArrayList<>(t.members())) {
                        Player other = Bukkit.getPlayer(u);
                        if (other != null && !other.equals(target) && this.isAlive(u)) {
                           mate = other;
                           break;
                        }
                     }
                  }

                  if (mate == null) {
                     this.msg().send(by, "revive.fallback-team-scatter", "player", target.getName());
                     effectiveDest = GameManager.ReviveLocation.SCATTER;
                  }
               }

               WorldBorder b = over.getWorldBorder();
               double half = Math.max(2.0, b.getSize() / 2.0 - 3.0);
               Location where = r == null ? null : r.where();
               if (effectiveDest == GameManager.ReviveLocation.DEATH && where != null && where.getWorld() != null) {
                  World dw = where.getWorld();
                  boolean sameOver = dw.equals(over);
                  boolean validNether = dw.equals(this.plugin.worlds().nether())
                     && !this.plugin.border().netherClosed()
                     && this.settings().bool(Options.NETHER);
                  boolean validEnd = dw.equals(this.plugin.worlds().end()) && !this.plugin.border().endClosed() && this.settings().bool(Options.END);
                  double distX = Math.abs(where.getX() - b.getCenter().getX());
                  double distZ = Math.abs(where.getZ() - b.getCenter().getZ());
                  boolean insideBorder = !sameOver || distX <= half && distZ <= half;
                  if (sameOver && insideBorder) {
                     dw.getChunkAtAsync(where)
                        .thenAccept(
                           chunk -> {
                              Location deathSpot = SafeLocations.safeAtOrNear(where, 3);
                              if (deathSpot != null) {
                                 this.finishReviveTeleport(target, deathSpot);
                              } else {
                                 this.msg().send(by, "revive.fallback-death", "player", target.getName());
                                 SafeLocations.nearSafe(over, where.getX(), where.getZ(), b.getCenter().getX(), b.getCenter().getZ(), half, 20)
                                    .thenAccept(
                                       loc -> {
                                          if (loc != null) {
                                             this.finishReviveTeleport(target, loc);
                                          } else {
                                             SafeLocations.randomSafeOrPlatform(over, b.getCenter().getX(), b.getCenter().getZ(), half, 40)
                                                .thenAccept(fb -> this.finishReviveTeleport(target, fb != null ? fb : over.getSpawnLocation()));
                                          }
                                       }
                                    );
                              }
                           }
                        );
                  } else if (!validNether && !validEnd) {
                     this.msg().send(by, "revive.fallback-death", "player", target.getName());
                     double cx = Math.max(b.getCenter().getX() - half, Math.min(b.getCenter().getX() + half, where.getX()));
                     double cz = Math.max(b.getCenter().getZ() - half, Math.min(b.getCenter().getZ() + half, where.getZ()));
                     SafeLocations.nearSafe(over, cx, cz, b.getCenter().getX(), b.getCenter().getZ(), half, 25)
                        .thenAccept(
                           loc -> {
                              if (loc != null) {
                                 this.finishReviveTeleport(target, loc);
                              } else {
                                 SafeLocations.randomSafeOrPlatform(over, b.getCenter().getX(), b.getCenter().getZ(), half, 40)
                                    .thenAccept(fb -> this.finishReviveTeleport(target, fb != null ? fb : over.getSpawnLocation()));
                              }
                           }
                        );
                  } else {
                     dw.getChunkAtAsync(where)
                        .thenAccept(
                           chunk -> {
                              Location deathSpot = SafeLocations.safeAtOrNear(where, 3);
                              if (deathSpot != null) {
                                 this.finishReviveTeleport(target, deathSpot);
                              } else {
                                 this.msg().send(by, "revive.fallback-death", "player", target.getName());
                                 double ox = validNether
                                    ? Math.max(b.getCenter().getX() - half, Math.min(b.getCenter().getX() + half, where.getX() * 8.0))
                                    : b.getCenter().getX();
                                 double oz = validNether
                                    ? Math.max(b.getCenter().getZ() - half, Math.min(b.getCenter().getZ() + half, where.getZ() * 8.0))
                                    : b.getCenter().getZ();
                                 SafeLocations.nearSafe(over, ox, oz, b.getCenter().getX(), b.getCenter().getZ(), half, 25)
                                    .thenAccept(
                                       loc -> {
                                          if (loc != null) {
                                             this.finishReviveTeleport(target, loc);
                                          } else {
                                             SafeLocations.randomSafeOrPlatform(over, b.getCenter().getX(), b.getCenter().getZ(), half, 40)
                                                .thenAccept(fb -> this.finishReviveTeleport(target, fb != null ? fb : over.getSpawnLocation()));
                                          }
                                       }
                                    );
                              }
                           }
                        );
                  }
               } else if (effectiveDest == GameManager.ReviveLocation.TEAM && mate != null) {
                  double tx = mate.getWorld().equals(over)
                     ? mate.getLocation().getX()
                     : (mate.getWorld().getEnvironment() == Environment.NETHER ? mate.getLocation().getX() * 8.0 : b.getCenter().getX());
                  double tz = mate.getWorld().equals(over)
                     ? mate.getLocation().getZ()
                     : (mate.getWorld().getEnvironment() == Environment.NETHER ? mate.getLocation().getZ() * 8.0 : b.getCenter().getZ());
                  tx = Math.max(b.getCenter().getX() - half, Math.min(b.getCenter().getX() + half, tx));
                  tz = Math.max(b.getCenter().getZ() - half, Math.min(b.getCenter().getZ() + half, tz));
                  SafeLocations.nearSafe(over, tx, tz, b.getCenter().getX(), b.getCenter().getZ(), half, 25)
                     .thenAccept(
                        loc -> {
                           if (loc != null) {
                              this.finishReviveTeleport(target, loc);
                           } else {
                              SafeLocations.randomSafeOrPlatform(over, b.getCenter().getX(), b.getCenter().getZ(), half, 40)
                                 .thenAccept(fb -> this.finishReviveTeleport(target, fb != null ? fb : over.getSpawnLocation()));
                           }
                        }
                     );
               } else {
                  if (effectiveDest == GameManager.ReviveLocation.DEATH) {
                     this.msg().send(by, "revive.fallback-death", "player", target.getName());
                  }

                  SafeLocations.randomSafeOrPlatform(over, b.getCenter().getX(), b.getCenter().getZ(), half, 40)
                     .thenAccept(loc -> this.finishReviveTeleport(target, loc != null ? loc : over.getSpawnLocation()));
               }

               String mode = this.msg().raw(withInventory ? "revive.mode-inventory" : "revive.mode-empty");

               String destLabel = this.msg().raw(switch (effectiveDest) {
                  case DEATH -> "revive.dest-death";
                  case TEAM -> "revive.dest-team";
                  case SCATTER -> "revive.dest-scatter";
               });
               int protectionSeconds = com.roccolanciotti.uhc.util.ReviveHelper.protectionTicks() / 20;
               String protection = protectionSeconds > 0
                  ? this.msg().raw("revive.protection").replace("{time}", Text.time(protectionSeconds))
                  : this.msg().raw("revive.protection-none");
               this.msg().broadcast("revive.done", "player", target.getName(), "mode", mode, "dest", destLabel, "protection", protection);
               this.logAdmin("revive", by.getName(), Map.of("player", target.getName(), "inventory", withInventory, "dest", effectiveDest.name()));
            }
         }
      }
   }

   private void finishReviveTeleport(Player target, Location loc) {
      this.revivingInProgress.remove(target.getUniqueId());
      if (target.isOnline() && loc != null) {
         target.teleportAsync(loc);
         if (this.plugin.scenarios().isEnabled("anonymous")) {
            this.plugin.scenarios().anonymous().disguisePlayer(target);
         }
      }
   }

   public void teamRevive(Player reviver, UUID targetId) {
      if (this.state.playing() && this.plugin.scenarios().isEnabled("team-revive")) {
         if (this.state == GameState.MEETUP && !this.plugin.scenarios().teamRevive().allowInMeetup()) {
            this.msg().send(reviver, "team-revive.not-in-meetup");
         } else if (this.isAlive(reviver.getUniqueId())) {
            Team team = this.plugin.teams().teamOf(reviver.getUniqueId());
            if (team != null && team.members().contains(targetId)) {
               PlayerData td = this.players.get(targetId);
               if (td != null && !td.alive() && td.pendingTeamRevive() && td.teamReviveCount() < this.plugin.scenarios().teamRevive().maxRevivesPerPlayer()) {
                  Player target = Bukkit.getPlayer(targetId);
                  if (target != null && target.isOnline()) {
                     World over = this.plugin.worlds().overworld();
                     if (over != null) {
                        if (!this.revivingInProgress.add(targetId)) {
                           this.msg().send(reviver, "revive.in-progress", "player", td.name());
                        } else if (!this.plugin.scenarios().teamRevive().consumeCrystal(reviver)) {
                           this.revivingInProgress.remove(targetId);
                           this.msg().send(reviver, "team-revive.no-crystal");
                        } else {
                           td.setAlive(true);
                           td.setOnline(true);
                           td.setPendingTeamRevive(false);
                           td.incrementTeamReviveCount();
                           td.clearOfflineSnapshot();
                           td.setClearOnReturn(false);
                           td.setDeath(null);
                           this.aliveView.add(targetId);
                           this.staffSpectators.remove(targetId);
                           this.deathLocations.remove(targetId);
                           this.plugin.combat().clear(targetId);
                           this.resetPlayer(target);
                           this.anonymize(target);
                           target.setGameMode(GameMode.SURVIVAL);
                           StarItem.remove(this.plugin, target);
                           this.plugin.scenarios().onPrepared(target);
                           this.heal(target);
                           int protSeconds = this.plugin.scenarios().teamRevive().spawnProtectionSeconds();
                           if (protSeconds > 0) {
                              target.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, protSeconds * 20, 4));
                              target.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, protSeconds * 20, 0));
                           }

                           this.refreshDebugInfo(target, true);
                           WorldBorder b = over.getWorldBorder();
                           double half = Math.max(2.0, b.getSize() / 2.0 - 3.0);
                           double tx = reviver.getWorld().equals(over)
                              ? reviver.getLocation().getX()
                              : (reviver.getWorld().getEnvironment() == Environment.NETHER ? reviver.getLocation().getX() * 8.0 : b.getCenter().getX());
                           double tz = reviver.getWorld().equals(over)
                              ? reviver.getLocation().getZ()
                              : (reviver.getWorld().getEnvironment() == Environment.NETHER ? reviver.getLocation().getZ() * 8.0 : b.getCenter().getZ());
                           tx = Math.max(b.getCenter().getX() - half, Math.min(b.getCenter().getX() + half, tx));
                           tz = Math.max(b.getCenter().getZ() - half, Math.min(b.getCenter().getZ() + half, tz));
                           SafeLocations.nearSafe(over, tx, tz, b.getCenter().getX(), b.getCenter().getZ(), half, 20)
                              .thenAccept(
                                 loc -> {
                                    if (loc != null) {
                                       this.finishReviveTeleport(target, loc);
                                    } else {
                                       SafeLocations.randomSafeOrPlatform(over, b.getCenter().getX(), b.getCenter().getZ(), half, 40)
                                          .thenAccept(fb -> this.finishReviveTeleport(target, fb != null ? fb : over.getSpawnLocation()));
                                    }
                                 }
                              );
                           this.msg().broadcast("team-revive.broadcast", "reviver", reviver.getName(), "player", target.getName(), "team", team.name());
                           Sounds.play(this.plugin, "pvp");
                           if (this.log != null) {
                              this.log
                                 .event(this.elapsed(), "TEAM_REVIVE", Map.of("reviver", reviver.getName(), "target", target.getName(), "team", team.name()));
                           }
                        }
                     }
                  } else {
                     this.msg().send(reviver, "team-revive.target-offline", "player", td.name());
                  }
               } else {
                  this.msg().send(reviver, "team-revive.no-candidates");
               }
            } else {
               this.msg().send(reviver, "team-revive.no-candidates");
            }
         }
      }
   }

   public List<PlayerData> revivable() {
      List<PlayerData> out = new ArrayList<>();
      if (!this.state.playing()) {
         return out;
      } else {
         for (PlayerData d : this.players.values()) {
            if (!d.alive() && Bukkit.getPlayer(d.uuid()) != null) {
               out.add(d);
            }
         }

         return out;
      }
   }

   public void handleJoin(Player p) {
      this.forgetDebugInfo(p.getUniqueId());
      this.fixGlowing(p);
      if (this.state != GameState.LOBBY && this.state != GameState.FINISHED) {
         PlayerData d = this.players.get(p.getUniqueId());
         if (d == null) {
            this.sendToLobby(p);
            if (this.lateJoinOpen()) {
               this.promptLateJoiner(p);
            } else if (this.canSpectate(p) && this.settings().bool(Options.SPECTATOR_AUTO_JOIN) && this.state.running() && !isAdmin(p)) {
               this.makeSpectator(p);
               this.msg().send(p, "late.prompt-spectating");
            } else {
               this.promptLateJoiner(p);
            }
         } else if (!d.alive()) {
            if (d.clearOnReturn()) {
               p.getInventory().clear();
               d.setClearOnReturn(false);
            }

            if (this.canSpectate(p)) {
               this.makeSpectator(p);
            } else {
               this.sendToLobby(p);
               this.msg().send(p, "elimination.you-are-out");
            }

            if (d.pendingTeamRevive()) {
               this.msg().send(p, "team-revive.waiting");
            }
         } else {
            d.setOnline(true);
            if (this.plugin.combatLogger() != null && this.plugin.combatLogger().hasActiveLogger(p.getUniqueId())) {
               this.plugin.combatLogger().handleReconnect(p);
            }

            d.clearOfflineSnapshot();
            this.msg().broadcast("player.reconnected", "player", p.getName());
            if (!this.plugin.worlds().isUhcWorld(p.getWorld())) {
               this.scatterSingle(p, true);
            }
         }
      } else {
         this.sendToLobby(p);
      }
   }

   public void handleQuit(Player p) {
      UUID u = p.getUniqueId();
      this.forgetDebugInfo(u);
      if (this.state == GameState.LOBBY) {
         // En el lobby se sigue en el equipo aunque se salga del server (al empezar solo cuentan los conectados)
         if (!this.plugin.getConfig().getBoolean("teams.keep-on-quit", true)) {
            this.plugin.teams().remove(u);
         }

         this.staffSpectators.remove(u);
      } else {
         PlayerData d = this.players.get(u);
         if (d != null && d.alive() && this.state.running()) {
            d.setOnline(false);
            if (this.state.playing() && !this.paused) {
               int window = this.settings().integer(Options.COMBAT_LOG_SECONDS);
               if (this.settings().bool(Options.COMBAT_LOG) && this.state.pvpEnabled() && this.plugin.combat().inCombat(u, window)) {
                  if (this.settings().bool(Options.COMBAT_LOG_NPC) && this.plugin.combatLogger() != null) {
                     this.plugin.combatLogger().spawnLogger(p);
                     return;
                  }

                  this.eliminateOnQuit(p, "combat-log", this.plugin.combat().lastAttacker(u, window));
                  return;
               }

               // Antes: con dos equipos vivos, desconectarse eliminaba. Ahora es opcional (apagado por defecto).
               if (this.aliveTeams().size() == 2 && this.plugin.getConfig().getBoolean("eliminate-on-quit-last-two-teams", false)) {
                  this.eliminateOnQuit(p, "disconnect", null);
                  return;
               }

               if (this.state == GameState.MEETUP) {
                  d.setOfflineDeadline(this.elapsed() + this.plugin.getConfig().getInt("meetup-reconnect-seconds", 300));
               }

            }

            d.setOfflineSnapshot(cloneContents(p.getInventory().getContents()), p.getLocation().clone());
            this.msg().broadcast("player.disconnected", "player", p.getName());
         }
      }
   }

   public Location respawnLocation(Player p) {
      PlayerData d = this.players.get(p.getUniqueId());
      Location death = this.deathLocations.get(p.getUniqueId());
      if (d != null && !d.alive() && death != null && this.canSpectate(p)) {
         return death;
      } else {
         Location lobby = this.plugin.data().lobby();
         return lobby != null ? lobby : (death != null ? death : p.getWorld().getSpawnLocation());
      }
   }

   public void afterRespawn(Player p) {
      PlayerData d = this.players.get(p.getUniqueId());
      if (d != null && !d.alive()) {
         if (this.canSpectate(p)) {
            p.setGameMode(GameMode.SPECTATOR);
            this.msg().send(p, !isAdmin(p) && this.state != GameState.FINISHED ? "elimination.spectating-limited" : "elimination.spectating");
            this.refreshDebugInfo(p, true);
         } else {
            this.sendToLobby(p);
            this.msg().send(p, "elimination.you-are-out");
         }

         if (d.pendingTeamRevive()) {
            this.msg().send(p, "team-revive.waiting");
         }
      } else {
         if (this.state == GameState.LOBBY) {
            this.sendToLobby(p);
         }
      }
   }

   /**
    * Pregunta al que entró con la partida empezada si quiere jugar (late scatter) o espectar.
    * Con el ingreso tardío cerrado, el botón de jugar pasa a ser "pedir late scatter" al staff.
    */
   /** Los que ya eligieron espectar en esta partida: no pueden volver a elegir Late Scatter (ni saliendo y entrando). */
   private final java.util.Set<UUID> choseSpectate = new java.util.HashSet<>();

   public void promptLateJoiner(Player p) {
      if (!this.state.running() || this.players.containsKey(p.getUniqueId())) {
         return;
      }

      if (this.choseSpectate.contains(p.getUniqueId())) {
         // ya eligió espectar: vuelve directo a espectador, sin menú
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (p.isOnline() && this.state.running() && !this.players.containsKey(p.getUniqueId()) && p.getGameMode() != GameMode.SPECTATOR) {
               if (this.canSpectate(p)) {
                  this.makeSpectator(p);
               }

               this.msg().send(p, "late.already-chose-spectate");
            }
         }, 20L);
         return;
      }

      boolean spec = this.canSpectate(p);
      if (this.lateJoinOpen()) {
         this.msg().send(p, spec ? "late.prompt-open" : "late.prompt-open-no-spec");
      } else {
         this.msg().send(p, spec ? "late.prompt-closed" : "late.prompt-closed-no-spec");
      }

      // Menú de elección (Late Scatter / Espectador), un segundo después de entrar
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         if (p.isOnline() && this.state.running() && !this.players.containsKey(p.getUniqueId())
            && p.getGameMode() != GameMode.SPECTATOR) {
            new com.roccolanciotti.uhc.gui.LateJoinMenu(this.plugin, p).open();
         }
      }, 20L);
   }

   /** /espectar: el que no está jugando pasa a espectador (si la regla de espectadores lo permite). */
   public void spectateCommand(Player p) {
      PlayerData d = this.players.get(p.getUniqueId());
      if (!this.state.running() || this.state == GameState.SCATTERING) {
         this.msg().send(p, "late.not-running");
      } else if (d != null && d.alive()) {
         this.msg().send(p, "late.already-playing");
      } else if (p.getGameMode() == GameMode.SPECTATOR) {
         this.msg().send(p, "late.already-spectating");
      } else if (!this.canSpectate(p)) {
         this.msg().send(p, "spectate.not-allowed");
      } else {
         if (d == null && !p.hasPermission("uhc.admin")) {
            this.choseSpectate.add(p.getUniqueId());
         }

         this.makeSpectator(p);
      }
   }

   private final Map<UUID, Long> lsRequests = new HashMap<>();
   /** Jugadores que entraron por LS, en orden (para emparejar al siguiente con el último que sigue solo). */
   private final List<UUID> lateJoiners = new ArrayList<>();

   /**
    * Compañero que le tocaría a quien entra ahora por LS: el último jugador que entró por LS y sigue solo
    * (vivo y sin compañeros). null = entra solo. En FFA, Rojo vs Azul o Capitanes no aplica.
    */
   public UUID lateJoinPartner() {
      GameSettings s = this.settings();
      String mode = s.choice(Options.TEAM_MODE);
      if (mode.equals("FFA") || mode.equals("RED_VS_BLUE") || mode.equals("CAPTAINS") || s.integer(Options.TEAM_SIZE) < 2) {
         return null;
      }

      for (int i = this.lateJoiners.size() - 1; i >= 0; i--) {
         UUID u = this.lateJoiners.get(i);
         Team t = this.plugin.teams().teamOf(u);
         if (this.isAlive(u) && t != null && t.size() == 1 && Bukkit.getPlayer(u) != null) {
            return u;
         }
      }

      return null;
   }

   /** Equipo para alguien que entra por LS: con el último LS que sigue solo, o solo en un equipo nuevo. */
   private Team assignLateTeam(Player p) {
      GameSettings s = this.settings();
      String mode = s.choice(Options.TEAM_MODE);
      Team team;
      UUID partner = this.lateJoinPartner();
      if (partner != null && this.plugin.teams().teamOf(partner) != null) {
         team = this.plugin.teams().teamOf(partner);
         this.plugin.teams().move(p.getUniqueId(), team);
      } else if (mode.equals("RED_VS_BLUE") || mode.equals("CAPTAINS") || mode.equals("FFA")) {
         team = this.plugin.teams().addLateJoiner(p.getUniqueId(), mode, s.integer(Options.TEAM_SIZE), t -> t.members().stream().anyMatch(this::isAlive));
      } else {
         team = this.plugin.teams().group(List.of(p.getUniqueId()));
      }

      this.lateJoiners.remove(p.getUniqueId());
      this.lateJoiners.add(p.getUniqueId());
      return team;
   }

   /** /jugar: late scatter si está abierto; si no, le avisa al staff con un botón para hacerle /uhc ls. */
   public void playCommand(Player p) {
      PlayerData d = this.players.get(p.getUniqueId());
      if (!this.state.running() || this.state == GameState.SCATTERING) {
         this.msg().send(p, "late.not-running");
      } else if (d != null) {
         this.msg().send(p, d.alive() ? "late.already-playing" : "late.already");
      } else if (this.choseSpectate.contains(p.getUniqueId())) {
         this.msg().send(p, "late.already-chose-spectate");
      } else if (this.lateJoinOpen()) {
         this.lateJoin(p);
      } else {
         long now = System.currentTimeMillis();
         Long last = this.lsRequests.get(p.getUniqueId());
         if (last != null && now - last < 60000L) {
            this.msg().send(p, "late.request-cooldown");
            return;
         }

         this.lsRequests.put(p.getUniqueId(), now);
         int staff = 0;
         UUID partner = this.lateJoinPartner();
         String partnerName = partner != null ? Bukkit.getOfflinePlayer(partner).getName() : null;
         for (Player o : Bukkit.getOnlinePlayers()) {
            if (o.hasPermission("uhc.admin")) {
               this.msg().send(o, "late.request-staff", "player", p.getName());
               this.msg().send(o, partnerName != null ? "late.request-with" : "late.request-solo", "player", p.getName(), "mate", String.valueOf(partnerName));
               staff++;
            }
         }

         this.msg().send(p, staff > 0 ? "late.request-sent" : "late.request-no-staff");
      }
   }

   public void lateJoin(Player p) {
      if (!this.lateJoinOpen()) {
         this.msg().send(p, "late.closed");
      } else if (this.players.containsKey(p.getUniqueId())) {
         this.msg().send(p, "late.already");
      } else {
         GameSettings s = this.settings();
         this.players.put(p.getUniqueId(), new PlayerData(p.getUniqueId(), p.getName()));
         this.aliveView.add(p.getUniqueId());
         Team team = this.assignLateTeam(p);
         this.log.event(this.elapsed(), "LATE_JOIN", Map.of("player", p.getName(), "team", team.name()));
         this.msg().broadcast("late.joined", "player", p.getName());
         if (this.plugin.ironman() != null) {
            this.plugin.ironman().exclude(p.getUniqueId());
         }
         this.scatterSingle(p, true);
      }
   }

   /**
    * Late scatter manual del staff (/uhc ls <jugador> [compañero]): mete al jugador en la partida aunque
    * ya se haya cerrado el ingreso tardío. Con compañero, entra a su equipo.
    */
   public void forceLateScatter(CommandSender by, Player p, Player mate) {
      if (!this.state.running() || this.state == GameState.SCATTERING || this.state == GameState.FROZEN) {
         this.msg().send(by, "late.force-not-running");
      } else if (this.isAlive(p.getUniqueId())) {
         this.msg().send(by, "late.force-already-alive", "player", p.getName());
      } else if (this.players.containsKey(p.getUniqueId())) {
         this.msg().send(by, "late.force-dead", "player", p.getName());
      } else {
         GameSettings s = this.settings();
         this.staffSpectators.remove(p.getUniqueId());
         this.players.put(p.getUniqueId(), new PlayerData(p.getUniqueId(), p.getName()));
         this.aliveView.add(p.getUniqueId());
         Team team;
         if (mate != null && this.plugin.teams().teamOf(mate.getUniqueId()) != null) {
            team = this.plugin.teams().teamOf(mate.getUniqueId());
            this.plugin.teams().move(p.getUniqueId(), team);
            this.lateJoiners.remove(p.getUniqueId());
            this.lateJoiners.add(p.getUniqueId());
         } else {
            team = this.assignLateTeam(p);
         }

         this.log.event(this.elapsed(), "LATE_SCATTER_STAFF", Map.of("player", p.getName(), "team", team.name(), "by", by.getName()));
         this.logAdmin("late-scatter", by.getName(), Map.of("player", p.getName()));
         this.msg().broadcast("late.joined", "player", p.getName());
         if (this.plugin.ironman() != null) {
            this.plugin.ironman().exclude(p.getUniqueId());
         }
         this.scatterSingle(p, true);
      }
   }

   /** Si Anonymous está activo, disfraza a quien entra a la partida a mitad (LS o revivido). */
   private void anonymize(Player p) {
      if (this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("anonymous")) {
         Bukkit.getScheduler().runTask(this.plugin, () -> {
            if (p.isOnline() && this.isAlive(p.getUniqueId())) {
               this.plugin.scenarios().anonymous().disguisePlayer(p);
               if (this.plugin.hud() != null) {
                  this.plugin.hud().forceRefreshAnonymous();
               }
            }
         });
      }
   }

   private void scatterSingle(Player p, boolean prepare) {
      this.anonymize(p);

      World over = this.plugin.worlds().overworld();
      if (over != null) {
         WorldBorder b = over.getWorldBorder();
         double half = b.getSize() / 2.0 - 10.0;
         Player mate = null;
         Team t = this.plugin.teams().teamOf(p.getUniqueId());
         if (t != null) {
            for (UUID u : new ArrayList<>(t.members())) {
               Player other = Bukkit.getPlayer(u);
               if (other != null && !other.equals(p) && this.isAlive(u) && other.getWorld().equals(over)) {
                  mate = other;
                  break;
               }
            }
         }

         CompletableFuture<Location> future = mate != null
            ? SafeLocations.nearSafe(over, mate.getLocation().getX(), mate.getLocation().getZ(), b.getCenter().getX(), b.getCenter().getZ(), half, 30)
            : SafeLocations.randomSafeOrPlatform(over, b.getCenter().getX(), b.getCenter().getZ(), half, 40);
         future.thenAccept(loc -> {
            if (p.isOnline()) {
               p.teleportAsync(loc != null ? loc : over.getSpawnLocation()).thenAccept(ok -> {
                  if (prepare) {
                     this.preparePlayer(p);
                  }
               });
            }
         });
      }
   }

   public void teleportToCenter() {
      World over = this.plugin.worlds().overworld();
      if (over != null) {
         List<List<Player>> groups = new ArrayList<>();

         for (Team t : this.aliveTeams()) {
            List<Player> online = new ArrayList<>();

            for (UUID u : new ArrayList<>(t.members())) {
               Player p = Bukkit.getPlayer(u);
               if (p != null && this.isAlive(u)) {
                  online.add(p);
               }
            }

            if (!online.isEmpty()) {
               groups.add(online);
            }
         }

         WorldBorder b = over.getWorldBorder();
         double half = Math.max(2.0, this.settings().integer(Options.BORDER_FINAL) / 2.0 - 3.0);
         this.plugin
            .scatter()
            .scatter(over, b.getCenter().getX(), b.getCenter().getZ(), half, 5, groups, px -> {}, () -> this.msg().broadcast("announce.teleported-center"));
      }
   }

   public void onBorderClosed() {
      if (this.log != null) {
         this.log.event(this.elapsed(), "BORDER_CLOSED", Map.of("diameter", (int)this.plugin.border().diameter()));
      }
   }

   /**
    * Un staff que está jugando sale de la partida y pasa a espectar: no cuenta como muerte,
    * no da kill, no suelta nada y deja de contar para su equipo y para la victoria.
    */
   private void staffLeave(Player p) {
      UUID u = p.getUniqueId();
      if (this.players.remove(u) == null) {
         return;
      }

      this.refreshAliveView();
      this.plugin.combat().clear(u);
      this.plugin.teams().remove(u);
      this.staffSpectators.add(u);
      p.getInventory().clear();
      p.getEnderChest().clear();
      p.setLevel(0);
      p.setExp(0.0F);
      p.setFireTicks(0);
      for (org.bukkit.potion.PotionEffect ef : p.getActivePotionEffects()) {
         p.removePotionEffect(ef.getType());
      }

      if (this.plugin.scenarios().isEnabled("anonymous")) {
         this.plugin.scenarios().anonymous().undisguisePlayer(p);
      }

      this.makeSpectator(p);
      this.msg().broadcast("staff.left-game", "player", p.getName());
      this.msg().broadcast("elimination.remaining", "alive", String.valueOf(this.aliveCount()));
      this.checkVictory();
   }

   public void spectate(Player p) {
      if (this.state == GameState.LOBBY) {
         if (!isAdmin(p)) {
            this.msg().send(p, "no-permission");
         } else {
            if (this.staffSpectators.add(p.getUniqueId())) {
               this.msg().send(p, "staff.spectate-queued");
            } else {
               this.staffSpectators.remove(p.getUniqueId());
               this.msg().send(p, "staff.spectate-dequeued");
            }
         }
      } else if (this.isAlive(p.getUniqueId())) {
         if (isAdmin(p)) {
            this.staffLeave(p);
         } else {
            this.msg().send(p, "staff.spectate-alive");
         }
      } else if (!this.canSpectate(p)) {
         this.msg().send(p, "spectate.not-allowed");
      } else {
         if (isAdmin(p)) {
            this.staffSpectators.add(p.getUniqueId());
         }

         this.makeSpectator(p);
      }
   }

   /** Al cerrarse el ingreso tardío, los que esperan en el lobby sin jugar pasan a espectar. */
   private void autoSpectateLobby() {
      if (this.settings().bool(Options.SPECTATOR_AUTO_JOIN)) {
         for (Player p : Bukkit.getOnlinePlayers()) {
            if (!this.players.containsKey(p.getUniqueId())
               && !isAdmin(p)
               && !this.plugin.worlds().isUhcWorld(p.getWorld())
               && !this.plugin.arena().isInArena(p)
               && this.canSpectate(p)) {
               this.makeSpectator(p);
            }
         }
      }
   }

   /** A los espectadores (y al staff) les llega en el chat dónde murió el jugador; con clic van ahí. */
   private void announceDeathCoords(String victimName, Location where) {
      if (where == null || where.getWorld() == null || !this.plugin.getConfig().getBoolean("spectators-death-coords", true)) {
         return;
      }

      String x = String.valueOf(where.getBlockX());
      String y = String.valueOf(where.getBlockY());
      String z = String.valueOf(where.getBlockZ());
      String dim = switch (where.getWorld().getEnvironment()) {
         case NETHER -> "Nether";
         case THE_END -> "End";
         default -> "Overworld";
      };
      Component line = this.msg()
         .prefixed("spectate.death-coords", "player", victimName, "x", x, "y", y, "z", z, "world", dim)
         .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(this.msg().get("alerts.hover-fight", "x", x, "y", y, "z", z)))
         .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/uhc tp " + x + " " + y + " " + z + " " + where.getWorld().getName()));
      for (Player p : Bukkit.getOnlinePlayers()) {
         boolean spectator = !this.isAlive(p.getUniqueId()) && (p.getGameMode() == GameMode.SPECTATOR || isAdmin(p));
         if (spectator && this.plugin.worlds().isUhcWorld(p.getWorld()) || isAdmin(p) && !this.isAlive(p.getUniqueId())) {
            p.sendMessage(line);
         }
      }
   }

   private void makeSpectator(Player p) {
      p.setGlowing(false);
      World over = this.plugin.worlds().overworld();
      p.getInventory().clear();
      p.setGameMode(GameMode.SPECTATOR);
      Location death = this.deathLocations.get(p.getUniqueId());
      if (death != null) {
         p.teleport(death);
      } else if (over != null) {
         Location c = over.getWorldBorder().getCenter();
         p.teleport(new Location(over, c.getX(), over.getHighestBlockYAt(c.getBlockX(), c.getBlockZ()) + 20, c.getZ()));
      }

      this.msg().send(p, !isAdmin(p) && this.state != GameState.FINISHED ? "elimination.spectating-limited" : "elimination.spectating");
      this.refreshDebugInfo(p, true);
   }

   public void sendToLobby(Player p) {
      this.resetPlayer(p);
      p.setGameMode(GameMode.ADVENTURE);
      Location lobby = this.plugin.data().lobby();
      if (lobby != null) {
         p.teleport(lobby);
      } else if (isAdmin(p)) {
         this.msg().send(p, "lobby.not-set");
      }

      StarItem.give(this.plugin, p);
      com.roccolanciotti.uhc.gui.ArenaItem.give(this.plugin, p);
      if (p.isOp() || p.hasPermission("uhc.admin")) {
         StaffCompass.give(this.plugin, p);
      }

      this.refreshDebugInfo(p, false);
   }

   private void preparePlayer(Player p) {
      this.resetPlayer(p);
      this.plugin.worldRules().resetAdvancements(p);
      p.setGameMode(GameMode.SURVIVAL);
      this.refreshDebugInfo(p, false);
      this.plugin.scenarios().onPrepared(p);
   }

   private void resetPlayer(Player p) {
      p.closeInventory();
      p.getInventory().clear();
      p.setItemOnCursor(null);

      for (PotionEffect e : p.getActivePotionEffects()) {
         p.removePotionEffect(e.getType());
      }

      AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
      if (max != null) {
         max.setBaseValue(20.0);
      }

      this.heal(p);
      p.setExp(0.0F);
      p.setLevel(0);
      p.setFireTicks(0);
      p.setFallDistance(0.0F);
      this.fixGlowing(p);
   }

   /**
    * El brillo (glowing) queda guardado en los datos del jugador: si el server se apaga con alguien
    * brillando (PermaGlow), al volver seguía brillando. Solo brilla quien está vivo con PermaGlow activo.
    */
   public void fixGlowing(Player p) {
      boolean permaglow = this.state.running()
         && this.isAlive(p.getUniqueId())
         && this.plugin.scenarios().isEnabled("permaglow")
         && this.plugin.scenarios().permaglow().isGlowingActive();
      if (p.isGlowing() != permaglow) {
         p.setGlowing(permaglow);
      }
   }

   private void heal(Player p) {
      AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
      p.setHealth(max != null ? max.getValue() : 20.0);
      p.setFoodLevel(20);
      p.setSaturation(20.0F);
      p.setExhaustion(0.0F);
      p.setFireTicks(0);
   }

   public void gotoWorld(Player p, String target) {
      if (this.state.running() && this.isAlive(p.getUniqueId())) {
         this.msg().send(p, "goto.alive");
      } else {
         String t = target.toLowerCase(Locale.ROOT);

         World w = switch (t) {
            case "lobby" -> {
               Location lobby = this.plugin.data().lobby();
               yield lobby == null ? null : lobby.getWorld();
            }
            case "uhc", "overworld", "uhc_world" -> this.plugin.worlds().overworld();
            case "nether", "uhc_world_nether" -> this.plugin.worlds().nether();
            case "end", "uhc_world_the_end" -> this.plugin.worlds().end();
            default -> Bukkit.getWorld(target);
         };
         if (w == null) {
            boolean uhcTarget = List.of("uhc", "overworld", "uhc_world", "nether", "end").contains(t);
            this.msg().send(p, uhcTarget ? "goto.no-uhc-world" : "goto.unknown", "world", target);
         } else {
            Location lobby = this.plugin.data().lobby();
            if (lobby != null && w.equals(lobby.getWorld())) {
               this.sendToLobby(p);
               this.msg().send(p, "goto.done", "world", w.getName());
            } else {
               StarItem.remove(this.plugin, p);
               com.roccolanciotti.uhc.gui.ArenaItem.remove(this.plugin, p);
               p.setGameMode(GameMode.SPECTATOR);
               Location dest;
               if (w.getEnvironment() == Environment.THE_END) {
                  dest = new Location(w, 100.5, 55.0, 0.5);
               } else if (this.plugin.worlds().isUhcWorld(w) && w.getEnvironment() == Environment.NORMAL) {
                  Location c = w.getWorldBorder().getCenter();
                  dest = new Location(w, c.getX(), w.getHighestBlockYAt(c.getBlockX(), c.getBlockZ()) + 10, c.getZ());
               } else {
                  dest = w.getSpawnLocation();
               }

               p.teleport(dest);
               this.msg().send(p, "goto.done", "world", w.getName());
            }
         }
      }
   }

   public void logAdmin(String action, String by, Map<String, Object> extra) {
      if (this.log != null) {
         Map<String, Object> data = new LinkedHashMap<>();
         data.put("action", action);
         data.put("by", by);
         data.putAll(extra);
         this.log.event(this.elapsed(), "ADMIN", data);
      }
   }

   public void logEvent(String type) {
      if (this.log != null) {
         this.log.event(this.elapsed(), type, Map.of());
      }
   }

   public void logWarning(String message) {
      if (this.log != null) {
         this.log.event(this.elapsed(), "ERROR", Map.of("message", message));
      }
   }

   public record Belongings(List<ItemStack> drop, ItemStack[] contents, int level, float exp) {
   }

   public static enum ReviveLocation {
      DEATH,
      TEAM,
      SCATTER;

      public static GameManager.ReviveLocation parse(String raw) {
         if (raw != null && !raw.isBlank()) {
            String var1 = raw.trim().toLowerCase(Locale.ROOT);

            return switch (var1) {
               case "muerte", "death", "lugar", "origin" -> DEATH;
               case "equipo", "team", "compañero", "companero", "mate" -> TEAM;
               case "scatter", "latescatter", "late-scatter", "random", "azar" -> SCATTER;
               default -> null;
            };
         } else {
            return DEATH;
         }
      }
   }
}
