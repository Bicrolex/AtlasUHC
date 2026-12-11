package com.roccolanciotti.uhc.game;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Options;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.HeightMap;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.World.Environment;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

public final class WorldService {
   private static final String CHUNKY_API = "org.popcraft.chunky.api.ChunkyAPI";
   public static final String NAME = "uhc_world";
   public static final String NETHER_NAME = "uhc_world_nether";
   public static final String END_NAME = "uhc_world_the_end";
   private static final String[] DEFAULT_NAMES = new String[]{"uhc_world", "uhc_world_nether", "uhc_world_the_end"};
   private final UHCPlugin plugin;
   private boolean busy;
   private boolean progressHooked;
   private int lastProgressStep = -1;
   private CommandSender pregenListener;
   private Class<?> chunkyInterface;

   public WorldService(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public boolean busy() {
      return this.busy;
   }

   public String overworldName() {
      String current = this.plugin.data().currentWorld();
      return current != null && !current.isBlank() ? current : "uhc_world";
   }

   public String netherName() {
      return this.overworldName() + "_nether";
   }

   public String endName() {
      return this.overworldName() + "_the_end";
   }

   public World overworld() {
      return Bukkit.getWorld(this.overworldName());
   }

   public World current() {
      return this.overworld();
   }

   public List<World> activeWorlds() {
      List<World> list = new ArrayList<>();
      World o = this.overworld();
      if (o != null) {
         list.add(o);
      }

      World n = this.nether();
      if (n != null) {
         list.add(n);
      }

      World e = this.end();
      if (e != null) {
         list.add(e);
      }

      return list;
   }

   public World nether() {
      return Bukkit.getWorld(this.netherName());
   }

   public World end() {
      return Bukkit.getWorld(this.endName());
   }

   public boolean isUhcWorld(World w) {
      if (w == null) {
         return false;
      } else {
         String n = w.getName();
         return n.equals(this.overworldName()) || n.equals(this.netherName()) || n.equals(this.endName());
      }
   }

   // ---- Carpetas de mundos: Paper 26.x guarda los mundos en <level>/dimensions/<namespace>/<clave> ----

   /** Todas las carpetas donde puede estar el mundo "name" (26.x y formato viejo). */
   public static List<File> worldDirs(String name) {
      List<File> out = new ArrayList<>();
      World loaded = Bukkit.getWorld(name);
      if (loaded != null) {
         try {
            out.add(loaded.getWorldPath().toFile());
         } catch (Throwable ignored) {
         }
      }

      try {
         Path level = Bukkit.getServer().getLevelDirectory();
         if (level != null) {
            File dims = level.resolve("dimensions").toFile();
            File mc = new File(dims, "minecraft/" + name.toLowerCase(Locale.ROOT));
            if (!out.contains(mc)) {
               out.add(mc);
            }

            File[] namespaces = dims.listFiles(File::isDirectory);
            if (namespaces != null) {
               for (File ns : namespaces) {
                  File f = new File(ns, name.toLowerCase(Locale.ROOT));
                  if (!out.contains(f)) {
                     out.add(f);
                  }
               }
            }
         }
      } catch (Throwable ignored) {
      }

      File legacy = new File(Bukkit.getWorldContainer(), name);
      if (!out.contains(legacy)) {
         out.add(legacy);
      }

      return out;
   }

   private static boolean looksLikeWorld(File dir) {
      return dir.isDirectory()
         && (new File(dir, "level.dat").isFile() || new File(dir, "region").isDirectory() || new File(dir, "data").isDirectory()
            || new File(dir, "DIM-1").isDirectory() || new File(dir, "DIM1").isDirectory());
   }

   /** true si el mundo existe en disco (en cualquiera de los dos formatos). */
   public static boolean worldExists(String name) {
      if (Bukkit.getWorld(name) != null) {
         return true;
      }

      for (File f : worldDirs(name)) {
         if (looksLikeWorld(f)) {
            return true;
         }
      }

      return false;
   }

   /** level.dat del mundo, o el level.dat principal del server (26.x) si el mundo no tiene uno propio. */
   private static File levelDatOf(String name) {
      for (File f : worldDirs(name)) {
         File ld = new File(f, "level.dat");
         if (ld.isFile()) {
            return ld;
         }
      }

      try {
         File main = Bukkit.getServer().getLevelDirectory().resolve("level.dat").toFile();
         if (main.isFile()) {
            return main;
         }
      } catch (Throwable ignored) {
      }

      return new File(new File(Bukkit.getWorldContainer(), name), "level.dat");
   }

   private static boolean deleteTree(Path dir, java.util.logging.Logger log) {
      if (!Files.exists(dir)) {
         return true;
      }

      try (Stream<Path> walk = Files.walk(dir)) {
         for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) {
            Files.deleteIfExists(p);
         }

         return true;
      } catch (IOException ex) {
         log.warning("No se pudo borrar " + dir + ": " + ex);
         return false;
      }
   }

   public void loadCurrent() {
      String over = this.overworldName();
      String nether = this.netherName();
      String end = this.endName();
      WorldType type = parseWorldType(this.plugin.data().currentWorldType());
      if (Bukkit.getWorld(over) == null && worldExists(over)) {
         WorldCreator wc = new WorldCreator(over).environment(Environment.NORMAL).type(type != null ? type : WorldType.NORMAL);
         this.applyFlatSettings(wc, type);
         wc.createWorld();
      }

      if (Bukkit.getWorld(nether) == null && worldExists(nether)) {
         new WorldCreator(nether).environment(Environment.NETHER).createWorld();
      }

      if (Bukkit.getWorld(end) == null && worldExists(end)) {
         new WorldCreator(end).environment(Environment.THE_END).createWorld();
      }
   }

   public static WorldType parseWorldType(String raw) {
      if (raw != null && !raw.isBlank()) {
         String var1 = raw.trim().toLowerCase(Locale.ROOT);

         return switch (var1) {
            case "normal", "default" -> WorldType.NORMAL;
            case "flat", "superflat", "superplano", "plano" -> WorldType.FLAT;
            case "amplified", "amplificado" -> WorldType.AMPLIFIED;
            default -> null;
         };
      } else {
         return WorldType.NORMAL;
      }
   }

   private void applyFlatSettings(WorldCreator creator, WorldType type) {
      if (type == WorldType.FLAT) {
         String flat = this.plugin.getConfig().getString("world.flat-generator-settings", "");
         if (flat != null && !flat.isBlank()) {
            creator.generatorSettings(flat);
         }
      }
   }

   public void create(CommandSender sender, Long seedArg, boolean sameSeedDimensions) {
      this.create(sender, seedArg, sameSeedDimensions, WorldType.NORMAL);
   }

   public void create(CommandSender sender, Long seedArg, boolean sameSeedDimensions, WorldType worldType) {
      if (this.busy) {
         this.plugin.messages().send(sender, "world.busy");
      } else if (this.plugin.game().state() != GameState.LOBBY) {
         this.plugin.messages().send(sender, "world.game-running");
      } else if (this.plugin.data().lobby() == null) {
         this.plugin.messages().send(sender, "world.need-lobby", "world", this.plugin.getConfig().getString("lobby-world", "world"));
      } else {
         WorldType effectiveType = worldType != null ? worldType : WorldType.NORMAL;
         if (effectiveType == WorldType.FLAT && !this.plugin.scenarios().isEnabled("uhc-meetup")) {
            this.plugin.messages().send(sender, "world.flat-warning");
         }

         this.busy = true;
         String prevOver = this.overworldName();
         List<String> toEvacuate = new ArrayList<>(List.of(DEFAULT_NAMES));
         if (!prevOver.equals("uhc_world")) {
            for (String custom : new String[]{prevOver, prevOver + "_nether", prevOver + "_the_end"}) {
               if (!toEvacuate.contains(custom)) {
                  toEvacuate.add(custom);
               }
            }
         }

         long seed = seedArg != null ? seedArg : ThreadLocalRandom.current().nextLong();
         this.plugin.data().setWorld("uhc_world", seed, effectiveType.name(), false);
         boolean exists = false;

         for (String n : toEvacuate) {
            World w = Bukkit.getWorld(n);
            if (w != null) {
               this.cancelChunky(n);

               for (Player p : w.getPlayers()) {
                  this.plugin.game().sendToLobby(p);
               }
            }
         }

         for (String nx : DEFAULT_NAMES) {
            exists |= worldExists(nx);
         }

         if (exists) {
            this.plugin.messages().send(sender, "world.replacing");
         }

         Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            for (String nx : DEFAULT_NAMES) {
               World wx = Bukkit.getWorld(nx);
               if (wx != null && !Bukkit.unloadWorld(wx, false)) {
                  this.fail(sender, "world.unload-failed");
                  return;
               }
            }

            Bukkit.getScheduler().runTaskLaterAsynchronously(this.plugin, () -> {
               boolean deleted = this.deleteDefaultFolders();
               Bukkit.getScheduler().runTask(this.plugin, () -> {
                  if (!deleted) {
                     this.fail(sender, "world.delete-failed");
                  } else {
                     this.generate(sender, seed, sameSeedDimensions, effectiveType);
                  }
               });
            }, 20L);
         }, 10L);
      }
   }

   public void select(CommandSender sender, String rawName) {
      if (this.busy) {
         this.plugin.messages().send(sender, "world.busy");
      } else if (this.plugin.game().state() != GameState.LOBBY) {
         this.plugin.messages().send(sender, "world.game-running");
      } else if (this.plugin.data().lobby() == null) {
         this.plugin.messages().send(sender, "world.need-lobby", "world", this.plugin.getConfig().getString("lobby-world", "world"));
      } else if (rawName == null || !rawName.matches("[a-zA-Z0-9_-]{1,64}") || rawName.endsWith("_nether") || rawName.endsWith("_the_end")) {
         this.plugin.messages().send(sender, "world.select-invalid-name");
      } else if (rawName.equalsIgnoreCase(this.plugin.data().lobbyWorldName())) {
         this.plugin.messages().send(sender, "world.select-is-lobby");
      } else {
         File levelDat = levelDatOf(rawName);
         if (!worldExists(rawName)) {
            this.plugin.messages().send(sender, "world.select-not-found", "world", rawName);
         } else if (rawName.equals(this.plugin.data().currentWorld()) && this.plugin.data().worldUsed()) {
            this.plugin.messages().send(sender, "world.select-already-used", "world", rawName);
         } else {
            GameSettings s = this.plugin.settings().current();
            boolean hasNether = worldExists(rawName + "_nether");
            boolean hasEnd = worldExists(rawName + "_the_end");
            if (s.bool(Options.NETHER) && !hasNether) {
               this.plugin.messages().send(sender, "world.select-missing-nether", "world", rawName);
            } else if (s.bool(Options.END) && !hasEnd) {
               this.plugin.messages().send(sender, "world.select-missing-end", "world", rawName);
            } else {
               int dataVersion = readDataVersion(levelDat);
               int serverDataVersion = Bukkit.getUnsafe().getDataVersion();
               if (dataVersion > serverDataVersion) {
                  this.plugin.messages().send(sender, "world.select-newer-version", "world", rawName, "version", String.valueOf(dataVersion));
               } else {
                  if (dataVersion > 0 && dataVersion < serverDataVersion) {
                     this.plugin.messages().send(sender, "world.select-older-version", "world", rawName);
                  }

                  this.busy = true;
                  this.plugin.messages().send(sender, "world.selecting", "name", rawName);
                  World over = Bukkit.getWorld(rawName);
                  if (over == null) {
                     over = new WorldCreator(rawName).environment(Environment.NORMAL).createWorld();
                  }

                  if (over == null) {
                     this.fail(sender, "world.failed-create");
                  } else {
                     this.configure(over);
                     World nether = null;
                     if (hasNether) {
                        nether = Bukkit.getWorld(rawName + "_nether");
                        if (nether == null) {
                           nether = new WorldCreator(rawName + "_nether").environment(Environment.NETHER).createWorld();
                        }

                        if (nether != null) {
                           this.configure(nether);
                        }
                     }

                     World end = null;
                     if (hasEnd) {
                        end = Bukkit.getWorld(rawName + "_the_end");
                        if (end == null) {
                           end = new WorldCreator(rawName + "_the_end").environment(Environment.THE_END).createWorld();
                        }

                        if (end != null) {
                           this.configure(end);
                        }
                     }

                     WorldType wt = over.getWorldType();
                     this.plugin.data().setWorld(rawName, over.getSeed(), wt != null ? wt.name() : "NORMAL", true);
                     this.plugin.border().applyInitial(s);
                     this.plugin.messages().send(sender, "world.stage-pregen");
                     this.startPregen(sender, over);
                  }
               }
            }
         }
      }
   }

   public List<String> selectableWorlds() {
      List<String> out = new ArrayList<>();
      String lobby = this.plugin.data().lobbyWorldName();
      List<File> roots = new ArrayList<>();
      File[] legacy = Bukkit.getWorldContainer().listFiles(File::isDirectory);
      if (legacy != null) {
         roots.addAll(List.of(legacy));
      }

      try {
         File[] namespaces = Bukkit.getServer().getLevelDirectory().resolve("dimensions").toFile().listFiles(File::isDirectory);
         if (namespaces != null) {
            for (File ns : namespaces) {
               File[] worlds = ns.listFiles(File::isDirectory);
               if (worlds != null) {
                  roots.addAll(List.of(worlds));
               }
            }
         }
      } catch (Throwable ignored) {
      }

      for (File f : roots) {
         String n = f.getName();
         if (looksLikeWorld(f)
            && !n.equalsIgnoreCase(lobby)
            && !n.equals("overworld")
            && !n.equals("the_nether")
            && !n.equals("the_end")
            && !n.endsWith("_nether")
            && !n.endsWith("_the_end")
            && n.matches("[a-zA-Z0-9_-]{1,64}")
            && !out.contains(n)) {
            out.add(n);
         }
      }

      return out;
   }

   private static int readDataVersion(File levelDat) {
      try (GZIPInputStream gis = new GZIPInputStream(new FileInputStream(levelDat))) {
         byte[] data = gis.readAllBytes();
         byte[] key = "DataVersion".getBytes(StandardCharsets.UTF_8);

         for (int i = 0; i + key.length + 6 < data.length; i++) {
            if (data[i] == 3 && data[i + 1] == 0 && data[i + 2] == key.length) {
               boolean match = true;

               for (int j = 0; j < key.length; j++) {
                  if (data[i + 3 + j] != key[j]) {
                     match = false;
                     break;
                  }
               }

               if (match) {
                  int pos = i + 3 + key.length;
                  return (data[pos] & 0xFF) << 24 | (data[pos + 1] & 0xFF) << 16 | (data[pos + 2] & 0xFF) << 8 | data[pos + 3] & 0xFF;
               }
            }
         }

         return -1;
      } catch (IOException var10) {
         return -1;
      }
   }

   private boolean deleteDefaultFolders() {
      for (String n : DEFAULT_NAMES) {
         for (File dir : worldDirs(n)) {
            String dn = dir.getName();
            if (dn.equals("overworld") || dn.equals("the_nether") || dn.equals("the_end") || dn.equalsIgnoreCase(this.plugin.data().lobbyWorldName())) {
               continue; // nunca borrar los mundos principales del server
            }

            if (!deleteTree(dir.toPath(), this.plugin.getLogger())) {
               return false;
            }
         }
      }

      return true;
   }

   private void generate(CommandSender sender, long seed, boolean sameSeedDimensions, WorldType worldType) {
      this.plugin.messages().send(sender, "world.creating", "name", "uhc_world", "seed", String.valueOf(seed), "type", worldType.name());
      WorldCreator overCreator = new WorldCreator("uhc_world").environment(Environment.NORMAL).type(worldType).seed(seed);
      this.applyFlatSettings(overCreator, worldType);
      World over = overCreator.createWorld();
      if (over == null) {
         this.fail(sender, "world.failed-create");
      } else {
         this.configure(over);
         this.plugin.messages().send(sender, "world.stage-dimensions");
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            long dimSeed = sameSeedDimensions ? seed : ThreadLocalRandom.current().nextLong();
            World nether = new WorldCreator("uhc_world_nether").environment(Environment.NETHER).seed(dimSeed).createWorld();
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
               World end = new WorldCreator("uhc_world_the_end").environment(Environment.THE_END).seed(dimSeed).createWorld();
               if (nether != null && end != null) {
                  this.configure(nether);
                  this.configure(end);
                  this.plugin.border().applyInitial(this.plugin.settings().current());
                  this.plugin.messages().send(sender, "world.stage-pregen");
                  this.startPregen(sender, over);
               } else {
                  this.fail(sender, "world.failed-create");
               }
            }, 20L);
         }, 20L);
      }
   }

   private void configure(World w) {
      w.setDifficulty(Difficulty.HARD);
      w.setAutoSave(true);
      if (w.getEnvironment() == Environment.NORMAL) {
         GameSettings s = this.plugin.settings().current();
         int cx = s.integer(Options.BORDER_CENTER_X);
         int cz = s.integer(Options.BORDER_CENTER_Z);
         int y = w.getHighestBlockYAt(cx, cz, HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1;
         w.setSpawnLocation(cx, y, cz);
      }
   }

   private void fail(CommandSender sender, String key) {
      this.busy = false;
      this.plugin.data().setWorldReady(false);
      this.plugin.messages().send(sender, key);
      this.plugin.getLogger().warning("La operación de mundo falló: " + key);
   }

   private Object chunky() {
      for (Class<?> c : Bukkit.getServicesManager().getKnownServices()) {
         if (c.getName().equals("org.popcraft.chunky.api.ChunkyAPI")) {
            this.chunkyInterface = c;
            RegisteredServiceProvider<?> rsp = Bukkit.getServicesManager().getRegistration(c);
            return rsp == null ? null : rsp.getProvider();
         }
      }

      return null;
   }

   public boolean chunkyAvailable() {
      return this.chunky() != null;
   }

   private void cancelChunky(String world) {
      Object api = this.chunky();
      if (api != null) {
         try {
            if (Boolean.TRUE.equals(this.chunkyInterface.getMethod("isRunning", String.class).invoke(api, world))) {
               this.chunkyInterface.getMethod("cancelTask", String.class).invoke(api, world);
            }
         } catch (RuntimeException | ReflectiveOperationException var4) {
         }
      }
   }

   private void startPregen(CommandSender sender, World world) {
      Object api = this.chunky();
      if (api == null) {
         this.fail(sender, "world.chunky-missing");
      } else {
         GameSettings s = this.plugin.settings().current();
         double radius = s.integer(Options.BORDER_INITIAL) / 2.0 + 16.0;
         double cx = s.integer(Options.BORDER_CENTER_X);
         double cz = s.integer(Options.BORDER_CENTER_Z);

         try {
            this.hookProgress(api);
            this.pregenListener = sender;
            this.lastProgressStep = -1;
            Method start = this.chunkyInterface
               .getMethod("startTask", String.class, String.class, double.class, double.class, double.class, double.class, String.class);
            Object ok = start.invoke(api, world.getName(), "square", cx, cz, radius, radius, "concentric");
            if (Boolean.FALSE.equals(ok)) {
               this.fail(sender, "world.chunky-refused");
               return;
            }
         } catch (RuntimeException | ReflectiveOperationException var13) {
            this.plugin.getLogger().warning("Error al llamar a Chunky: " + var13);
            this.fail(sender, "world.chunky-error");
            return;
         }

         this.waitForPregen(sender, api, world.getName());
      }
   }

   private void waitForPregen(CommandSender sender, Object api, String worldName) {
      Method isRunning;
      try {
         isRunning = this.chunkyInterface.getMethod("isRunning", String.class);
      } catch (NoSuchMethodException var6) {
         this.fail(sender, "world.chunky-error");
         return;
      }

      Bukkit.getScheduler().runTaskTimer(this.plugin, task -> {
         boolean running;
         try {
            running = Boolean.TRUE.equals(isRunning.invoke(api, worldName));
         } catch (RuntimeException | ReflectiveOperationException var8) {
            task.cancel();
            this.fail(sender, "world.chunky-error");
            return;
         }

         if (!running) {
            task.cancel();
            this.busy = false;
            this.pregenListener = null;
            this.plugin.data().setWorldReady(true);
            this.plugin.messages().send(sender, "world.ready", "name", worldName);
         }
      }, 100L, 100L);
   }

   private void hookProgress(Object api) {
      if (!this.progressHooked) {
         try {
            Method m = this.chunkyInterface.getMethod("onGenerationProgress", Consumer.class);
            Consumer<Object> listener = event -> Bukkit.getScheduler().runTask(this.plugin, () -> this.reportProgress(event));
            m.invoke(api, listener);
            this.progressHooked = true;
         } catch (RuntimeException | ReflectiveOperationException var4) {
         }
      }
   }

   private void reportProgress(Object event) {
      if (this.pregenListener != null) {
         try {
            String world = String.valueOf(event.getClass().getMethod("world").invoke(event));
            if (!world.equals(this.overworldName())) {
               return;
            }

            float progress = ((Number)event.getClass().getMethod("progress").invoke(event)).floatValue();
            int step = (int)(progress / 10.0F);
            if (step > this.lastProgressStep && step < 10) {
               this.lastProgressStep = step;
               this.plugin.messages().send(this.pregenListener, "world.progress", "percent", String.valueOf(step * 10));
            }
         } catch (RuntimeException | ReflectiveOperationException var5) {
         }
      }
   }
}
