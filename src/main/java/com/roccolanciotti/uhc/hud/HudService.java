package com.roccolanciotti.uhc.hud;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameManager;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.game.PlayerData;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.team.Team;
import com.roccolanciotti.uhc.team.TeamManager;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.Text;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Level;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.bossbar.BossBar.Overlay;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.StyleBuilderApplicable;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.RenderType;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team.Option;
import org.bukkit.scoreboard.Team.OptionStatus;

public final class HudService implements Listener {
   private static final int MAX_LINES = 15;
   private static final String LINE_PREFIX = "line";
   private static final String KB_PREFIX = "kb_";
   private static final String KB_HEADER = "kb_!header";
   private static final String KB_PVE = "kb_~pve";
   private static final String TEAM_PREFIX = "uhc_t";
   private static final String TAB_OBJ = "uhc_tab";
   private static final String BELOW_OBJ = "uhc_below";
   private final UHCPlugin plugin;
   private final Map<UUID, Scoreboard> boards = new HashMap<>();
   private final Map<UUID, BossBar> bars = new HashMap<>();
   private final Map<UUID, Boolean> killboardMode = new HashMap<>();
   private final Map<String, Integer> lastHealth = new HashMap<>();
   private final Set<UUID> fresh = new HashSet<>();
   private final Map<UUID, Component> lastListName = new HashMap<>();
   private final Map<UUID, Map<UUID, Component>> lastPerViewerListName = new HashMap<>();
   private int syncedTeamsVersion = -1;
   private boolean syncedTeamsVisible;
   private boolean syncedAnonymous;
   private boolean syncedSecretTeams;
   private long lastRedrawSecond = -1L;
   private BukkitTask task;
   private final Set<String> reportedErrors = new HashSet<>();

   public HudService(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public void forceRefreshAnonymous() {
      if (!Bukkit.isPrimaryThread()) {
         Bukkit.getScheduler().runTask(this.plugin, this::forceRefreshAnonymous);
      } else {
         this.syncedTeamsVersion = -1;
         this.lastRedrawSecond = -1L;
         this.lastListName.clear();
         this.lastPerViewerListName.clear();
         this.safely("tablist", this::syncTabList);
      }
   }

   private boolean anonymousActive() {
      return this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("anonymous") && this.plugin.game().state().running();
   }

   public void start() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         this.setup(p);
      }

      this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this::update, 5L, 5L);
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
      }

      for (Player p : Bukkit.getOnlinePlayers()) {
         BossBar bar = this.bars.remove(p.getUniqueId());
         if (bar != null) {
            p.hideBossBar(bar);
         }

         p.playerListName(null);
         p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
      }

      this.boards.clear();
      this.killboardMode.clear();
      this.lastListName.clear();
      this.lastPerViewerListName.clear();
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      this.setup(e.getPlayer());
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      UUID u = e.getPlayer().getUniqueId();
      this.boards.remove(u);
      this.killboardMode.remove(u);
      this.fresh.remove(u);
      this.lastListName.remove(u);
      this.lastPerViewerListName.remove(u);

      for (Map<UUID, Component> map : this.lastPerViewerListName.values()) {
         map.remove(u);
      }

      this.lastHealth.remove(e.getPlayer().getName());
      BossBar bar = this.bars.remove(u);
      if (bar != null) {
         e.getPlayer().hideBossBar(bar);
      }

      String name = e.getPlayer().getName();

      for (Scoreboard sb : this.boards.values()) {
         for (String obj : new String[]{"uhc_tab", "uhc_below"}) {
            Objective o = sb.getObjective(obj);
            if (o != null) {
               o.getScore(name).resetScore();
            }
         }
      }
   }

   private void setup(Player p) {
      Scoreboard sb = Bukkit.getScoreboardManager().getNewScoreboard();
      Objective side = sb.registerNewObjective("uhc_side", Criteria.DUMMY, Component.text("UHC"));
      side.setDisplaySlot(DisplaySlot.SIDEBAR);
      side.numberFormat(NumberFormat.blank());
      Objective tab = sb.registerNewObjective("uhc_tab", Criteria.DUMMY, Component.text("❤"), RenderType.HEARTS);
      tab.setDisplaySlot(DisplaySlot.PLAYER_LIST);
      Objective below = sb.registerNewObjective("uhc_below", Criteria.DUMMY, this.plugin.messages().get("hud.below-name"), RenderType.INTEGER);
      below.setDisplaySlot(DisplaySlot.BELOW_NAME);
      p.setScoreboard(sb);
      this.boards.put(p.getUniqueId(), sb);
      this.killboardMode.put(p.getUniqueId(), false);
      this.fresh.add(p.getUniqueId());
      this.lastListName.remove(p.getUniqueId());
      this.bars.put(p.getUniqueId(), BossBar.bossBar(Component.empty(), 1.0F, Color.YELLOW, Overlay.PROGRESS));
   }

   private boolean useKillboard(GameState state) {
      return state != GameState.LOBBY && !"LINES".equalsIgnoreCase(this.plugin.getConfig().getString("scoreboard.game-style", "KILLBOARD"));
   }

   private long updates;

   private void update() {
      this.updates++;
      boolean freshJoin = !this.fresh.isEmpty();
      this.safely("vida", this::syncHealth);
      this.safely("equipos", this::syncTeams);
      // La lista del TAB arma un nombre por cada par de jugadores: 1 vez por segundo alcanza
      if (freshJoin || this.updates % 4L == 0L) {
         this.safely("tablist", this::syncTabList);
      }

      this.fresh.clear();
      long second = System.currentTimeMillis() / 1000L;
      if (second != this.lastRedrawSecond) {
         this.lastRedrawSecond = second;
         this.safely("scoreboard", this::redraw);
      }
   }

   private void safely(String part, Runnable r) {
      try {
         r.run();
      } catch (RuntimeException var4) {
         if (this.reportedErrors.add(part + var4)) {
            this.plugin.getLogger().log(Level.WARNING, "Error en el HUD (" + part + ")", (Throwable)var4);
         }
      }
   }

   /** viewer → (equipo → regla del nombre) para los equipos que se muestran con NametagService (color hex). */
   private final Map<UUID, Map<String, OptionStatus>> customTags = new java.util.concurrent.ConcurrentHashMap<>();
   private final Map<UUID, Boolean> healthShown = new java.util.concurrent.ConcurrentHashMap<>();

   public OptionStatus customTagVis(UUID viewer, String teamKey) {
      Map<String, OptionStatus> m = this.customTags.get(viewer);
      return m == null ? null : m.get(teamKey);
   }

   public boolean healthShown(UUID viewer) {
      return this.healthShown.getOrDefault(viewer, true);
   }

   private static int health(Player p) {
      return com.roccolanciotti.uhc.util.HudHelper.displayHealth(p);
   }

   private void syncHealth() {
      for (Player target : new ArrayList<>(Bukkit.getOnlinePlayers())) {
         int hp = health(target);
         boolean changed = !Objects.equals(this.lastHealth.get(target.getName()), hp);
         if (changed) {
            this.lastHealth.put(target.getName(), hp);
         }

         for (Entry<UUID, Scoreboard> e : this.boards.entrySet()) {
            if (changed || this.fresh.contains(e.getKey())) {
               writeHealth(e.getValue(), target.getName(), hp);
            }
         }
      }
   }

   private static void writeHealth(Scoreboard sb, String name, int hp) {
      Objective tab = sb.getObjective("uhc_tab");
      Objective below = sb.getObjective("uhc_below");
      if (tab != null) {
         tab.getScore(name).setScore(hp);
      }

      if (below != null) {
         below.getScore(name).setScore(hp);
      }
   }

   private boolean teamsVisible() {
      return this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("love-at-first-sight")
         ? true
         : !this.plugin.game().settings().choice(Options.TEAM_MODE).equals("FFA") || Team.ffaColors();
   }

   private void syncTeams() {
      TeamManager tm = this.plugin.teams();
      boolean visible = this.teamsVisible();
      boolean anon = this.anonymousActive();
      boolean secret = this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("secret-teams") && this.plugin.game().state().running();
      boolean all = tm.version() != this.syncedTeamsVersion
         || visible != this.syncedTeamsVisible
         || anon != this.syncedAnonymous
         || secret != this.syncedSecretTeams;
      if (all || !this.fresh.isEmpty()) {
         Map<String, Team> wanted = new LinkedHashMap<>();
         Map<String, List<String>> entries = new HashMap<>();
         String anonId = "uhc_tanon";
         boolean hideTeammates = anon && this.plugin.scenarios().anonymous().hideTeammates();
         if (anon) {
            if (visible && !hideTeammates) {
               Set<String> assigned = new HashSet<>();

               for (Team t : tm.teams()) {
                  String id = "uhc_t" + t.id();
                  wanted.put(id, t);
                  List<String> mems = tm.memberNames(t);
                  entries.put(id, mems);
                  assigned.addAll(mems);
               }

               List<String> unassigned = Bukkit.getOnlinePlayers().stream().<String>map(Player::getName).filter(n -> !assigned.contains(n)).toList();
               if (!unassigned.isEmpty()) {
                  wanted.put(anonId, null);
                  entries.put(anonId, unassigned);
               }
            } else {
               wanted.put(anonId, null);
               entries.put(anonId, Bukkit.getOnlinePlayers().stream().<String>map(Player::getName).toList());
            }
         } else if (visible) {
            for (Team t : tm.teams()) {
               String id = "uhc_t" + t.id();
               wanted.put(id, t);
               entries.put(id, tm.memberNames(t));
            }
         }

         for (Entry<UUID, Scoreboard> e : this.boards.entrySet()) {
            if (all || this.fresh.contains(e.getKey())) {
               Player viewer = Bukkit.getPlayer(e.getKey());
               boolean isDead = viewer == null || !this.plugin.game().isAlive(viewer.getUniqueId()) || viewer.getGameMode() == GameMode.SPECTATOR;
               this.applyTeams(e.getValue(), wanted, entries, visible, anon && !isDead, hideTeammates, secret, viewer, isDead);
               updateHealthSlots(e.getValue(), isDead || !anon);
               this.healthShown.put(e.getKey(), isDead || !anon);
            }
         }

         this.syncedTeamsVersion = tm.version();
         this.syncedTeamsVisible = visible;
         this.syncedAnonymous = anon;
         this.syncedSecretTeams = secret;
      }
   }

   public void syncTabList() {
      TeamManager tm = this.plugin.teams();
      boolean visible = this.teamsVisible();
      boolean anon = this.anonymousActive();
      boolean secret = this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("secret-teams") && this.plugin.game().state().running();
      String disguise = anon ? this.plugin.scenarios().anonymous().disguiseName() : null;
      boolean packetsAvailable = TabListPackets.isAvailable();

      for (Player p : Bukkit.getOnlinePlayers()) {
         Component baseName;
         if (anon) {
            boolean isDead = !this.plugin.game().isAlive(p.getUniqueId()) || p.getGameMode() == GameMode.SPECTATOR;
            if (isDead) {
               Team t = visible ? tm.teamOf(p.getUniqueId()) : null;
               boolean isFFA = this.plugin.game().settings().choice(Options.TEAM_MODE).equals("FFA");
               boolean showTeam = visible && t != null && (!isFFA || t.size() > 1 || Team.ffaColors());
               baseName = (Component)(t != null && showTeam
                  ? t.prefix().append(Component.text(p.getName(), NamedTextColor.GRAY))
                  : Component.text(p.getName(), NamedTextColor.GRAY));
            } else {
               baseName = Component.text(disguise, NamedTextColor.GRAY);
            }
         } else if (secret) {
            baseName = Component.text(p.getName(), NamedTextColor.WHITE);
         } else {
            Team t = visible ? tm.teamOf(p.getUniqueId()) : null;
            boolean isFFA = this.plugin.game().settings().choice(Options.TEAM_MODE).equals("FFA");
            boolean showTeam = visible && t != null && (!isFFA || t.size() > 1 || Team.ffaColors());
            baseName = t != null && showTeam ? t.prefix().append(Component.text(p.getName(), Team.tabColor(t))) : null;
         }

         if (!Objects.equals(this.lastListName.get(p.getUniqueId()), baseName) || !this.lastListName.containsKey(p.getUniqueId())) {
            this.lastListName.put(p.getUniqueId(), baseName);
            p.playerListName(baseName);
         }
      }

      if (packetsAvailable) {
         for (Player viewer : Bukkit.getOnlinePlayers()) {
            boolean viewerDead = !this.plugin.game().isAlive(viewer.getUniqueId()) || viewer.getGameMode() == GameMode.SPECTATOR;
            Team myTeam = tm.teamOf(viewer.getUniqueId());
            Map<UUID, Component> viewerCache = this.lastPerViewerListName.computeIfAbsent(viewer.getUniqueId(), k -> new HashMap<>());

            for (Player target : Bukkit.getOnlinePlayers()) {
               Component comp;
               if (viewerDead) {
                  Team t = visible ? tm.teamOf(target.getUniqueId()) : null;
                  boolean isFFA = this.plugin.game().settings().choice(Options.TEAM_MODE).equals("FFA");
                  boolean showTeam = visible && t != null && (!isFFA || t.size() > 1 || Team.ffaColors());
                  comp = (Component)(t != null && showTeam
                     ? t.prefix().append(Component.text(target.getName(), Team.tabColor(t)))
                     : Component.text(target.getName(), NamedTextColor.WHITE));
               } else if (anon) {
                  if (target.equals(viewer)) {
                     comp = Component.text(viewer.getName(), (TextColor)(myTeam != null ? Team.tabColor(myTeam) : NamedTextColor.WHITE));
                  } else if (myTeam != null && myTeam.members().contains(target.getUniqueId())) {
                     comp = Component.text(target.getName(), Team.tabColor(myTeam));
                  } else {
                     comp = Component.text(disguise, NamedTextColor.GRAY);
                  }
               } else if (secret) {
                  boolean isTeammate = myTeam != null && myTeam.members().contains(target.getUniqueId());
                  comp = Component.text(target.getName(), (TextColor)(isTeammate && myTeam != null ? Team.tabColor(myTeam) : NamedTextColor.WHITE));
               } else {
                  Team t = visible ? tm.teamOf(target.getUniqueId()) : null;
                  boolean isFFA = this.plugin.game().settings().choice(Options.TEAM_MODE).equals("FFA");
                  boolean showTeam = visible && t != null && (!isFFA || t.size() > 1 || Team.ffaColors());
                  comp = t != null && showTeam ? t.prefix().append(Component.text(target.getName(), Team.tabColor(t))) : null;
               }

               Component cached = viewerCache.get(target.getUniqueId());
               if (!Objects.equals(cached, comp)) {
                  viewerCache.put(target.getUniqueId(), comp);
                  TabListPackets.send(viewer, target, comp);
               }
            }
         }
      }
   }

   private static void updateHealthSlots(Scoreboard sb, boolean showHealth) {
      Objective tab = sb.getObjective("uhc_tab");
      Objective below = sb.getObjective("uhc_below");
      if (tab != null) {
         DisplaySlot want = showHealth ? DisplaySlot.PLAYER_LIST : null;
         if (tab.getDisplaySlot() != want) {
            tab.setDisplaySlot(want);
         }
      }

      if (below != null) {
         DisplaySlot want = showHealth ? DisplaySlot.BELOW_NAME : null;
         if (below.getDisplaySlot() != want) {
            below.setDisplaySlot(want);
         }
      }
   }

   private void applyTeams(
      Scoreboard sb,
      Map<String, Team> wanted,
      Map<String, List<String>> entries,
      boolean teamsVisible,
      boolean hideNametags,
      boolean hideTeammates,
      boolean secretTeams,
      Player viewer,
      boolean isDead
   ) {
      for (org.bukkit.scoreboard.Team st : new ArrayList<>(sb.getTeams())) {
         if (st.getName().startsWith("uhc_t") && !wanted.containsKey(st.getName())) {
            st.unregister();
         }
      }

      boolean isAdmin = isDead && viewer != null && viewer.hasPermission("uhc.admin");
      boolean anon = this.anonymousActive();
      Map<String, OptionStatus> custom = viewer == null ? null : this.customTags.computeIfAbsent(viewer.getUniqueId(), k -> new java.util.concurrent.ConcurrentHashMap<>());
      if (custom != null) {
         custom.keySet().retainAll(wanted.keySet());
      }

      boolean hexTags = NametagService.enabled(this.plugin) && NametagService.nameUsesTeamColor();

      for (Entry<String, Team> w : wanted.entrySet()) {
         Team t = w.getValue();
         org.bukkit.scoreboard.Team stx = sb.getTeam(w.getKey());
         if (stx == null) {
            stx = sb.registerNewTeam(w.getKey());
            stx.setAllowFriendlyFire(true);
            stx.setCanSeeFriendlyInvisibles(true);
         }

         boolean isMyTeam = viewer != null && t != null && t.members().contains(viewer.getUniqueId());
         boolean canSeeThisTeam;
         if (isDead || isAdmin) {
            canSeeThisTeam = true;
         } else if (anon) {
            canSeeThisTeam = isMyTeam;
         } else if (secretTeams) {
            canSeeThisTeam = isMyTeam;
         } else {
            canSeeThisTeam = true;
         }

         boolean isFFA = this.plugin.game().settings().choice(Options.TEAM_MODE).equals("FFA");
         boolean showTeam = teamsVisible && t != null && (!isFFA || t.size() > 1 || Team.ffaColors());
         Component wantPrefix = (Component)(showTeam && canSeeThisTeam ? t.prefix() : Component.empty());
         if (!wantPrefix.equals(stx.prefix())) {
            stx.prefix(wantPrefix);
         }

         NamedTextColor wantColor = showTeam && canSeeThisTeam ? t.nametagColor() : NamedTextColor.WHITE;
         if (!stx.hasColor() || stx.color() != wantColor) {
            stx.color(wantColor);
         }

         OptionStatus tagVis;
         if (isDead) {
            tagVis = OptionStatus.ALWAYS;
         } else if (anon) {
            tagVis = isMyTeam ? OptionStatus.ALWAYS : OptionStatus.NEVER;
         } else if (!hideNametags) {
            tagVis = OptionStatus.ALWAYS;
         } else if (w.getKey().equals("uhc_tanon")) {
            tagVis = OptionStatus.NEVER;
         } else if (teamsVisible && !hideTeammates) {
            tagVis = OptionStatus.FOR_OTHER_TEAMS;
         } else {
            tagVis = OptionStatus.NEVER;
         }

         // Color hex: Minecraft no lo puede mostrar en el nombre → se esconde y lo dibuja NametagService
         boolean useCustom = hexTags && custom != null && t != null && showTeam && canSeeThisTeam && !NametagService.isVanillaColor(t.color());
         if (useCustom) {
            custom.put(w.getKey(), tagVis);
            tagVis = OptionStatus.NEVER;
         } else if (custom != null) {
            custom.remove(w.getKey());
         }

         stx.setOption(Option.NAME_TAG_VISIBILITY, tagVis);
         Set<String> names = new HashSet<>(entries.getOrDefault(w.getKey(), List.of()));

         for (String old : new ArrayList<>(stx.getEntries())) {
            if (!names.contains(old)) {
               stx.removeEntry(old);
            }
         }

         for (String n : names) {
            if (!stx.hasEntry(n)) {
               stx.addEntry(n);
            }
         }
      }
   }

   private void redraw() {
      GameManager g = this.plugin.game();
      Messages m = this.plugin.messages();
      GameState state = g.state();
      boolean killboard = this.useKillboard(state);
      String host = g.hostName() != null ? g.hostName() : m.raw("hud.no-host");
      String server = this.plugin.getConfig().getString("server-name", "UHC");
      String time = Text.time(g.elapsed());
      String border = String.valueOf((int)this.plugin.border().diameter());
      String phase = m.raw("phase." + state.name().toLowerCase(Locale.ROOT));
      String alive = String.valueOf(g.aliveCount());
      String online = String.valueOf(Bukkit.getOnlinePlayers().size());
      String title = this.plugin.getConfig().getString("scoreboard.title", "{server} <gray>{host}");
      List<String> template = killboard ? List.of() : this.plugin.getConfig().getStringList(state == GameState.LOBBY ? "scoreboard.lobby" : "scoreboard.game");
      List<PlayerData> top = killboard ? List.of() : g.topKills(5);
      Component bossText = this.bossText(g, m, time);
      Component actionText = this.actionText(g, m);

      for (Player p : Bukkit.getOnlinePlayers()) {
         Scoreboard sb = this.boards.get(p.getUniqueId());
         Objective side = sb == null ? null : sb.getObjective("uhc_side");
         if (side != null) {
            PlayerData own = g.data(p.getUniqueId());
            String[] ph = new String[]{
               "server",
               server,
               "host",
               host,
               "time",
               time,
               "border",
               border,
               "phase",
               phase,
               "alive",
               alive,
               "players",
               online,
               "kills",
               String.valueOf(own == null ? 0 : own.kills())
            };
            side.displayName(Text.parse(m.fillRich(title, ph)));
            if (!Boolean.valueOf(killboard).equals(this.killboardMode.get(p.getUniqueId()))) {
               side.numberFormat((NumberFormat)(killboard ? NumberFormat.styled(new StyleBuilderApplicable[]{NamedTextColor.RED}) : NumberFormat.blank()));
               this.killboardMode.put(p.getUniqueId(), killboard);
            }

            if (killboard) {
               this.renderKillboard(sb, side, this.killboardRows(g, m, p), alive);
            } else {
               this.renderLines(sb, side, template, top, ph, m, p);
            }

            BossBar bar = this.bars.get(p.getUniqueId());
            if (bar != null) {
               if (bossText != null) {
                  bar.name(bossText);
                  com.roccolanciotti.uhc.util.HudHelper.showBossBar(p, bar);
               } else {
                  p.hideBossBar(bar);
               }
            }

            if (actionText != null) {
               com.roccolanciotti.uhc.util.HudHelper.actionBar(p, actionText);
            }
         }
      }
   }

   private Map<String, Component> killboardRows(GameManager g, Messages m, Player viewer) {
      boolean isDeadViewer = viewer == null || !g.isAlive(viewer.getUniqueId()) || viewer.getGameMode() == GameMode.SPECTATOR;
      boolean anon = this.anonymousActive();
      boolean secret = this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("secret-teams") && g.state().running();
      String disguise = anon ? this.plugin.scenarios().anonymous().disguiseName() : null;
      Team myTeam = viewer != null ? this.plugin.teams().teamOf(viewer.getUniqueId()) : null;
      boolean visible = this.teamsVisible();
      boolean isFFA = this.plugin.game().settings().choice(Options.TEAM_MODE).equals("FFA");

      record Row(String entry, int kills, Component text) {
      }

      List<Row> rows = new ArrayList<>();
      int idx = 1;

      for (PlayerData d : g.participants()) {
         if (d.kills() > 0) {
            boolean isTeammate = myTeam != null && myTeam.members().contains(d.uuid());
            boolean isSelf = viewer != null && d.uuid().equals(viewer.getUniqueId());
            boolean masked = anon && !isDeadViewer && !isSelf && !isTeammate;
            String shownName = masked ? disguise : d.name();
            String entryKey = masked ? "kb_anon_" + idx++ : "kb_" + d.name();
            Team t = this.plugin.teams().teamOf(d.uuid());
            boolean showTeam = visible && t != null && (!isFFA || t.size() > 1 || Team.ffaColors());
            boolean canSeeTeam = !masked && showTeam && (!secret || isDeadViewer || isTeammate || isSelf);
            Component text;
            if (canSeeTeam && t != null) {
               TextColor teamColor = Team.nameColor(t);
               Component prefix = Component.text("[" + t.symbol() + "] ", teamColor);
               if (d.alive()) {
                  text = prefix.append(Component.text(shownName, teamColor));
               } else {
                  text = prefix.append(Component.text(shownName, NamedTextColor.GRAY).decorate(TextDecoration.STRIKETHROUGH));
               }
            } else if (d.alive()) {
               text = Component.text(shownName, NamedTextColor.WHITE);
            } else {
               text = Component.text(shownName, NamedTextColor.GRAY).decorate(TextDecoration.STRIKETHROUGH);
            }

            rows.add(new Row(entryKey, d.kills(), text));
         }
      }

      if (g.pveKills() > 0) {
         rows.add(new Row("kb_~pve", g.pveKills(), m.get("hud.killboard-pve")));
      }

      rows.sort(Comparator.comparingInt(Row::kills).reversed());
      Map<String, Component> out = new LinkedHashMap<>();

      for (Row r : rows.subList(0, Math.min(rows.size(), 14))) {
         out.put(r.entry() + "#" + r.kills(), r.text());
      }

      return out;
   }

   private void renderKillboard(Scoreboard sb, Objective side, Map<String, Component> rows, String alive) {
      Set<String> wanted = new HashSet<>();
      wanted.add("kb_!header");
      Score header = side.getScore("kb_!header");
      header.setScore(Integer.MAX_VALUE);
      header.customName(this.plugin.messages().get("hud.killboard-header"));
      header.numberFormat(NumberFormat.fixed(Component.text(alive, NamedTextColor.RED)));

      for (Entry<String, Component> row : rows.entrySet()) {
         String key = row.getKey();
         int hash = key.lastIndexOf(35);
         String entry = key.substring(0, hash);
         int kills = Integer.parseInt(key.substring(hash + 1));
         wanted.add(entry);
         Score s = side.getScore(entry);
         s.setScore(kills);
         s.customName(row.getValue());
      }

      resetExcept(sb, wanted);
   }

   private void renderLines(Scoreboard sb, Objective side, List<String> template, List<PlayerData> top, String[] base, Messages m, Player viewer) {
      GameManager g = this.plugin.game();
      boolean isDeadViewer = viewer == null || !g.isAlive(viewer.getUniqueId()) || viewer.getGameMode() == GameMode.SPECTATOR;
      boolean anon = this.anonymousActive();
      boolean secret = this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("secret-teams") && g.state().running();
      String disguise = anon ? this.plugin.scenarios().anonymous().disguiseName() : null;
      Team myTeam = viewer != null ? this.plugin.teams().teamOf(viewer.getUniqueId()) : null;
      boolean visible = this.teamsVisible();
      boolean isFFA = this.plugin.game().settings().choice(Options.TEAM_MODE).equals("FFA");
      List<String> ph = new ArrayList<>(List.of(base));

      for (int i = 0; i < 5; i++) {
         ph.add("top" + (i + 1));
         if (i < top.size()) {
            PlayerData td = top.get(i);
            boolean isTeammate = myTeam != null && myTeam.members().contains(td.uuid());
            boolean isSelf = viewer != null && td.uuid().equals(viewer.getUniqueId());
            boolean masked = anon && !isDeadViewer && !isSelf && !isTeammate;
            String kName = masked ? disguise : td.name();
            Team kt = this.plugin.teams().teamOf(td.uuid());
            boolean showTeam = visible && kt != null && (!isFFA || kt.size() > 1 || Team.ffaColors());
            boolean canSeeKTeam = !masked && showTeam && (!secret || isDeadViewer || isTeammate || isSelf);
            String playerFormatted;
            if (canSeeKTeam && kt != null) {
               String hex = Team.nameColor(kt).asHexString();
               playerFormatted = td.alive()
                  ? "<" + hex + ">[" + kt.symbol() + "] " + kName + "</" + hex + ">"
                  : "<" + hex + ">[" + kt.symbol() + "] </" + hex + "><gray><st>" + kName + "</st></gray>";
            } else {
               playerFormatted = td.alive() ? "<white>" + kName + "</white>" : "<gray><st>" + kName + "</st></gray>";
            }

            ph.add(m.fillRich(m.raw("hud.top-line"), "pos", String.valueOf(i + 1), "player", playerFormatted, "kills", String.valueOf(td.kills())));
         } else {
            ph.add(m.fill(m.raw("hud.top-empty"), "pos", String.valueOf(i + 1)));
         }
      }

      String[] placeholders = ph.toArray(new String[0]);
      Set<String> wanted = new HashSet<>();
      int lines = Math.min(15, template.size());

      for (int ix = 0; ix < lines; ix++) {
         String entry = "line" + ix;
         wanted.add(entry);
         Score score = side.getScore(entry);
         score.setScore(lines - ix);
         score.customName(Text.parse(m.fillRich(template.get(ix), placeholders)));
      }

      resetExcept(sb, wanted);
   }

   private static void resetExcept(Scoreboard sb, Set<String> wanted) {
      Objective side = sb.getObjective("uhc_side");
      if (side != null) {
         for (String entry : new ArrayList<>(sb.getEntries())) {
            if ((entry.startsWith("kb_") || entry.startsWith("line")) && !wanted.contains(entry)) {
               side.getScore(entry).resetScore();
            }
         }
      }
   }

   private Component bossText(GameManager g, Messages m, String time) {
      return switch (g.state()) {
         case SCATTERING -> m.get("bossbar.scattering");
         case FROZEN -> g.countdown() >= 0 ? m.get("bossbar.countdown", "seconds", String.valueOf(g.countdown())) : m.get("bossbar.preparing");
         case GRACE, PVP, MEETUP -> m.get(g.paused() ? "bossbar.paused" : "bossbar.elapsed", "time", time);
         case FINISHED -> m.get("bossbar.finished", "time", time);
         default -> null;
      };
   }

   private Component actionText(GameManager g, Messages m) {
      if (g.isDeveloperMode()) {
         return com.roccolanciotti.uhc.util.Text.parse("<red><b>MODO PRUEBAS</b> <gray>· esta partida no cuenta");
      } else if (!g.state().playing()) {
         return null;
      } else if (g.paused()) {
         return m.get("actionbar.paused");
      } else {
         GameSettings s = g.settings();
         long pvp = s.integer(Options.PVP_TIME);
         long meetup = s.integer(Options.MEETUP_TIME);
         long now = g.elapsed();
         if (now < pvp && !g.hasFired("pvp")) {
            return m.get("actionbar.pvp", "time", Text.time(pvp - now));
         } else {
            return now < meetup && !g.hasFired("meetup")
               ? m.get("actionbar.meetup", "time", Text.time(meetup - now))
               : m.get("actionbar.border", "size", String.valueOf((int)this.plugin.border().diameter()));
         }
      }
   }
}
