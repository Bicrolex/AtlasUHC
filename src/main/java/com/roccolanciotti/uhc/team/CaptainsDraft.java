package com.roccolanciotti.uhc.team;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.gui.Menu;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

/**
 * Modo de equipos CAPTAINS: antes de empezar se eligen N capitanes (los que marcó el staff y, si faltan, al azar),
 * cada uno queda como líder de su propio equipo y van eligiendo de a un jugador por turno desde un menú con
 * las cabezas de los que todavía no tienen equipo. Cuando se elige al último, arranca el scatter.
 */
public final class CaptainsDraft implements Listener {
   private final UHCPlugin plugin;
   /** Capitanes marcados por el staff (se conservan entre partidas mientras estén conectados). */
   private final Set<UUID> chosen = new LinkedHashSet<>();
   private final List<UUID> captains = new ArrayList<>();
   private final Set<UUID> pool = new LinkedHashSet<>();
   private boolean active;
   private boolean completed;
   private int pickNumber;
   private long deadline;
   private long lastOpen;
   private CommandSender starter;
   private BukkitTask task;

   public CaptainsDraft(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public void start() {
      Bukkit.getPluginManager().registerEvents(this, this.plugin);
   }

   public boolean active() {
      return this.active;
   }

   /** true una sola vez: el draft terminó y GameManager.start puede seguir con el scatter. */
   public boolean consumeCompleted() {
      boolean c = this.completed;
      this.completed = false;
      return c;
   }

   public Set<UUID> chosenCaptains() {
      return this.chosen;
   }

   private String prefix() {
      return this.plugin.messages().raw("prefix");
   }

   private void broadcast(String mini) {
      Bukkit.broadcast(Text.parse(this.prefix() + mini));
   }

   private static String name(UUID u) {
      Player p = Bukkit.getPlayer(u);
      return p != null ? p.getName() : String.valueOf(Bukkit.getOfflinePlayer(u).getName());
   }

   private int pickSeconds() {
      return Math.max(5, this.plugin.getConfig().getInt("captains.pick-seconds", 30));
   }

   // ----------------------------------------------------------------- staff

   public boolean toggleChosen(UUID u) {
      if (!this.chosen.remove(u)) {
         this.chosen.add(u);
         return true;
      }

      return false;
   }

   // ----------------------------------------------------------------- draft

   /** Lo llama GameManager.start cuando el modo es CAPTAINS y todavía no se hizo el draft. */
   public void begin(CommandSender sender, List<UUID> candidates) {
      if (this.active) {
         sender.sendMessage(Text.parse(this.prefix() + "<red>Ya hay una elección de capitanes en curso. <gray>/uhc captains cancel</gray> para cancelarla."));
         return;
      }

      int teams = this.plugin.game().settings().integer(Options.CAPTAINS_TEAMS);
      if (candidates.size() < teams) {
         sender.sendMessage(Text.parse(this.prefix() + "<red>Hacen falta al menos <white>" + teams + "</white> jugadores para " + teams + " capitanes (hay " + candidates.size() + ")."));
         return;
      }

      this.captains.clear();
      this.pool.clear();
      for (UUID u : this.chosen) {
         if (candidates.contains(u) && this.captains.size() < teams) {
            this.captains.add(u);
         }
      }

      List<UUID> rest = new ArrayList<>(candidates);
      rest.removeAll(this.captains);
      Collections.shuffle(rest);
      while (this.captains.size() < teams && !rest.isEmpty()) {
         this.captains.add(rest.remove(0));
      }

      Collections.shuffle(this.captains);
      this.pool.addAll(rest);
      TeamManager tm = this.plugin.teams();
      tm.clear();
      for (UUID c : this.captains) {
         tm.create(c);
      }

      this.active = true;
      this.completed = false;
      this.pickNumber = 0;
      this.starter = sender;
      StringBuilder sb = new StringBuilder("<gold><b>¡Elección de equipos por capitanes!</b></gold>\n<gray>Capitanes:</gray>");
      for (int i = 0; i < this.captains.size(); i++) {
         Team t = tm.teamOf(this.captains.get(i));
         sb.append("\n <white>").append(i + 1).append(". </white>").append(t != null ? t.miniTag() + " " : "").append("<yellow>").append(name(this.captains.get(i))).append("</yellow>");
      }

      sb.append("\n<gray>Eligen de a un jugador por turno. Quedan <white>").append(this.pool.size()).append("</white> jugadores por elegir.</gray>");
      this.broadcast(sb.toString());
      for (Player p : Bukkit.getOnlinePlayers()) {
         p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6F, 1.2F);
      }

      if (this.task != null) {
         this.task.cancel();
      }

      this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 20L, 20L);
      this.nextTurn(true);
   }

   public void cancel(CommandSender sender) {
      if (!this.active) {
         sender.sendMessage(Text.parse(this.prefix() + "<red>No hay ninguna elección de capitanes en curso."));
         return;
      }

      this.stop();
      this.broadcast("<red>Se canceló la elección de capitanes.</red>");
   }

   private void stop() {
      this.active = false;
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }

      for (Player p : Bukkit.getOnlinePlayers()) {
         if (p.getOpenInventory().getTopInventory().getHolder() instanceof PickMenu) {
            p.closeInventory();
         }
      }
   }

   /** Capitán al que le toca elegir (orden fijo 1,2,3... o en serpiente 1,2,3,3,2,1 según config). */
   public UUID current() {
      if (!this.active || this.captains.isEmpty()) {
         return null;
      }

      int n = this.captains.size();
      int round = this.pickNumber / n;
      int idx = this.pickNumber % n;
      if (this.plugin.getConfig().getBoolean("captains.snake", false) && round % 2 == 1) {
         idx = n - 1 - idx;
      }

      return this.captains.get(idx);
   }

   private void nextTurn(boolean first) {
      if (this.pool.isEmpty()) {
         this.finish();
         return;
      }

      UUID c = this.current();
      this.deadline = System.currentTimeMillis() + this.pickSeconds() * 1000L;
      Player cp = Bukkit.getPlayer(c);
      if (cp == null) {
         // capitán desconectado: se elige al azar por él
         this.randomPick(c);
         return;
      }

      cp.playSound(cp.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0F, 1.6F);
      cp.sendMessage(Text.parse(this.prefix() + "<green><b>¡Te toca elegir!</b> <gray>Tenés " + this.pickSeconds() + " segundos."));
      this.openFor(cp);
   }

   public void openFor(Player p) {
      this.lastOpen = System.currentTimeMillis();
      new PickMenu(this.plugin, p, this).open();
   }

   private void randomPick(UUID captain) {
      List<UUID> left = new ArrayList<>(this.pool);
      if (left.isEmpty()) {
         this.finish();
         return;
      }

      this.pick(captain, left.get(ThreadLocalRandom.current().nextInt(left.size())), true);
   }

   /** Un capitán elige a un jugador. Devuelve false si no es su turno o el jugador ya no está libre. */
   public boolean pick(UUID captain, UUID target, boolean random) {
      if (!this.active || !captain.equals(this.current()) || !this.pool.contains(target)) {
         return false;
      }

      Team t = this.plugin.teams().teamOf(captain);
      if (t == null) {
         t = this.plugin.teams().create(captain);
      }

      this.pool.remove(target);
      this.plugin.teams().join(t, target);
      this.pickNumber++;
      this.broadcast(t.miniTag() + " <yellow>" + name(captain) + "</yellow> <gray>" + (random ? "(al azar) " : "") + "eligió a</gray> <white><b>" + name(target)
         + "</b></white> <dark_gray>(" + this.pool.size() + " restantes)</dark_gray>");
      Player tp = Bukkit.getPlayer(target);
      if (tp != null) {
         tp.playSound(tp.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7F, 1.4F);
      }

      // fuera del evento de click: cerrar el menú del que eligió y pasar al siguiente turno
      this.deadline = Long.MAX_VALUE;
      Bukkit.getScheduler().runTask(this.plugin, () -> {
         if (!this.active) {
            return;
         }

         Player cp = Bukkit.getPlayer(captain);
         if (cp != null && cp.getOpenInventory().getTopInventory().getHolder() instanceof PickMenu) {
            cp.closeInventory();
         }

         this.nextTurn(false);
      });
      return true;
   }

   private void finish() {
      this.stop();
      this.completed = true;
      this.broadcast("<green><b>¡Equipos listos!</b> <gray>Empieza el scatter...</gray>");
      CommandSender s = this.starter != null && (!(this.starter instanceof Player p) || p.isOnline()) ? this.starter : Bukkit.getConsoleSender();
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         if (this.completed && this.plugin.game().state() == GameState.LOBBY) {
            this.plugin.game().start(s);
         }

         this.completed = false;
      }, 60L);
   }

   private void tick() {
      if (!this.active) {
         return;
      }

      if (this.plugin.game().state() != GameState.LOBBY || !"CAPTAINS".equals(this.plugin.game().settings().choice(Options.TEAM_MODE))) {
         this.stop();
         this.broadcast("<red>Se canceló la elección de capitanes (cambió el modo de equipos o empezó la partida).</red>");
         return;
      }

      UUID c = this.current();
      long left = (this.deadline - System.currentTimeMillis() + 999L) / 1000L;
      if (left <= 0L) {
         Player cp = Bukkit.getPlayer(c);
         if (cp != null) {
            cp.sendMessage(Text.parse(this.prefix() + "<red>Se terminó tu tiempo: se eligió a alguien al azar."));
         }

         this.randomPick(c);
         return;
      }

      Component bar = Text.parse("<gold>👑 Elige <yellow>" + name(c) + "</yellow> <gray>— <white>" + left + "s</white> — quedan " + this.pool.size() + "</gray>");
      for (Player p : Bukkit.getOnlinePlayers()) {
         p.sendActionBar(bar);
      }

      // si el capitán cerró el menú, se le vuelve a abrir cada 5 segundos
      Player cp = Bukkit.getPlayer(c);
      if (cp != null && !(cp.getOpenInventory().getTopInventory().getHolder() instanceof PickMenu) && System.currentTimeMillis() - this.lastOpen > 5000L) {
         this.openFor(cp);
      }
   }

   public List<UUID> pool() {
      return new ArrayList<>(this.pool);
   }

   public List<UUID> captains() {
      return new ArrayList<>(this.captains);
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      UUID u = e.getPlayer().getUniqueId();
      if (this.active && this.pool.remove(u)) {
         this.plugin.teams().remove(u);
         Bukkit.getScheduler().runTask(this.plugin, () -> {
            if (this.active && this.pool.isEmpty()) {
               this.finish();
            }
         });
      }
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      Player p = e.getPlayer();
      if (this.active && !this.captains.contains(p.getUniqueId()) && this.plugin.teams().teamOf(p.getUniqueId()) == null
         && !p.hasPermission("uhc.admin")) {
         this.pool.add(p.getUniqueId());
      }
   }

   public void status(CommandSender s) {
      StringBuilder sb = new StringBuilder(this.prefix() + "<gold>Capitanes</gold> <gray>(" + this.plugin.game().settings().integer(Options.CAPTAINS_TEAMS) + " equipos)</gray>");
      sb.append("\n<gray>Marcados por el staff: <white>");
      if (this.chosen.isEmpty()) {
         sb.append("ninguno (se eligen al azar)");
      } else {
         List<String> names = new ArrayList<>();
         this.chosen.forEach(u -> names.add(name(u)));
         sb.append(String.join(", ", names));
      }

      sb.append("</white>");
      if (this.active) {
         sb.append("\n<gray>En curso: elige <yellow>").append(name(this.current())).append("</yellow>, quedan ").append(this.pool.size());
      }

      s.sendMessage(Text.parse(sb.toString()));
   }

   // ----------------------------------------------------------------- menú

   /** Menú del capitán: cabezas de los jugadores libres, de a 45 por página. */
   public static final class PickMenu extends Menu {
      private final CaptainsDraft draft;
      private int page;

      PickMenu(UHCPlugin plugin, Player viewer, CaptainsDraft draft) {
         super(plugin, viewer, null);
         this.draft = draft;
      }

      @Override
      protected int size() {
         return 54;
      }

      @Override
      protected Component title() {
         return Text.parse("<gold>👑 Elegí un jugador");
      }

      @Override
      protected void build() {
         List<UUID> free = this.draft.pool();
         free.sort((a, b) -> name(a).compareToIgnoreCase(name(b)));
         boolean myTurn = this.viewer.getUniqueId().equals(this.draft.current());
         int pages = Math.max(1, (free.size() + 44) / 45);
         this.page = Math.max(0, Math.min(this.page, pages - 1));
         for (int i = 0; i < 45; i++) {
            int idx = this.page * 45 + i;
            if (idx >= free.size()) {
               break;
            }

            UUID u = free.get(idx);
            this.set(i, new ItemBuilder(Material.PLAYER_HEAD).skullOwner(u)
               .name(Text.parse("<yellow><b>" + name(u)))
               .lore(Text.parse(myTurn ? "<green>» Click para elegirlo" : "<gray>Esperá tu turno")).build(), e -> {
               if (!this.draft.pick(this.viewer.getUniqueId(), u, false)) {
                  this.viewer.playSound(this.viewer.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7F, 1.0F);
                  if (this.draft.active()) {
                     this.refresh();
                  }
               }
            });
         }

         Team mine = this.plugin.teams().teamOf(this.viewer.getUniqueId());
         List<Component> lore = new ArrayList<>();
         if (mine != null) {
            for (UUID m : new ArrayList<>(mine.members())) {
               lore.add(Text.parse("<gray>• <white>" + name(m)));
            }
         }

         this.set(49, new ItemBuilder(Material.GOLDEN_HELMET).name(Text.parse(mine != null ? mine.miniTag() + " <gold>Tu equipo" : "<gold>Tu equipo"))
            .lore(lore).hideAll().build(), null);
         UUID cur = this.draft.current();
         this.set(45, new ItemBuilder(Material.CLOCK).name(Text.parse(myTurn ? "<green><b>¡Te toca!</b>" : "<gray>Elige: <yellow>" + (cur != null ? name(cur) : "-")))
            .lore(Text.parse("<gray>Jugadores libres: <white>" + free.size())).build(), null);
         if (this.page > 0) {
            this.set(48, new ItemBuilder(Material.ARROW).name(Text.parse("<yellow>« Página anterior")).build(), e -> {
               this.page--;
               this.refresh();
            });
         }

         if (this.page < pages - 1) {
            this.set(50, new ItemBuilder(Material.ARROW).name(Text.parse("<yellow>Página siguiente »")).build(), e -> {
               this.page++;
               this.refresh();
            });
         }

         this.fillEmpty();
      }
   }

   /** Menú del staff: tocá la cabeza de un jugador para marcarlo (o desmarcarlo) como capitán. */
   public static final class SetupMenu extends Menu {
      private final CaptainsDraft draft;

      public SetupMenu(UHCPlugin plugin, Player viewer, Menu parent, CaptainsDraft draft) {
         super(plugin, viewer, parent);
         this.draft = draft;
      }

      @Override
      protected int size() {
         return 54;
      }

      @Override
      protected Component title() {
         return Text.parse("<gold>👑 Elegir capitanes");
      }

      @Override
      protected void build() {
         int teams = this.plugin.game().settings().integer(Options.CAPTAINS_TEAMS);
         List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
         online.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
         int i = 0;
         for (Player p : online) {
            if (i >= 45) {
               break;
            }

            boolean on = this.draft.chosen.contains(p.getUniqueId());
            this.set(i++, new ItemBuilder(Material.PLAYER_HEAD).skullOwner(p.getUniqueId())
               .name(Text.parse((on ? "<gold>👑 " : "<yellow>") + p.getName()))
               .lore(Text.parse(on ? "<green>Capitán elegido</green> <gray>— click para quitar" : "<gray>Click para hacerlo capitán"))
               .glow(on).build(), e -> {
               if (!on && this.draft.chosen.size() >= teams) {
                  this.viewer.sendMessage(Text.parse(this.draft.prefix() + "<red>Ya hay " + teams + " capitanes elegidos (uno por equipo). Quitá uno o subí la cantidad de equipos."));
                  return;
               }

               this.draft.toggleChosen(p.getUniqueId());
               this.refresh();
            });
         }

         this.set(49, new ItemBuilder(Material.GOLDEN_HELMET).name(Text.parse("<gold>Capitanes: <white>" + this.draft.chosen.size() + "/" + teams))
            .lore(Text.parse("<gray>Los que falten se eligen al azar"), Text.parse("<gray>al empezar la partida.")).hideAll().build(), null);
         this.set(50, new ItemBuilder(Material.BARRIER).name(Text.parse("<red>Quitar todos")).build(), e -> {
            this.draft.chosen.clear();
            this.refresh();
         });
         if (this.parent != null) {
            this.set(48, new ItemBuilder(Material.ARROW).name(Text.parse("<gray>« Volver")).build(), e -> this.parent.open());
         }

         this.fillEmpty();
      }
   }
}
