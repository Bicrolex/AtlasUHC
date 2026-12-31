package com.roccolanciotti.uhc.game;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.SafeLocations;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;

public final class BorderService {
   public static final int DRIVE_TICKS = 5;
   private final UHCPlugin plugin;
   private long meetupStartMillis = -1L;
   private int nextJump;
   private boolean closed;
   private boolean closedAnnounced;
   private boolean netherClosed;
   private boolean endClosed;
   private boolean shrinking;
   private long anchorMillis;
   private double anchorDiameter;
   private double anchorSpeed;
   private final java.util.Set<java.util.UUID> tpPending = new java.util.HashSet<>();
   private boolean finalMoved;
   /** Plazo para ir a la dimensión del meetup una vez que cerró el borde (ms de reloj de partida; -1 = sin plazo). */
   private long deadlineMillis = -1L;
   private long lastDeadlineSecond = Long.MIN_VALUE;

   public BorderService(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   /** Ya arrancó la segunda fase ("Continuar cerrando"). */
   private boolean keepClosingStarted;
   private double keepClosingTarget;
   private double keepClosingSpeed;

   /**
    * Velocidad del borde gradual (diámetro por segundo). Si hay "Duración del borde",
    * se calcula para que vaya del tamaño inicial al final justo en ese tiempo.
    */
   public static double gradualSpeed(GameSettings s) {
      int duration = s.integer(Options.BORDER_DURATION);
      if (duration > 0) {
         return Math.max(0.01, (double)Math.max(0, s.integer(Options.BORDER_INITIAL) - s.integer(Options.BORDER_FINAL)) / duration);
      }

      return Math.max(0.01, s.decimal(Options.BORDER_SPEED));
   }

   public void reset() {
      this.keepClosingStarted = false;
      this.meetupStartMillis = -1L;
      this.nextJump = 0;
      this.closed = false;
      this.closedAnnounced = false;
      this.netherClosed = false;
      this.endClosed = false;
      this.shrinking = false;
      this.tpPending.clear();
      this.finalMoved = false;
      this.deadlineMillis = -1L;
      this.lastDeadlineSecond = Long.MIN_VALUE;
   }

   public boolean closed() {
      return this.closed;
   }

   public boolean meetupStarted() {
      return this.meetupStartMillis >= 0L;
   }

   public boolean netherClosed() {
      return this.netherClosed;
   }

   public boolean endClosed() {
      return this.endClosed;
   }

   public double diameter() {
      World w = this.plugin.worlds().overworld();
      return w == null ? 0.0 : w.getWorldBorder().getSize();
   }

   public static List<BorderService.Jump> parseJumps(List<String> raw) {
      List<BorderService.Jump> out = new ArrayList<>();

      for (String s : raw) {
         String[] parts = s.split(":");
         if (parts.length != 2) {
            throw new IllegalArgumentException("Formato inválido de salto (se esperaba minuto:diámetro): " + s);
         }

         out.add(new BorderService.Jump(Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim())));
      }

      out.sort(Comparator.comparingInt(BorderService.Jump::minuteAfterMeetup));
      return out;
   }

   public void applyInitial(GameSettings s) {
      World over = this.plugin.worlds().overworld();
      if (over != null) {
         // Centro en la esquina de un bloque y diámetros pares: los bordes caen siempre justo
         // sobre el límite entre bloques (nunca a mitad de un bloque).
         double cx = s.integer(Options.BORDER_CENTER_X);
         double cz = s.integer(Options.BORDER_CENTER_Z);
         WorldBorder b = over.getWorldBorder();
         b.setCenter(cx, cz);
         b.setSize(blockAligned(s.integer(Options.BORDER_INITIAL)));
         b.setDamageBuffer(0.0);
         b.setWarningDistance(10);
         // Nether y End: siempre el mismo borde que el Overworld (mismo centro y tamaño)
         for (World w : this.otherDimensions()) {
            WorldBorder nb = w.getWorldBorder();
            nb.setCenter(cx, cz);
            nb.setSize(blockAligned(s.integer(Options.BORDER_INITIAL)));
            nb.setDamageBuffer(0.0);
            nb.setWarningDistance(10);
         }

         this.applyDamage(s);
      }
   }

   public void applyDamage(GameSettings s) {
      for (World w : new World[]{this.plugin.worlds().overworld(), this.plugin.worlds().nether(), this.plugin.worlds().end()}) {
         if (w != null) {
            w.getWorldBorder().setDamageAmount(s.decimal(Options.BORDER_DAMAGE));
         }
      }
   }

   /**
    * Tamaño del borde del Nether para un tamaño del overworld. Por defecto es 1/8 (como las coordenadas);
    * con "Borde inicial del Nether" configurado, se achica en la misma proporción que el overworld.
    */
   public double netherSize(double overworldDiameter) {
      return overworldDiameter;
   }

   private List<World> otherDimensions() {
      List<World> out = new ArrayList<>();
      if (this.plugin.worlds().nether() != null) {
         out.add(this.plugin.worlds().nether());
      }

      if (this.plugin.worlds().end() != null) {
         out.add(this.plugin.worlds().end());
      }

      return out;
   }

   /** Diámetro entero y par: con el centro en la esquina de un bloque, cada borde queda sobre el límite de un bloque. */
   public static double blockAligned(double diameter) {
      long d = Math.max(2L, Math.round(diameter));
      return d % 2L == 0L ? d : d + 1L;
   }

   private void setBoth(double diameter, long ticks) {
      diameter = blockAligned(diameter);
      World over = this.plugin.worlds().overworld();
      World nether = this.plugin.worlds().nether();
      if (over != null) {
         if (ticks > 0L) {
            over.getWorldBorder().changeSize(diameter, ticks);
         } else {
            over.getWorldBorder().setSize(diameter);
         }
      }

      for (World w : this.otherDimensions()) {
         if (ticks > 0L) {
            w.getWorldBorder().changeSize(diameter, ticks);
         } else {
            w.getWorldBorder().setSize(diameter);
         }
      }
   }

   public void startMeetup(GameSettings s, long nowMillis) {
      this.meetupStartMillis = nowMillis;
      this.nextJump = 0;
      String var4 = s.choice(Options.MEETUP_MODE);
      switch (var4) {
         case "JUMPS":
            this.tick(s, nowMillis);
            break;
         case "TP_CENTER":
            this.setBoth(s.integer(Options.BORDER_FINAL), 0L);
            this.closed = true;
            this.plugin.game().teleportToCenter();
            break;
         default:
            this.startGradual(s, nowMillis);
      }
   }

   private void startGradual(GameSettings s, long nowMillis) {
      double current = this.diameter();
      double target = s.integer(Options.BORDER_FINAL);
      if (current <= target) {
         this.closed = true;
      } else {
         this.anchor(nowMillis, current, gradualSpeed(s));
         this.shrinking = true;
         long seconds = Math.max(1L, Math.round((current - target) / this.anchorSpeed));
         this.setBoth(target, seconds * 20L);
         this.plugin.messages().broadcast("border.shrinking", "size", String.valueOf((int)target), "time", Text.time(seconds));
      }
   }

   private void anchor(long nowMillis, double diameter, double speed) {
      this.anchorMillis = nowMillis;
      this.anchorDiameter = diameter;
      this.anchorSpeed = Math.max(0.01, speed);
   }

   private double gradualAt(long millis, double target) {
      return Math.max(target, this.anchorDiameter - this.anchorSpeed * (millis - this.anchorMillis) / 1000.0);
   }

   public void tick(GameSettings s, long nowMillis) {
      if (this.meetupStartMillis >= 0L && !this.closed) {
         String mode = s.choice(Options.MEETUP_MODE);
         if (mode.equals("JUMPS")) {
            List<BorderService.Jump> jumps;
            for (jumps = parseJumps(s.list(Options.BORDER_JUMPS));
               this.nextJump < jumps.size() && nowMillis - this.meetupStartMillis >= jumps.get(this.nextJump).minuteAfterMeetup() * 60000L;
               this.nextJump++
            ) {
               this.applyJump(jumps.get(this.nextJump).diameter());
            }

            if (this.nextJump >= jumps.size()) {
               this.closed = true;
            }
         } else if (mode.equals("GRADUAL") && this.shrinking) {
            this.driveGradual(s, nowMillis);
         }
      }

      if (this.closed && !this.closedAnnounced) {
         this.closedAnnounced = true;
         Announcements.fire("border-closed", false);
         this.plugin.game().onBorderClosed();
         this.startKeepClosing(s);
         int secs = s.integer(Options.DIMENSION_DEADLINE);
         if (secs >= 0) {
            this.deadlineMillis = nowMillis + secs * 1000L;
            this.plugin.messages().broadcast("dimension.deadline-start", "seconds", String.valueOf(secs), "dimension", this.meetupDimensionName(s));
         }
      }

      this.checkDeadline(s, nowMillis);

      this.checkDimensions(s, nowMillis / 1000L);
      // Borde TP solo mientras el borde se está cerrando: cuando terminó de cerrar
      // (y durante "seguir cerrando") ya no teletransporta, el borde hace daño normal.
      if (s.bool(Options.BORDER_TELEPORT) && !this.closed && !this.keepClosingStarted) {
         this.teleportOutsiders();
      }
   }

   /**
    * Borde TP: los jugadores vivos que quedan fuera del borde (overworld o nether)
    * son teletransportados a un lugar seguro dentro del borde en vez de recibir daño.
    */
   private void teleportOutsiders() {
      World endWorld = this.plugin.worlds().end();
      if (endWorld != null) {
         WorldBorder eb = endWorld.getWorldBorder();
         for (Player p : new ArrayList<>(endWorld.getPlayers())) {
            if (this.plugin.game().isAlive(p.getUniqueId())
               && !SafeLocations.insideSquare(p.getLocation(), eb.getCenter().getX(), eb.getCenter().getZ(), eb.getSize() / 2.0)
               && this.tpPending.add(p.getUniqueId())) {
               this.findSpot(endWorld, 0).thenAccept(loc -> {
                  this.tpPending.remove(p.getUniqueId());
                  if (p.isOnline()) {
                     p.teleportAsync(loc, TeleportCause.PLUGIN);
                     this.plugin.messages().action(p, "border.teleported");
                  }
               });
            }
         }
      }

      for (World w : new World[]{this.plugin.worlds().overworld(), this.plugin.worlds().nether()}) {
         if (w == null) {
            continue;
         }

         WorldBorder b = w.getWorldBorder();
         double half = Math.max(1.0, b.getSize() / 2.0 - 1.5);
         double cx = b.getCenter().getX();
         double cz = b.getCenter().getZ();
         boolean nether = w.getEnvironment() == World.Environment.NETHER;

         for (Player p : new ArrayList<>(w.getPlayers())) {
            if (!this.plugin.game().isAlive(p.getUniqueId()) || SafeLocations.insideSquare(p.getLocation(), cx, cz, b.getSize() / 2.0)) {
               continue;
            }

            if (!this.tpPending.add(p.getUniqueId())) {
               continue;
            }

            CompletableFuture<Location> target = nether
               ? CompletableFuture.completedFuture(this.netherSpot(w, p.getLocation(), cx, cz, half))
               : SafeLocations.nearSafe(w, p.getLocation().getX(), p.getLocation().getZ(), cx, cz, Math.max(1.0, half - 1.5), 30);
            target.whenComplete((loc, err) -> this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
               this.tpPending.remove(p.getUniqueId());
               if (p.isOnline() && this.plugin.game().isAlive(p.getUniqueId())) {
                  Location dest = loc;
                  if (dest == null) {
                     double tx = Math.max(cx - half + 1.0, Math.min(cx + half - 1.0, p.getLocation().getX()));
                     double tz = Math.max(cz - half + 1.0, Math.min(cz + half - 1.0, p.getLocation().getZ()));
                     dest = nether
                        ? p.getLocation().clone().set(tx, p.getLocation().getY(), tz)
                        : w.getHighestBlockAt((int)Math.floor(tx), (int)Math.floor(tz)).getLocation().add(0.5, 1.0, 0.5);
                  }

                  dest.setYaw(p.getLocation().getYaw());
                  dest.setPitch(p.getLocation().getPitch());
                  p.teleportAsync(dest, TeleportCause.PLUGIN);
                  this.plugin.messages().action(p, "border.teleported");
               }
            }));
         }
      }
   }

   // ----------------------------------------------------- final en Nether / End

   // ---------------------------------------- plazo para ir a la dimensión del meetup

   /** Mundo donde se juega el meetup: el de la dimensión final o el overworld. */
   public World meetupWorld(GameSettings s) {
      World f = s.choice(Options.FINAL_DIMENSION).equals("OVERWORLD") ? null : this.finalWorld();
      return f != null ? f : this.plugin.worlds().overworld();
   }

   private String meetupDimensionName(GameSettings s) {
      World w = this.meetupWorld(s);
      String key = w == null || w.getEnvironment() == World.Environment.NORMAL ? "overworld" : (w.getEnvironment() == World.Environment.NETHER ? "nether" : "end");
      return this.plugin.messages().raw("dimension.name." + key);
   }

   private void checkDeadline(GameSettings s, long nowMillis) {
      if (this.deadlineMillis < 0L) {
         return;
      }

      World target = this.meetupWorld(s);
      if (target == null) {
         return;
      }

      long left = (this.deadlineMillis - nowMillis + 999L) / 1000L;
      boolean newSecond = left != this.lastDeadlineSecond;
      this.lastDeadlineSecond = left;
      int level = Math.max(1, Math.min(10, this.plugin.getConfig().getInt("dimension-deadline.wither-level", 3)));
      String dim = this.meetupDimensionName(s);
      for (Player p : Bukkit.getOnlinePlayers()) {
         if (!this.plugin.game().isAlive(p.getUniqueId()) || p.getWorld().equals(target) || !this.plugin.worlds().isUhcWorld(p.getWorld())) {
            continue;
         }

         if (left > 0L) {
            if (newSecond) {
               this.plugin.messages().action(p, "dimension.deadline-countdown", "seconds", String.valueOf(left), "dimension", dim);
               if (left <= 5L || left == 10L || left == 30L) {
                  try {
                     p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_HAT, 1.0F, 1.0F);
                  } catch (Throwable ignored) {
                  }
               }
            }
         } else {
            // Wither mientras no esté en la dimensión del meetup (se renueva cada tick del borde)
            p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.WITHER, 60, level - 1, false, true, true));
            if (newSecond && left % 5L == 0L) {
               this.plugin.messages().action(p, "dimension.deadline-wither", "dimension", dim);
            }
         }
      }

      if (left <= 0L && newSecond && left == 0L) {
         this.plugin.messages().broadcast("dimension.deadline-over", "dimension", dim);
      }
   }

   public boolean finalMoved() {
      return this.finalMoved;
   }

   public World finalWorld() {
      String dim = this.plugin.game().settings().choice(Options.FINAL_DIMENSION);
      switch (dim) {
         case "NETHER":
            return this.plugin.worlds().nether();
         case "END":
            return this.plugin.worlds().end();
         default:
            return null;
      }
   }

   private void checkFinalDimension(GameSettings s, long nowSeconds) {
      if (!this.finalMoved && !s.choice(Options.FINAL_DIMENSION).equals("OVERWORLD")) {
         int at = s.integer(Options.FINAL_DIMENSION_TIME);
         boolean due = at < 0 ? this.meetupStarted() : nowSeconds >= at;
         if (due) {
            this.finalMoved = true;
            World target = this.finalWorld();
            if (target == null) {
               this.plugin.messages().broadcast("dimension.final-missing");
            } else {

               this.plugin.messages().broadcast(
                  "dimension.final-moving", "dimension", this.plugin.messages().raw("value.choice." + s.choice(Options.FINAL_DIMENSION).toLowerCase())
               );

               for (Player p : new ArrayList<>(Bukkit.getOnlinePlayers())) {
                  if (this.plugin.game().isAlive(p.getUniqueId())) {
                     this.moveToFinal(p, target);
                  }
               }
            }
         }
      }
   }

   public void moveToFinal(Player p, World target) {
      this.findSpot(target, 0).thenAccept(loc -> {
         if (p.isOnline() && this.plugin.game().isAlive(p.getUniqueId())) {
            p.teleportAsync(loc, TeleportCause.PLUGIN);
            this.plugin.messages().send(p, "dimension.final-arrived");
         }
      });
   }

   /** Busca un lugar seguro en el Nether o el End, dentro de su borde. */
   private CompletableFuture<Location> findSpot(World w, int attempt) {
      WorldBorder b = w.getWorldBorder();
      boolean end = w.getEnvironment() == World.Environment.THE_END;
      double cx = end ? 0.5 : b.getCenter().getX();
      double cz = end ? 0.5 : b.getCenter().getZ();
      double half = Math.max(4.0, Math.min(b.getSize() / 2.0 - 4.0, end ? 45.0 : 100000.0));
      if (attempt >= 25) {
         return CompletableFuture.completedFuture(this.platform(w, cx, cz));
      } else {
         java.util.concurrent.ThreadLocalRandom rng = java.util.concurrent.ThreadLocalRandom.current();
         int x = (int)Math.floor(cx + rng.nextDouble(-half, half));
         int z = (int)Math.floor(cz + rng.nextDouble(-half, half));
         return w.getChunkAtAsync(x >> 4, z >> 4).thenCompose(chunk -> {
            Location found = end ? this.endColumn(w, x, z) : this.netherColumn(w, x, z);
            return found != null ? CompletableFuture.completedFuture(found) : this.findSpot(w, attempt + 1);
         });
      }
   }

   private static boolean standable(org.bukkit.block.Block floor) {
      org.bukkit.Material t = floor.getType();
      return t.isSolid() && t != org.bukkit.Material.BEDROCK && t != org.bukkit.Material.MAGMA_BLOCK && t != org.bukkit.Material.CACTUS;
   }

   private static boolean clear(org.bukkit.block.Block b) {
      return b.isPassable() && b.getType() != org.bukkit.Material.LAVA && b.getType() != org.bukkit.Material.FIRE && b.getType() != org.bukkit.Material.SOUL_FIRE;
   }

   private Location netherColumn(World w, int x, int z) {
      for (int y = 100; y >= 32; y--) {
         org.bukkit.block.Block floor = w.getBlockAt(x, y, z);
         if (standable(floor) && clear(floor.getRelative(0, 1, 0)) && clear(floor.getRelative(0, 2, 0))) {
            return new Location(w, x + 0.5, y + 1, z + 0.5);
         }
      }

      return null;
   }

   private Location endColumn(World w, int x, int z) {
      int y = w.getHighestBlockYAt(x, z);
      if (y <= w.getMinHeight() + 1) {
         return null;
      } else {
         org.bukkit.block.Block floor = w.getBlockAt(x, y, z);
         return floor.getType() == org.bukkit.Material.END_STONE && clear(floor.getRelative(0, 1, 0)) && clear(floor.getRelative(0, 2, 0))
            ? new Location(w, x + 0.5, y + 1, z + 0.5)
            : null;
      }
   }

   private Location platform(World w, double cx, double cz) {
      int x = (int)Math.floor(cx);
      int z = (int)Math.floor(cz);
      int y = w.getEnvironment() == World.Environment.THE_END ? 60 : 64;
      for (int dx = -2; dx <= 2; dx++) {
         for (int dz = -2; dz <= 2; dz++) {
            w.getBlockAt(x + dx, y - 1, z + dz).setType(org.bukkit.Material.OBSIDIAN, false);
            for (int dy = 0; dy < 3; dy++) {
               w.getBlockAt(x + dx, y + dy, z + dz).setType(org.bukkit.Material.AIR, false);
            }
         }
      }

      return new Location(w, x + 0.5, y, z + 0.5);
   }

   private Location netherSpot(World w, Location from, double cx, double cz, double half) {
      double tx = Math.max(cx - half + 1.0, Math.min(cx + half - 1.0, from.getX()));
      double tz = Math.max(cz - half + 1.0, Math.min(cz + half - 1.0, from.getZ()));
      Location base = new Location(w, Math.floor(tx) + 0.5, from.getY(), Math.floor(tz) + 0.5);
      Location safe = SafeLocations.safeAtOrNear(base, 4);
      return safe;
   }

   private void driveGradual(GameSettings s, long nowMillis) {
      double target = s.integer(Options.BORDER_FINAL);
      double speed = gradualSpeed(s);
      double current = this.diameter();
      if (current <= target + 0.05) {
         this.setBoth(target, 0L);
         this.shrinking = false;
         this.closed = true;
      } else {
         if (Math.abs(speed - this.anchorSpeed) > 1.0E-4) {
            this.anchor(nowMillis, current, speed);
            long seconds = Math.max(1L, Math.round((current - target) / this.anchorSpeed));
            this.setBoth(target, seconds * 20L);
         }
      }
   }

   private void checkDimensions(GameSettings s, long nowSeconds) {
      this.enforceClosedDimensions();
      double d = this.diameter();
      String finalDim = s.choice(Options.FINAL_DIMENSION);
      this.checkFinalDimension(s, nowSeconds);
      if (!this.netherClosed && !finalDim.equals("NETHER") && due(s.integer(Options.NETHER_CLOSE_TIME), s.integer(Options.NETHER_CLOSE_BORDER), nowSeconds, d)) {
         this.closeNether();
      }

      if (!this.endClosed && !finalDim.equals("END") && due(s.integer(Options.END_CLOSE_TIME), s.integer(Options.END_CLOSE_BORDER), nowSeconds, d)) {
         this.closeEnd();
      }
   }

   private static boolean due(int closeTime, int closeBorder, long nowSeconds, double diameter) {
      return closeTime >= 0 && nowSeconds >= closeTime || closeBorder > 0 && diameter <= closeBorder + 0.5;
   }

   private void applyJump(int diameter) {
      this.setBoth(diameter, 0L);
      this.plugin.messages().broadcast("border.jumped", "size", String.valueOf(diameter));
      World over = this.plugin.worlds().overworld();
      if (over != null) {
         WorldBorder b = over.getWorldBorder();
         double half = diameter / 2.0 - 3.0;
         double cx = b.getCenter().getX();
         double cz = b.getCenter().getZ();

         for (Player p : over.getPlayers()) {
            if (this.plugin.game().isAlive(p.getUniqueId()) && !SafeLocations.insideSquare(p.getLocation(), cx, cz, half)) {
               SafeLocations.nearSafe(over, p.getLocation().getX(), p.getLocation().getZ(), cx, cz, half, 30).thenAccept(loc -> {
                  if (loc != null && p.isOnline()) {
                     p.teleportAsync(loc, TeleportCause.PLUGIN);
                  } else if (p.isOnline()) {
                     p.teleportAsync(over.getHighestBlockAt((int)cx, (int)cz).getLocation().add(0.5, 1.0, 0.5));
                  }
               });
            }
         }
      }
   }

   public void closeNetherNow() {
      if (!this.netherClosed) {
         this.closeNether();
      }
   }

   public void closeEndNow() {
      if (!this.endClosed) {
         this.closeEnd();
      }
   }

   private void closeNether() {
      this.netherClosed = true;
      this.evacuate(this.plugin.worlds().nether());
      this.plugin.messages().broadcast("dimension.nether-closed");
      this.plugin.game().logEvent("NETHER_CLOSED");
   }

   private void closeEnd() {
      if (!this.plugin.scenarios().isEnabled("dragon-rush") || this.plugin.game().dragonDead()) {
         this.endClosed = true;
         this.evacuate(this.plugin.worlds().end());
         this.plugin.messages().broadcast("dimension.end-closed");
         this.plugin.game().logEvent("END_CLOSED");
      }
   }

   private final java.util.Set<java.util.UUID> evacuating = new java.util.HashSet<>();

   /** Lleva al Overworld (al meetup o a las coordenadas configuradas) a los vivos que estén en esa dimensión. */
   private void evacuate(World from) {
      World over = this.plugin.worlds().overworld();
      GameSettings s = this.plugin.game().settings();
      if (from == null || over == null || !s.bool(Options.DIMENSION_EVACUATE)) {
         return;
      }

      WorldBorder b = over.getWorldBorder();
      boolean coords = s.choice(Options.EVACUATE_TARGET).equals("COORDS");
      double tx = coords ? s.integer(Options.EVACUATE_X) + 0.5 : b.getCenter().getX();
      double tz = coords ? s.integer(Options.EVACUATE_Z) + 0.5 : b.getCenter().getZ();
      double half = Math.max(4.0, b.getSize() / 2.0 - 3.0);
      double cx = b.getCenter().getX();
      double cz = b.getCenter().getZ();
      // si las coordenadas quedan fuera del borde, se acercan al centro
      tx = Math.max(cx - half, Math.min(cx + half, tx));
      tz = Math.max(cz - half, Math.min(cz + half, tz));
      double radius = Math.min(half, 24.0);
      final double fx = tx;
      final double fz = tz;

      for (Player p : new ArrayList<>(from.getPlayers())) {
         if (!this.plugin.game().isAlive(p.getUniqueId()) || !this.evacuating.add(p.getUniqueId())) {
            continue;
         }

         SafeLocations.randomSafeOrPlatform(over, fx, fz, radius, 40).thenAccept(loc -> Bukkit.getScheduler().runTask(this.plugin, () -> {
            this.evacuating.remove(p.getUniqueId());
            if (p.isOnline() && p.getWorld().equals(from)) {
               Location to = loc != null ? loc : over.getHighestBlockAt((int)Math.floor(fx), (int)Math.floor(fz)).getLocation().add(0.5, 1.0, 0.5);
               p.teleportAsync(to, TeleportCause.PLUGIN);
               this.plugin.messages().send(p, "dimension.evacuated");
            }
         }));
      }
   }

   /** Lleva ya mismo al Overworld a los vivos que estén en esa dimensión (ej. al activar Sin Nether ni End). */
   public void evacuateNow(World from) {
      this.evacuate(from);
   }

   /** Cada tick del borde: si una dimensión ya cerró y alguien vivo sigue (o volvió a entrar) ahí, se lo lleva. */
   private void enforceClosedDimensions() {
      if (this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("no-dimensions")) {
         this.evacuate(this.plugin.worlds().nether());
         this.evacuate(this.plugin.worlds().end());
      }

      if (this.netherClosed) {
         this.evacuate(this.plugin.worlds().nether());
      }

      if (this.endClosed) {
         this.evacuate(this.plugin.worlds().end());
      }
   }

   /** Segunda fase: el borde sigue cerrándose hasta border-keep-closing-size en border-final-duration. */
   private void startKeepClosing(GameSettings s) {
      if (this.keepClosingStarted || !s.bool(Options.BORDER_KEEP_CLOSING)) {
         return;
      }

      this.keepClosingStarted = true;
      double target = s.integer(Options.BORDER_KEEP_CLOSING_SIZE);
      double current = this.diameter();
      if (current <= target) {
         return;
      }

      int seconds = Math.max(1, s.integer(Options.BORDER_FINAL_DURATION));
      this.keepClosingTarget = target;
      this.keepClosingSpeed = (current - target) / seconds;
      this.setBoth(target, seconds * 20L);
      this.plugin.messages().broadcast("border.shrinking", "size", String.valueOf((int)target), "time", Text.time(seconds));
   }

   public void pause() {
      if (this.shrinking || this.keepClosingStarted && this.diameter() > this.keepClosingTarget + 0.05) {
         this.setBoth(this.diameter(), 0L);
      }
   }

   public void resume(GameSettings s, long nowMillis) {
      if (!this.shrinking && this.keepClosingStarted && this.keepClosingSpeed > 0 && this.diameter() > this.keepClosingTarget + 0.05) {
         long remaining = Math.max(1L, Math.round((this.diameter() - this.keepClosingTarget) / this.keepClosingSpeed));
         this.setBoth(this.keepClosingTarget, remaining * 20L);
      }

      if (this.shrinking) {
         double current = this.diameter();
         double target = s.integer(Options.BORDER_FINAL);
         this.anchor(nowMillis, current, gradualSpeed(s));
         if (current > target) {
            long remainingSeconds = Math.max(1L, Math.round((current - target) / this.anchorSpeed));
            this.setBoth(target, remainingSeconds * 20L);
         }
      }
   }

   public record Jump(int minuteAfterMeetup, int diameter) {
   }
}
