package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.ChatPrompt;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

public final class ScenarioConfigMenu extends Menu {
   private final Scenario scenario;

   public ScenarioConfigMenu(UHCPlugin plugin, Player viewer, Menu parent, Scenario scenario) {
      super(plugin, viewer, parent);
      this.scenario = scenario;
   }

   @Override
   protected int size() {
      return 45;
   }

   @Override
   protected Component title() {
      String name = this.plugin.messages().plain("scenario." + this.scenario.id() + ".name");
      if (name == null || name.isBlank() || name.equals("scenario." + this.scenario.id() + ".name")) {
         name = this.scenario.id();
      }

      return Text.parse("<gold>Ajustes: <yellow>" + name + "</yellow></gold>");
   }

   @Override
   protected void build() {
      String id = this.scenario.id();
      switch (id) {
         case "best-pve":
            this.buildBestPve();
            break;
         case "calculator":
            this.buildCalculator();
            break;
         case "player-swap":
            this.buildPlayerSwap();
            break;
         case "sky-high":
            this.buildSkyHigh();
            break;
         case "chump-charity":
            this.buildChumpCharity();
            break;
         case "love-at-first-sight":
            this.buildLoveAtFirstSight();
            break;
         case "fallout":
            this.buildFallout();
            break;
         case "death-chest":
            this.buildTimeBomb();
            break;
         case "hasty-boys":
            this.buildHastyBoys();
            break;
         case "cutclean":
            this.buildCutClean();
            break;
         case "team-revive":
            this.buildTeamRevive();
            break;
         case "flower-power":
            this.buildFlowerPower();
            break;
         case "cobweb-limit":
            this.intItem(22, "limit", 8, 0, 1000, 1, Material.COBWEB, "Telarañas que puede poner cada jugador", " telarañas");
            break;
         case "explosive-nerf":
            this.intItem(20, "damage-percent", 0, 0, 100, 5, Material.END_CRYSTAL, "Daño de cristales, anclas, camas y carros TNT", "% del normal");
            this.intItem(24, "max-damage-hearts", 0, 0, 20, 1, Material.RED_DYE, "Daño máximo por explosión", " ❤ (0 = sin máximo)");
            break;
         case "wind-charge-limit":
            this.intItem(22, "limit", 8, 0, 1000, 1, Material.WIND_CHARGE, "Cargas de viento por jugador", " cargas");
            break;
         case "lunge-nerf":
            this.intItem(22, "cooldown-seconds", 5, 1, 120, 1, Material.CLOCK, "Enfriamiento de Lunge", " segundos");
            break;
         case "light-anvil":
            this.toggleItem(22, "unbreakable", true, Material.ANVIL, Material.DAMAGED_ANVIL, "Yunques que no se gastan",
               "Los yunques no se rompen con el uso", "Los yunques se gastan como en vanilla");
            break;
         case "damage-surge":
            this.intItem(20, "players", 3, 1, 50, 1, Material.PLAYER_HEAD, "Jugadores castigados en cada Surge", " jugadores");
            this.intItem(21, "interval-seconds", 15, 5, 600, 5, Material.CLOCK, "Cada cuántos segundos hay un Surge", " segundos");
            this.intItem(22, "delay-seconds", 60, 0, 1800, 5, Material.HOPPER, "Espera antes del primer castigo", " segundos después de empezar (0 = sin espera)");
            this.intItem(23, "damage-hearts", 3, 1, 20, 1, Material.RED_DYE, "Daño del castigo", " ❤ (3 = Instant Damage I)");
            this.toggleItem(24, "start-at-meetup", true, Material.BEACON, Material.IRON_SWORD, "Cuándo empieza",
               "Empieza con el meetup", "Empieza cuando se activa el PvP");
            this.intItem(29, "warning-seconds", 5, 0, 60, 1, Material.BELL, "Aviso antes del castigo", " segundos (0 = sin aviso)");
            this.intItem(30, "combat-grace-seconds", 5, 0, 60, 1, Material.SHIELD, "No castigar si peleó hace menos de", " segundos (0 = castigar igual)");
            this.toggleItem(32, "team-mode", true, Material.WHITE_BANNER, Material.PLAYER_HEAD, "Cómo se compara en teams",
               "Daño total del equipo", "Daño de cada jugador");
            this.doubleItem(33, "escalate-hearts", 0.5, 0.0, 5.0, 0.5, Material.BLAZE_POWDER, "Corazones que sube cada Surge", "❤");
            this.intItem(34, "max-hearts", 10, 1, 20, 1, Material.NETHERITE_SCRAP, "Castigo máximo", "❤");
            break;
         case "pvp-rewards":
            this.toggleItem(10, "sharpness.enabled", true, Material.IRON_SWORD, Material.GRAY_DYE, "Filo extra", "Activado", "Desactivado");
            this.intItem(19, "sharpness.threshold", 150, 2, 5000, 10, Material.EXPERIENCE_BOTTLE, "Daño para Filo extra", " de vida (2 = 1❤)");
            this.intItem(28, "sharpness.increase", 1, 1, 5, 1, Material.ENCHANTED_BOOK, "Niveles de Filo que suma", " nivel(es)");
            this.toggleItem(13, "criticals.enabled", true, Material.NETHER_STAR, Material.GRAY_DYE, "Golpes siempre críticos", "Activado", "Desactivado");
            this.intItem(22, "criticals.threshold", 300, 2, 5000, 10, Material.EXPERIENCE_BOTTLE, "Daño para críticos", " de vida (2 = 1❤)");
            this.toggleItem(16, "golden-apples.enabled", true, Material.GOLDEN_APPLE, Material.GRAY_DYE, "Manzanas doradas", "Activado", "Desactivado");
            this.intItem(25, "golden-apples.interval", 50, 2, 1000, 5, Material.EXPERIENCE_BOTTLE, "Cada cuánto daño se dan", " de vida (2 = 1❤)");
            this.intItem(34, "golden-apples.amount", 2, 1, 64, 1, Material.GOLDEN_APPLE, "Manzanas por cada vez", " manzanas");
            this.intItem(31, "criticals.duration-seconds", 60, 0, 600, 5, Material.CLOCK, "Duración de los críticos", " segundos (0 = toda la partida)");
            this.toggleItem(11, "protection.enabled", true, Material.IRON_CHESTPLATE, Material.GRAY_DYE, "Protección extra", "Activado", "Desactivado");
            this.intItem(20, "protection.threshold", 225, 2, 5000, 10, Material.EXPERIENCE_BOTTLE, "Progreso para Protección extra", " de vida (2 = 1❤)");
            this.toggleItem(12, "strength.enabled", true, Material.BLAZE_POWDER, Material.GRAY_DYE, "Fuerza I", "Activado", "Desactivado");
            this.intItem(21, "strength.interval", 100, 2, 5000, 10, Material.EXPERIENCE_BOTTLE, "Cada cuánto progreso hay Fuerza", " de vida (2 = 1❤)");
            this.intItem(30, "strength.seconds", 8, 1, 120, 1, Material.CLOCK, "Duración de la Fuerza", " segundos");
            this.toggleItem(14, "extra-heart.enabled", true, Material.RED_DYE, Material.GRAY_DYE, "Corazón extra", "Activado", "Desactivado");
            this.intItem(23, "extra-heart.threshold", 400, 2, 5000, 10, Material.EXPERIENCE_BOTTLE, "Progreso para el corazón extra", " de vida (2 = 1❤)");
            this.intItem(39, "kill-bonus", 20, 0, 500, 5, Material.SKELETON_SKULL, "Progreso que suma cada kill", " de vida (2 = 1❤)");
            this.intItem(41, "projectile-percent", 50, 0, 100, 10, Material.BOW, "Cuánto cuenta el daño con arco", "% del daño");
            break;
         case "bats":
            this.intItem(22, "death-chance", 5, 0, 100, 1, Material.BAT_SPAWN_EGG, "Probabilidad de morir al matar un murciélago", "%");
            break;
         case "chunk-apocalypse":
            this.intItem(22, "chance", 5, 0, 100, 1, Material.STRUCTURE_VOID, "Probabilidad de que un chunk desaparezca", "%");
            break;
         case "no-mobs":
            this.toggleItem(22, "include-animals", false, Material.COW_SPAWN_EGG, Material.ZOMBIE_SPAWN_EGG, "¿También animales?",
               "No aparece ningún mob (tampoco animales)", "Solo se bloquean los mobs hostiles");
            break;
         case "diamond-limit":
            this.intItem(20, "limit", 16, 1, 1000, 1, Material.DIAMOND, "Límite de diamantes por jugador", " diamantes");
            this.intItem(24, "kill-reward", 4, 0, 64, 1, Material.DIAMOND_SWORD, "Diamantes por kill", " diamantes (0 = sin recompensa)");
            break;
         case "no-clean":
            this.buildNoClean();
            break;
         case "vein-miner":
            this.buildVeinMiner();
            break;
         case "timber":
            this.buildTimber();
            break;
         case "blood-diamonds":
            this.buildBloodDiamonds();
            break;
         case "unscramble":
            this.buildUnscramble();
            break;
         case "webcage":
            this.buildWebcage();
            break;
         case "rewarding-longshots":
            this.buildRewardingLongshots();
            break;
         case "cupid":
            this.buildCupid();
            break;
         case "backpacks":
            this.buildBackpacks();
            break;
         case "anonymous":
            this.buildAnonymous();
            break;
         case "gapple-roulette":
            this.buildGappleRoulette();
            break;
         case "gone-fishing":
            this.buildGoneFishing();
            break;
         case "barebones":
            this.buildBareBones();
            break;
         case "encyclopedia":
            this.buildEncyclopedia();
            break;
         case "armored-mobs":
         case "armored-mobs-plus":
            this.buildArmoredMobs();
            break;
         case "bleeding-sweets":
            this.buildBleedingSweets();
            break;
         default:
            this.buildDefault();
      }

      this.set(40, new ItemBuilder(Material.BARRIER).name(this.plugin.messages().item("menu.back")).build(), e -> {
         if (this.parent != null) {
            this.parent.open();
         } else {
            this.viewer.closeInventory();
         }
      });
      this.fillEmpty();
   }

   private void buildBestPve() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.best-pve");
      int intervalSec = cfg != null ? cfg.getInt("interval-seconds", 600) : 600;
      int heartsGained = cfg != null ? cfg.getInt("hearts-gained", 1) : 1;
      int maxHearts = cfg != null ? cfg.getInt("max-hearts", 20) : 20;
      this.set(
         20,
         new ItemBuilder(Material.CLOCK)
            .name(Text.parse("<yellow>Intervalo de Recompensa</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>" + intervalSec / 60 + "m " + intervalSec % 60 + "s</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +1m</green>"),
               Text.parse("<red>Clic Derecho: -1m</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -60 : 60;
            int next = Math.max(30, intervalSec + delta);
            this.scenario.setSetting("interval-seconds", next);
            this.scenario.setSetting("interval", next / 60 + "m");
            this.playClickSound();
            this.refresh();
         }
      );
      this.set(
         22,
         new ItemBuilder(Material.GOLDEN_APPLE)
            .name(Text.parse("<yellow>Corazones Sumados</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>+" + heartsGained + "♥</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +1♥</green>"),
               Text.parse("<red>Clic Derecho: -1♥</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -1 : 1;
            int next = Math.max(1, Math.min(10, heartsGained + delta));
            this.scenario.setSetting("hearts-gained", next);
            this.scenario.setSetting("hearts-per-tick", next);
            this.playClickSound();
            this.refresh();
         }
      );
      this.set(
         24,
         new ItemBuilder(Material.ENCHANTED_GOLDEN_APPLE)
            .name(Text.parse("<yellow>Tope Máximo de Corazones</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>" + maxHearts + "♥ (" + maxHearts * 2 + " HP)</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +2♥</green>"),
               Text.parse("<red>Clic Derecho: -2♥</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -2 : 2;
            int next = Math.max(10, Math.min(50, maxHearts + delta));
            this.scenario.setSetting("max-hearts", next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildCalculator() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.calculator");
      int intervalSec = cfg != null ? (cfg.contains("interval-seconds") ? cfg.getInt("interval-seconds") : 300) : 300;
      int answerSec = cfg != null ? (cfg.contains("timeout-seconds") ? cfg.getInt("timeout-seconds") : cfg.getInt("answer-seconds", 45)) : 45;
      this.set(
         21,
         new ItemBuilder(Material.REPEATER)
            .name(Text.parse("<yellow>Intervalo entre Cálculos</yellow>"))
            .lore(
               Text.parse(
                  "<gray>Valor actual: <white>" + (intervalSec >= 60 ? intervalSec / 60 + "m (" + intervalSec + "s)" : intervalSec + "s") + "</white></gray>"
               ),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +30s</green>"),
               Text.parse("<red>Clic Derecho: -30s</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -30 : 30;
            int next = Math.max(30, intervalSec + delta);
            this.scenario.setSetting("interval-seconds", next);
            this.playClickSound();
            this.refresh();
         }
      );
      this.set(
         23,
         new ItemBuilder(Material.COMPARATOR)
            .name(Text.parse("<yellow>Tiempo para Responder</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>" + answerSec + "s</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +5s</green>"),
               Text.parse("<red>Clic Derecho: -5s</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -5 : 5;
            int next = Math.max(5, Math.min(120, answerSec + delta));
            this.scenario.setSetting("timeout-seconds", next);
            this.scenario.setSetting("answer-seconds", next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildPlayerSwap() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.player-swap");
      int intervalSec = cfg != null ? cfg.getInt("interval-seconds", 300) : 300;
      this.set(
         22,
         new ItemBuilder(Material.ENDER_PEARL)
            .name(Text.parse("<yellow>Intervalo de Intercambio</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>" + intervalSec / 60 + "m (" + intervalSec + "s)</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +1m</green>"),
               Text.parse("<red>Clic Derecho: -1m</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -60 : 60;
            int next = Math.max(60, intervalSec + delta);
            this.scenario.setSetting("interval-seconds", next);
            this.scenario.setSetting("interval", next / 60 + "m");
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildSkyHigh() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.sky-high");
      int height = cfg != null ? (cfg.contains("min-y") ? cfg.getInt("min-y") : cfg.getInt("height", 100)) : 100;
      int intervalSec = cfg != null ? cfg.getInt("interval-seconds", 30) : 30;
      this.set(
         21,
         new ItemBuilder(Material.SCAFFOLDING)
            .name(Text.parse("<yellow>Altura Y Mínima</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>Y = " + height + "</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +10 bloques</green>"),
               Text.parse("<red>Clic Derecho: -10 bloques</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -10 : 10;
            int next = Math.max(50, Math.min(250, height + delta));
            this.scenario.setSetting("min-y", next);
            this.scenario.setSetting("height", next);
            this.playClickSound();
            this.refresh();
         }
      );
      this.set(
         23,
         new ItemBuilder(Material.CLOCK)
            .name(Text.parse("<yellow>Frecuencia de Daño</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>Cada " + intervalSec + "s</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +5s</green>"),
               Text.parse("<red>Clic Derecho: -5s</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -5 : 5;
            int next = Math.max(10, intervalSec + delta);
            this.scenario.setSetting("interval-seconds", next);
            this.playClickSound();
            this.refresh();
         }
      );
      double dmg = cfg != null ? cfg.getDouble("damage", 1.0) : 1.0;
      this.set(
         22,
         new ItemBuilder(Material.IRON_SWORD)
            .name(Text.parse("<yellow>Daño por estar abajo</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>" + (dmg / 2.0) + " corazones</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +½ corazón</green>"),
               Text.parse("<red>Clic Derecho: -½ corazón</red>")
            )
            .build(),
         e -> {
            double next = Math.max(1.0, Math.min(40.0, dmg + (e.isRightClick() ? -1.0 : 1.0)));
            this.scenario.setSetting("damage", next);
            this.playClickSound();
            this.refresh();
         }
      );
      int jump = cfg != null ? cfg.getInt("jump-boost", 2) : 2;
      int jumpMin = cfg != null ? cfg.getInt("jump-boost-minutes", 0) : 0;
      this.set(
         31,
         new ItemBuilder(Material.CLOCK)
            .name(Text.parse("<yellow>Duración del Jump Boost</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>" + (jumpMin <= 0 ? "Toda la partida" : "Los primeros " + jumpMin + " minutos") + "</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +5 minutos</green>"),
               Text.parse("<red>Clic Derecho: -5 minutos</red>"),
               Text.parse("<gray>(0 = toda la partida)</gray>")
            )
            .build(),
         e -> {
            int next = Math.max(0, Math.min(180, jumpMin + (e.isRightClick() ? -5 : 5)));
            this.scenario.setSetting("jump-boost-minutes", next);
            this.playClickSound();
            this.refresh();
         }
      );
      boolean dirt = cfg == null || cfg.getBoolean("infinite-dirt", true);
      this.set(
         30,
         new ItemBuilder(Material.RABBIT_FOOT)
            .name(Text.parse("<yellow>Jump Boost</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>" + (jump <= 0 ? "Sin Jump Boost" : "Nivel " + jump) + "</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +1</green>"),
               Text.parse("<red>Clic Derecho: -1</red>")
            )
            .build(),
         e -> {
            int next = Math.max(0, Math.min(10, jump + (e.isRightClick() ? -1 : 1)));
            this.scenario.setSetting("jump-boost", next);
            this.playClickSound();
            this.refresh();
         }
      );
      this.set(
         32,
         new ItemBuilder(Material.DIRT)
            .name(Text.parse("<yellow>Tierra Infinita</yellow>"))
            .lore(
               Text.parse("<gray>Actual: " + (dirt ? "<green>Activada</green>" : "<red>Desactivada</red>") + "</gray>"),
               Text.parse("<gray>Un stack de tierra que vuelve a 64 al poner.</gray>"),
               Component.empty(),
               Text.parse("<yellow>Clic: Alternar</yellow>")
            )
            .build(),
         e -> {
            this.scenario.setSetting("infinite-dirt", !dirt);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildChumpCharity() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.chump-charity");
      int intervalSec = cfg != null ? cfg.getInt("interval-seconds", 600) : 600;
      int healHearts = cfg != null ? (cfg.contains("heal-hearts") ? cfg.getInt("heal-hearts") : (int)(cfg.getDouble("heal-amount", 4.0) / 2.0)) : 2;
      this.set(
         21,
         new ItemBuilder(Material.HEART_OF_THE_SEA)
            .name(Text.parse("<yellow>Intervalo de Curación</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>" + intervalSec / 60 + "m</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +1m</green>"),
               Text.parse("<red>Clic Derecho: -1m</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -60 : 60;
            int next = Math.max(60, intervalSec + delta);
            this.scenario.setSetting("interval-seconds", next);
            this.playClickSound();
            this.refresh();
         }
      );
      this.set(
         23,
         new ItemBuilder(Material.GLISTERING_MELON_SLICE)
            .name(Text.parse("<yellow>Cantidad de Curación</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>+" + healHearts + "♥ (" + healHearts * 2 + " HP)</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +1♥</green>"),
               Text.parse("<red>Clic Derecho: -1♥</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -1 : 1;
            int next = Math.max(1, Math.min(10, healHearts + delta));
            this.scenario.setSetting("heal-hearts", next);
            this.scenario.setSetting("heal-amount", (double)(next * 2));
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildLoveAtFirstSight() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.love-at-first-sight");
      int maxTeamSize = cfg != null && cfg.contains("max-team-size") ? cfg.getInt("max-team-size") : this.plugin.game().settings().integer(Options.TEAM_SIZE);
      this.set(
         22,
         new ItemBuilder(Material.RED_DYE)
            .name(Text.parse("<yellow>Tamaño Máximo de Equipo</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>" + maxTeamSize + " integrantes</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +1 integrante</green>"),
               Text.parse("<red>Clic Derecho: -1 integrante</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -1 : 1;
            int next = Math.max(2, Math.min(10, maxTeamSize + delta));
            this.scenario.setSetting("max-team-size", next);
            this.playClickSound();
            this.refresh();
         }
      );
      this.toggleItem(20, "glow", true, Material.GLOWSTONE_DUST, Material.GUNPOWDER, "Brillo al estar cerca",
         "Brillan los que pueden emparejarse y están cerca", "Sin brillo");
      this.intItem(24, "glow-radius", 30, 5, 500, 5, Material.SPYGLASS, "Distancia para brillar", " bloques");
      this.toggleItem(31, "show-distance", true, Material.COMPASS, Material.BARRIER, "Contador de distancia",
         "Se muestra a cuántos bloques está tu posible pareja", "Sin contador");
   }

   private void buildFallout() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.fallout");
      int startMin = cfg != null ? cfg.getInt("start-delay-minutes", 15) : 15;
      int dangerY = cfg != null ? cfg.getInt("danger-y", 60) : 60;
      int intervalSec = cfg != null ? cfg.getInt("damage-interval-seconds", 30) : 30;
      this.set(
         20,
         new ItemBuilder(Material.CLOCK)
            .name(Text.parse("<yellow>Demora de Inicio</yellow>"))
            .lore(
               Text.parse("<gray>Comienza tras: <white>" + startMin + " minutos</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +1m</green>"),
               Text.parse("<red>Clic Derecho: -1m</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -1 : 1;
            int next = Math.max(1, startMin + delta);
            this.scenario.setSetting("start-delay-minutes", next);
            this.playClickSound();
            this.refresh();
         }
      );
      this.set(
         22,
         new ItemBuilder(Material.FIRE_CHARGE)
            .name(Text.parse("<yellow>Altura de Radiación</yellow>"))
            .lore(
               Text.parse("<gray>Radiación si: <white>Y > " + dangerY + "</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +5 bloques</green>"),
               Text.parse("<red>Clic Derecho: -5 bloques</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -5 : 5;
            int next = Math.max(30, Math.min(150, dangerY + delta));
            this.scenario.setSetting("danger-y", next);
            this.playClickSound();
            this.refresh();
         }
      );
      this.set(
         24,
         new ItemBuilder(Material.WITHER_ROSE)
            .name(Text.parse("<yellow>Frecuencia de Daño</yellow>"))
            .lore(
               Text.parse("<gray>Daño cada: <white>" + intervalSec + "s</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +5s</green>"),
               Text.parse("<red>Clic Derecho: -5s</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -5 : 5;
            int next = Math.max(5, intervalSec + delta);
            this.scenario.setSetting("damage-interval-seconds", next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildTimeBomb() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.death-chest");
      int seconds = cfg != null ? cfg.getInt("seconds", 30) : 30;
      double power = cfg != null ? cfg.getDouble("power", 4.0) : 4.0;
      boolean explode = cfg != null && cfg.getBoolean("explode", false);
      this.set(
         13,
         new ItemBuilder(explode ? Material.TNT : Material.CHEST)
            .name(Text.parse("<yellow>¿El cofre explota? (TimeBomb)</yellow>"))
            .lore(
               Text.parse("<gray>Estado: " + (explode ? "<red>SÍ, explota a los " + seconds + "s</red>" : "<green>NO, es un cofre normal</green>") + "</gray>"),
               Component.empty(),
               Text.parse("<gray>Con esto activado el Death Chest funciona"),
               Text.parse("<gray>como el viejo TimeBomb."),
               Component.empty(),
               Text.parse("<yellow>Clic: Alternar</yellow>")
            )
            .build(),
         e -> {
            this.scenario.setSetting("explode", !explode);
            this.playClickSound();
            this.refresh();
         }
      );
      this.toggleItem(11, "gold-base", true, Material.GOLD_BLOCK, Material.DIRT, "Bloque de oro debajo", "SÍ, la tumba tiene oro abajo", "NO");
      if (!explode) {
         return;
      }

      this.set(
         21,
         new ItemBuilder(Material.CLOCK)
            .name(Text.parse("<yellow>Tiempo de Detonación</yellow>"))
            .lore(
               Text.parse("<gray>Explosión tras: <white>" + seconds + " segundos</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +5s</green>"),
               Text.parse("<red>Clic Derecho: -5s</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -5 : 5;
            int next = Math.max(5, Math.min(120, seconds + delta));
            this.scenario.setSetting("seconds", next);
            this.playClickSound();
            this.refresh();
         }
      );
      this.set(
         23,
         new ItemBuilder(Material.TNT)
            .name(Text.parse("<yellow>Potencia de Explosión</yellow>"))
            .lore(
               Text.parse("<gray>Potencia: <white>" + String.format("%.1f", power) + " (TNT = 4.0)</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +0.5</green>"),
               Text.parse("<red>Clic Derecho: -0.5</red>")
            )
            .build(),
         e -> {
            double delta = e.isRightClick() ? -0.5 : 0.5;
            double next = Math.max(1.0, Math.min(10.0, power + delta));
            this.scenario.setSetting("power", next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildNoClean() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.no-clean");
      int seconds = cfg != null ? cfg.getInt("seconds", 30) : 30;
      this.set(
         22,
         new ItemBuilder(Material.SHIELD)
            .name(Text.parse("<yellow>Tiempo de Invulnerabilidad</yellow>"))
            .hideAll()
            .lore(
               Text.parse("<gray>Protección tras kill: <white>" + seconds + " segundos</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +5s</green>"),
               Text.parse("<red>Clic Derecho: -5s</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -5 : 5;
            int next = Math.max(5, Math.min(120, seconds + delta));
            this.scenario.setSetting("seconds", next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildVeinMiner() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.vein-miner");
      int maxBlocks = cfg != null ? cfg.getInt("max-blocks", 64) : 64;
      this.set(
         22,
         new ItemBuilder(Material.DIAMOND_PICKAXE)
            .name(Text.parse("<yellow>Límite de Bloques por Veta</yellow>"))
            .hideAll()
            .lore(
               Text.parse("<gray>Extracción máxima: <white>" + maxBlocks + " bloques</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +16 bloques</green>"),
               Text.parse("<red>Clic Derecho: -16 bloques</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -16 : 16;
            int next = Math.max(8, Math.min(256, maxBlocks + delta));
            this.scenario.setSetting("max-blocks", next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildTimber() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.timber");
      int maxBlocks = cfg != null ? cfg.getInt("max-blocks", 256) : 256;
      boolean breakLeaves = cfg == null || cfg.getBoolean("break-leaves", true);
      this.set(
         23,
         new ItemBuilder(breakLeaves ? Material.OAK_LEAVES : Material.DEAD_BUSH)
            .name(Text.parse("<yellow>Romper Hojas del Árbol</yellow>"))
            .lore(
               Text.parse("<gray>Estado: " + (breakLeaves ? "<green>ACTIVADO</green>" : "<red>DESACTIVADO</red>") + "</gray>"),
               Component.empty(),
               Text.parse("<gray>Al talar, también se rompen las hojas</gray>"),
               Text.parse("<gray>naturales del árbol (respeta el apple-rate).</gray>"),
               Component.empty(),
               Text.parse("<yellow>Clic: Alternar</yellow>")
            )
            .build(),
         e -> {
            this.scenario.setSetting("break-leaves", !breakLeaves);
            this.playClickSound();
            this.refresh();
         }
      );
      this.set(
         21,
         new ItemBuilder(Material.IRON_AXE)
            .name(Text.parse("<yellow>Límite de Troncos por Árbol</yellow>"))
            .hideAll()
            .lore(
               Text.parse("<gray>Tala máxima: <white>" + maxBlocks + " troncos</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +32 troncos</green>"),
               Text.parse("<red>Clic Derecho: -32 troncos</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -32 : 32;
            int next = Math.max(16, Math.min(512, maxBlocks + delta));
            this.scenario.setSetting("max-blocks", next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildBloodDiamonds() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.blood-diamonds");
      double dmg = cfg != null ? cfg.getDouble("damage", 2.0) : 2.0;
      this.set(
         22,
         new ItemBuilder(Material.DIAMOND)
            .name(Text.parse("<yellow>Daño por Diamante Minado</yellow>"))
            .lore(
               Text.parse("<gray>Daño directo: <white>" + String.format("%.1f", dmg / 2.0) + "♥ (" + String.format("%.1f", dmg) + " HP)</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +0.5♥ (+1 HP)</green>"),
               Text.parse("<red>Clic Derecho: -0.5♥ (-1 HP)</red>")
            )
            .build(),
         e -> {
            double delta = e.isRightClick() ? -1.0 : 1.0;
            double next = Math.max(0.5, Math.min(10.0, dmg + delta));
            this.scenario.setSetting("damage", next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildUnscramble() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.unscramble");
      int intervalSec = cfg != null ? cfg.getInt("interval-seconds", 300) : 300;
      this.set(
         22,
         new ItemBuilder(Material.WRITABLE_BOOK)
            .name(Text.parse("<yellow>Intervalo entre Palabras</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>" + intervalSec / 60 + "m (" + intervalSec + "s)</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +1m</green>"),
               Text.parse("<red>Clic Derecho: -1m</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -60 : 60;
            int next = Math.max(60, Math.min(1800, intervalSec + delta));
            this.scenario.setSetting("interval-seconds", next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildWebcage() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.webcage");
      int radius = cfg != null ? cfg.getInt("radius", 3) : 3;
      this.set(
         22,
         new ItemBuilder(Material.COBWEB)
            .name(Text.parse("<yellow>Radio de la Jaula de Telaraña</yellow>"))
            .lore(
               Text.parse("<gray>Radio esférico: <white>" + radius + " bloques</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +1 bloque</green>"),
               Text.parse("<red>Clic Derecho: -1 bloque</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -1 : 1;
            int next = Math.max(1, Math.min(7, radius + delta));
            this.scenario.setSetting("radius", next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildRewardingLongshots() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.rewarding-longshots");
      double minDistance = cfg != null ? cfg.getDouble("min-distance", 30.0) : 30.0;
      double chance = cfg != null ? cfg.getDouble("reward-chance-percent", 50.0) : 50.0;
      this.set(
         22,
         new ItemBuilder(Material.RABBIT_FOOT)
            .name(Text.parse("<yellow>Probabilidad de Recompensa</yellow>"))
            .lore(
               Text.parse("<gray>Cada tiro largo tiene <white>" + (int)Math.round(chance) + "%</white> de dar premio.</gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +5%</green>"),
               Text.parse("<red>Clic Derecho: -5%</red>")
            )
            .build(),
         e -> {
            double next = Math.max(0.0, Math.min(100.0, chance + (e.isRightClick() ? -5.0 : 5.0)));
            this.scenario.setSetting("reward-chance-percent", next);
            this.playClickSound();
            this.refresh();
         }
      );
      this.set(
         24,
         this.rewardsButton(Material.CHEST, "Recompensas (una al azar por peso)"),
         e -> new RewardListMenu(
               this.plugin, this.viewer, this, this.scenario, "rewards",
               com.roccolanciotti.uhc.scenario.impl.RewardingLongshots.DEFAULT_REWARDS, true, "Recompensas: Longshots"
            )
            .open()
      );
      this.set(
         20,
         new ItemBuilder(Material.TARGET)
            .name(Text.parse("<yellow>Distancia Mínima para Recompensa</yellow>"))
            .lore(
               Text.parse("<gray>Distancia mínima: <white>" + (int)minDistance + " bloques</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +5 bloques</green>"),
               Text.parse("<red>Clic Derecho: -5 bloques</red>")
            )
            .build(),
         e -> {
            double delta = e.isRightClick() ? -5.0 : 5.0;
            double next = Math.max(10.0, Math.min(100.0, minDistance + delta));
            this.scenario.setSetting("min-distance", next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildCupid() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.cupid");
      double healPercent = cfg != null ? cfg.getDouble("heal-percent", 0.01) : 0.01;
      int pct = (int)Math.round(healPercent * 100.0);
      this.set(
         22,
         new ItemBuilder(Material.BOW)
            .name(Text.parse("<yellow>Porcentaje de Curación por Flechazo</yellow>"))
            .hideAll()
            .lore(
               Text.parse("<gray>Curación por impacto: <white>" + pct + "% de salud máxima</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +1%</green>"),
               Text.parse("<red>Clic Derecho: -1%</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -1 : 1;
            int next = Math.max(1, Math.min(20, pct + delta));
            this.scenario.setSetting("heal-percent", next / 100.0);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildBackpacks() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.backpacks");
      int raw = cfg != null ? cfg.getInt("size", 27) : 27;
      int rows = Math.max(1, Math.min(6, (raw + 8) / 9));
      this.set(
         22,
         new ItemBuilder(Material.CHEST_MINECART)
            .name(Text.parse("<yellow>Tamaño de la Mochila (Filas)</yellow>"))
            .lore(
               Text.parse("<gray>Capacidad actual: <white>" + rows + " filas (" + rows * 9 + " slots)</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +1 fila</green>"),
               Text.parse("<red>Clic Derecho: -1 fila</red>")
            )
            .build(),
         e -> {
            int delta = e.isRightClick() ? -1 : 1;
            int next = Math.max(1, Math.min(6, rows + delta));
            this.scenario.setSetting("size", next * 9);
            this.scenario.setSetting("rows", next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildAnonymous() {
      ConfigurationSection cfg = this.plugin.scenarios().file().getConfigurationSection("settings.anonymous");
      boolean hideTeammates = cfg != null && cfg.getBoolean("hide-teammates", false);
      String disguiseName = cfg != null ? cfg.getString("disguise-name", "???") : "???";
      String disguiseSkin = cfg != null ? cfg.getString("disguise-skin", "Steve") : "Steve";
      this.set(
         20,
         new ItemBuilder(Material.PLAYER_HEAD)
            .name(Text.parse("<yellow>Skin de Disfraz (SkinsRestorer)</yellow>"))
            .lore(
               Text.parse("<gray>Skin actual: <gold>" + disguiseSkin + "</gold></gray>"),
               Component.empty(),
               Text.parse("<gray>Nick del jugador cuya skin tendrán</gray>"),
               Text.parse("<gray>todos los participantes al jugar.</gray>"),
               Component.empty(),
               Text.parse("<yellow>Clic Izquierdo: Escribir nuevo nick en chat</yellow>"),
               Text.parse("<blue>Clic Derecho: Alternar presets (Steve/Alex/Herobrine/MHF)</blue>")
            )
            .build(),
         e -> {
            if (e.isRightClick()) {
               String s0$ = disguiseSkin.toLowerCase();

               String nextSkin = switch (s0$) {
                  case "steve" -> "Alex";
                  case "alex" -> "Herobrine";
                  case "herobrine" -> "MHF_Question";
                  default -> "Steve";
               };
               this.scenario.setSetting("disguise-skin", nextSkin);
               if (this.scenario.enabled()) {
                  this.plugin.scenarios().anonymous().disguiseAllLiving();
               }

               this.playClickSound();
               this.refresh();
            } else {
               this.viewer.closeInventory();
               this.viewer
                  .sendMessage(Text.parse("<yellow>Escribe en el chat el <gold>nick de la skin</gold> para todos los jugadores (o 'cancelar'):</yellow>"));
               ChatPrompt.ask(this.viewer, input -> {
                  if (!input.equalsIgnoreCase("cancelar")) {
                     this.scenario.setSetting("disguise-skin", input.trim());
                     if (this.scenario.enabled()) {
                        this.plugin.scenarios().anonymous().disguiseAllLiving();
                     }

                     this.viewer.sendMessage(Text.parse("<green>Skin de Anonymous actualizada a: <gold>" + input.trim() + "</gold></green>"));
                  }

                  Bukkit.getScheduler().runTask(this.plugin, this::open);
               });
            }
         }
      );
      this.set(
         22,
         new ItemBuilder(Material.NAME_TAG)
            .name(Text.parse("<yellow>Nombre Visible de Disfraz</yellow>"))
            .lore(
               Text.parse("<gray>Nombre actual: <gold>" + disguiseName + "</gold></gray>"),
               Component.empty(),
               Text.parse("<gray>Nombre ficticio que verán los rivales.</gray>"),
               Component.empty(),
               Text.parse("<yellow>Clic: Escribir nuevo nombre en el chat</yellow>")
            )
            .build(),
         e -> {
            this.viewer.closeInventory();
            this.viewer.sendMessage(Text.parse("<yellow>Escribe en el chat el nuevo <gold>nombre de disfraz</gold> (ej: '???', 'Jugador', 'Anon'):</yellow>"));
            ChatPrompt.ask(this.viewer, input -> {
               if (!input.equalsIgnoreCase("cancelar")) {
                  this.scenario.setSetting("disguise-name", input.trim());
                  this.viewer.sendMessage(Text.parse("<green>Nombre de Anonymous cambiado a: <gold>" + input.trim() + "</gold></green>"));
               }

               Bukkit.getScheduler().runTask(this.plugin, this::open);
            });
         }
      );
      this.set(
         24,
         new ItemBuilder(hideTeammates ? Material.ENDER_EYE : Material.ENDER_PEARL)
            .name(Text.parse("<yellow>Ocultar Compañeros de Equipo</yellow>"))
            .lore(
               Text.parse(
                  "<gray>Estado actual: " + (hideTeammates ? "<red>OCULTOS (Verdadera anomia)</red>" : "<green>VISIBLES (Solo rivales ocultos)</green>")
               ),
               Component.empty(),
               Text.parse("<gray>Si está activado, tampoco sabrás quién es tu compañero.</gray>"),
               Component.empty(),
               Text.parse("<yellow>Clic: Alternar Sí/No</yellow>")
            )
            .build(),
         e -> {
            boolean next = !hideTeammates;
            this.scenario.setSetting("hide-teammates", next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private org.bukkit.inventory.ItemStack rewardsButton(Material icon, String label) {
      return new ItemBuilder(icon)
         .name(Text.parse("<yellow>" + label + "</yellow>"))
         .lore(
            Text.parse("<gray>Abrí el editor y poné los ítems</gray>"),
            Text.parse("<gray>que se van a entregar.</gray>"),
            Component.empty(),
            Text.parse("<yellow>Clic: Editar recompensas</yellow>")
         )
         .build();
   }

   private ConfigurationSection cfg() {
      return this.plugin.scenarios().file().getConfigurationSection("settings." + this.scenario.id());
   }

   private void buildGappleRoulette() {
      ConfigurationSection cfg = this.cfg();
      String mode = cfg != null ? cfg.getString("mode", "ALL").toUpperCase(java.util.Locale.ROOT) : "ALL";
      String label = switch (mode) {
         case "POSITIVE" -> "<green>Solo positivos</green>";
         case "NEGATIVE" -> "<red>Solo negativos</red>";
         default -> "<gold>Todos (positivos y negativos)</gold>";
      };
      this.set(
         22,
         new ItemBuilder(Material.BREWING_STAND)
            .name(Text.parse("<yellow>Tipo de Efectos</yellow>"))
            .lore(
               Text.parse("<gray>Modo actual: " + label + "</gray>"),
               Component.empty(),
               Text.parse("<gray>Positivos: velocidad, fuerza, regeneración...</gray>"),
               Text.parse("<gray>Negativos: lentitud, veneno, ceguera...</gray>"),
               Component.empty(),
               Text.parse("<yellow>Clic: Cambiar modo</yellow>")
            )
            .build(),
         e -> {
            String next = switch (mode) {
               case "ALL" -> "POSITIVE";
               case "POSITIVE" -> "NEGATIVE";
               default -> "ALL";
            };
            this.scenario.setSetting("mode", next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildGoneFishing() {
      ConfigurationSection cfg = this.cfg();
      double chance = cfg != null ? cfg.getDouble("book-chance-percent", 40.0) : 40.0;
      boolean maxLevel = cfg != null && cfg.getBoolean("max-level", false);
      this.set(
         21,
         new ItemBuilder(Material.ENCHANTED_BOOK)
            .name(Text.parse("<yellow>Probabilidad de Libro Encantado</yellow>"))
            .lore(
               Text.parse("<gray>Cada pesca tiene <white>" + (int)Math.round(chance) + "%</white> de ser un libro.</gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +5%</green>"),
               Text.parse("<red>Clic Derecho: -5%</red>")
            )
            .build(),
         e -> {
            double next = Math.max(0.0, Math.min(100.0, chance + (e.isRightClick() ? -5.0 : 5.0)));
            this.scenario.setSetting("book-chance-percent", next);
            this.playClickSound();
            this.refresh();
         }
      );
      this.set(
         23,
         new ItemBuilder(maxLevel ? Material.EXPERIENCE_BOTTLE : Material.GLASS_BOTTLE)
            .name(Text.parse("<yellow>Nivel de los Libros</yellow>"))
            .lore(
               Text.parse("<gray>Actual: " + (maxLevel ? "<green>Siempre nivel máximo</green>" : "<white>Nivel al azar</white>") + "</gray>"),
               Component.empty(),
               Text.parse("<yellow>Clic: Alternar</yellow>")
            )
            .build(),
         e -> {
            this.scenario.setSetting("max-level", !maxLevel);
            this.playClickSound();
            this.refresh();
         }
      );
      ConfigurationSection gf = this.section();
      double bow = gf != null ? gf.getDouble("bow-chance-percent", 15.0) : 15.0;
      this.set(
         29,
         new ItemBuilder(Material.BOW)
            .name(Text.parse("<yellow>Probabilidad de Arco Encantado</yellow>"))
            .lore(
               Text.parse("<gray>Cada pesca tiene <white>" + (int)Math.round(bow) + "%</white> de ser un arco.</gray>"),
               Text.parse("<dark_gray>Sale con 1 a 3 encantamientos y durabilidad al azar.</dark_gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +5%</green>"),
               Text.parse("<red>Clic Derecho: -5%</red>")
            )
            .build(),
         e -> {
            double next = Math.max(0.0, Math.min(100.0, bow + (e.isRightClick() ? -5.0 : 5.0)));
            this.scenario.setSetting("bow-chance-percent", next);
            this.playClickSound();
            this.refresh();
         }
      );
      this.intItem(33, "max-book-enchants", 3, 1, 6, 1, Material.BOOKSHELF, "Máx. encantamientos por libro", " (cada libro: 1 a este número)");
   }

   private void buildBareBones() {
      ConfigurationSection cfg = this.cfg();
      boolean anyDeath = cfg == null || cfg.getBoolean("drop-on-any-death", true);
      boolean noNether = cfg == null || cfg.getBoolean("disable-nether", true);
      this.set(
         20,
         this.rewardsButton(Material.CHEST, "Botín al Morir un Jugador"),
         e -> new RewardListMenu(
               this.plugin, this.viewer, this, this.scenario, "kill-rewards",
               com.roccolanciotti.uhc.scenario.impl.BareBones.DEFAULT_REWARDS, false, "Botín: BareBones"
            )
            .open()
      );
      this.set(
         22,
         new ItemBuilder(anyDeath ? Material.SKELETON_SKULL : Material.IRON_SWORD)
            .name(Text.parse("<yellow>¿Cuándo se suelta el botín?</yellow>"))
            .lore(
               Text.parse("<gray>Actual: " + (anyDeath ? "<white>En cualquier muerte</white>" : "<white>Solo si lo mata un jugador</white>") + "</gray>"),
               Component.empty(),
               Text.parse("<yellow>Clic: Alternar</yellow>")
            )
            .build(),
         e -> {
            this.scenario.setSetting("drop-on-any-death", !anyDeath);
            this.playClickSound();
            this.refresh();
         }
      );
      this.set(
         24,
         new ItemBuilder(noNether ? Material.CRYING_OBSIDIAN : Material.OBSIDIAN)
            .name(Text.parse("<yellow>Bloquear el Nether</yellow>"))
            .lore(
               Text.parse("<gray>Estado: " + (noNether ? "<red>Nether bloqueado</red>" : "<green>Nether permitido</green>") + "</gray>"),
               Component.empty(),
               Text.parse("<yellow>Clic: Alternar</yellow>")
            )
            .build(),
         e -> {
            this.scenario.setSetting("disable-nether", !noNether);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildEncyclopedia() {
      ConfigurationSection cfg = this.cfg();
      int min = cfg != null ? cfg.getInt("min-xp", 1) : 1;
      int max = cfg != null ? cfg.getInt("max-xp", 5) : 5;
      this.set(
         21,
         new ItemBuilder(Material.BOOK)
            .name(Text.parse("<yellow>XP Mínima por Crafteo</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>" + min + " puntos</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +1</green>"),
               Text.parse("<red>Clic Derecho: -1</red>")
            )
            .build(),
         e -> {
            int next = Math.max(0, Math.min(100, min + (e.isRightClick() ? -1 : 1)));
            this.scenario.setSetting("min-xp", next);
            if (max < next) {
               this.scenario.setSetting("max-xp", next);
            }
            this.playClickSound();
            this.refresh();
         }
      );
      this.set(
         23,
         new ItemBuilder(Material.BOOKSHELF)
            .name(Text.parse("<yellow>XP Máxima por Crafteo</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>" + max + " puntos</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +1</green>"),
               Text.parse("<red>Clic Derecho: -1</red>")
            )
            .build(),
         e -> {
            int next = Math.max(min, Math.min(100, max + (e.isRightClick() ? -1 : 1)));
            this.scenario.setSetting("max-xp", next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildArmoredMobs() {
      ConfigurationSection cfg = this.cfg();
      boolean drop = cfg != null && cfg.getBoolean("drop-armor", false);
      this.set(
         22,
         new ItemBuilder(drop ? Material.DIAMOND_CHESTPLATE : Material.CHAINMAIL_CHESTPLATE)
            .name(Text.parse("<yellow>Soltar Armadura al Morir</yellow>"))
            .hideAll()
            .lore(
               Text.parse("<gray>Estado: " + (drop ? "<green>Pueden soltarla</green>" : "<red>Nunca la sueltan</red>") + "</gray>"),
               Component.empty(),
               Text.parse("<yellow>Clic: Alternar</yellow>")
            )
            .build(),
         e -> {
            this.scenario.setSetting("drop-armor", !drop);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildBleedingSweets() {
      this.set(
         22,
         this.rewardsButton(Material.SWEET_BERRIES, "Recompensas por Kill"),
         e -> new RewardListMenu(
               this.plugin, this.viewer, this, this.scenario, "rewards",
               com.roccolanciotti.uhc.scenario.impl.BleedingSweets.DEFAULT_REWARDS, false, "Recompensas: Bleeding Sweets"
            )
            .open()
      );
   }

   private ConfigurationSection section() {
      return this.plugin.scenarios().file().getConfigurationSection("settings." + this.scenario.id());
   }

   private void toggleItem(int slot, String key, boolean def, Material onIcon, Material offIcon, String title, String onText, String offText) {
      ConfigurationSection cfg = this.section();
      boolean value = cfg != null ? cfg.getBoolean(key, def) : def;
      this.set(
         slot,
         new ItemBuilder(value ? onIcon : offIcon)
            .name(Text.parse("<yellow>" + title + "</yellow>"))
            .hideAll()
            .lore(
               Text.parse("<gray>Estado: " + (value ? "<green>" + onText + "</green>" : "<red>" + offText + "</red>") + "</gray>"),
               Component.empty(),
               Text.parse("<yellow>Clic: Alternar</yellow>")
            )
            .build(),
         e -> {
            this.scenario.setSetting(key, !value);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void doubleItem(int slot, String key, double def, double min, double max, double step, Material icon, String title, String unit) {
      ConfigurationSection cfg = this.section();
      double value = cfg != null ? cfg.getDouble(key, def) : def;
      this.set(
         slot,
         new ItemBuilder(icon)
            .name(Text.parse("<yellow>" + title + "</yellow>"))
            .hideAll()
            .lore(
               Text.parse("<gray>Valor actual: <white>" + value + unit + "</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +" + step + "</green>"),
               Text.parse("<red>Clic Derecho: -" + step + "</red>")
            )
            .build(),
         e -> {
            double next = Math.max(min, Math.min(max, Math.round((value + (e.isRightClick() ? -step : step)) * 100.0) / 100.0));
            this.scenario.setSetting(key, next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void intItem(int slot, String key, int def, int min, int max, int step, Material icon, String title, String unit) {
      ConfigurationSection cfg = this.section();
      int value = cfg != null ? cfg.getInt(key, def) : def;
      this.set(
         slot,
         new ItemBuilder(icon)
            .name(Text.parse("<yellow>" + title + "</yellow>"))
            .hideAll()
            .lore(
               Text.parse("<gray>Valor actual: <white>" + value + unit + "</white></gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +" + step + "</green>"),
               Text.parse("<red>Clic Derecho: -" + step + "</red>"),
               Text.parse("<gray>Con Shift: de a " + step * 10 + "</gray>")
            )
            .build(),
         e -> {
            int delta = step * (e.isShiftClick() ? 10 : 1);
            int next = Math.max(min, Math.min(max, value + (e.isRightClick() ? -delta : delta)));
            this.scenario.setSetting(key, next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildLimitedEnchants() {
      String[][] rows = new String[][]{
         {"sharpness", "DIAMOND_SWORD", "Filo"},
         {"protection", "DIAMOND_CHESTPLATE", "Protección"},
         {"power", "BOW", "Poder"},
         {"projectile_protection", "TARGET", "Protección contra proyectiles"},
         {"smite", "ZOMBIE_HEAD", "Castigo"},
         {"bane_of_arthropods", "SPIDER_EYE", "Perdición de los artrópodos"},
         {"punch", "ARROW", "Retroceso (arco)"},
         {"knockback", "PISTON", "Empuje"},
         {"fire_aspect", "BLAZE_POWDER", "Aspecto ígneo"},
         {"flame", "FIRE_CHARGE", "Fuego (arco)"}
      };
      int[] slots = new int[]{10, 11, 12, 13, 14, 15, 16, 20, 22, 24};
      for (int i = 0; i < rows.length; i++) {
         this.intItem(slots[i], "limits." + rows[i][0], com.roccolanciotti.uhc.scenario.impl.LimitedEnchants.DEFAULTS.getOrDefault(rows[i][0], 1), 0, 10, 1,
            Material.valueOf(rows[i][1]), rows[i][2] + " (máx.)", " (0 = prohibido)");
      }
   }

   private void buildHastyBoys() {
      this.intItem(20, "efficiency", 3, 0, 10, 1, Material.GOLDEN_PICKAXE, "Eficiencia", " (0 = sin encantar)");
      this.intItem(22, "unbreaking", 3, 0, 10, 1, Material.ANVIL, "Irrompibilidad", " (0 = sin encantar)");
      this.intItem(24, "fortune", 0, 0, 10, 1, Material.EMERALD, "Fortuna", " (0 = sin encantar)");
   }

   private void buildCutClean() {
      this.toggleItem(20, "auto-pickup", false, Material.HOPPER, Material.CHEST, "Recolección automática de minerales",
         "Los minerales y la XP van directo al inventario", "Los minerales caen al suelo");
      this.toggleItem(22, "sand-to-glass", false, Material.GLASS, Material.SAND, "Arena → Vidrio", "La arena se vuelve vidrio", "La arena se mantiene");
      ConfigurationSection cfg = this.section();
      double xp = cfg != null ? cfg.getDouble("sand-xp", 1.0) : 1.0;
      this.set(
         24,
         new ItemBuilder(Material.EXPERIENCE_BOTTLE)
            .name(Text.parse("<yellow>XP por bloque de arena</yellow>"))
            .lore(
               Text.parse("<gray>Valor actual: <white>" + String.format("%.1f", xp) + " XP</white></gray>"),
               Text.parse("<dark_gray>0.5 = 50% de dar 1 punto; 0 = nada</dark_gray>"),
               Component.empty(),
               Text.parse("<green>Clic Izquierdo: +0.5</green>"),
               Text.parse("<red>Clic Derecho: -0.5</red>")
            )
            .build(),
         e -> {
            double next = Math.max(0.0, Math.min(50.0, xp + (e.isRightClick() ? -0.5 : 0.5)));
            this.scenario.setSetting("sand-xp", next);
            this.playClickSound();
            this.refresh();
         }
      );
   }

   private void buildTeamRevive() {
      this.set(
         20,
         new ItemBuilder(Material.CRAFTING_TABLE)
            .name(Text.parse("<yellow>Receta del Cristal de Reanimación</yellow>"))
            .lore(Text.parse("<gray>Cambiá qué ítems lleva el crafteo."), Component.empty(), Text.parse("<yellow>Clic: Abrir el editor</yellow>"))
            .build(),
         e -> new RecipeGridMenu(this.plugin, this.viewer, this, this.plugin.scenarios().teamRevive()).open()
      );
      this.intItem(22, "max-revives-per-player", 1, 1, 10, 1, Material.TOTEM_OF_UNDYING, "Veces que se puede revivir a cada jugador", "");
      this.intItem(24, "spawn-protection-seconds", 15, 1, 120, 5, Material.SHIELD, "Protección al revivir", " s");
      this.toggleItem(31, "allow-in-meetup", false, Material.BEACON, Material.BARRIER, "Se puede usar en el meetup", "Sí", "No");
   }

   private void buildFlowerPower() {
      this.toggleItem(20, "give-kit", true, Material.POPPY, Material.DEAD_BUSH, "Kit de flores al empezar", "Todos reciben el kit", "Sin kit");
      this.set(
         22,
         this.rewardsButton(Material.FLOWER_POT, "Flores del kit de inicio"),
         e -> new RewardListMenu(
               this.plugin, this.viewer, this, this.scenario, "start-kit",
               com.roccolanciotti.uhc.scenario.impl.FlowerPower.DEFAULT_KIT, false, "Kit: Flower Power"
            )
            .open()
      );
      this.intItem(24, "max-amount", 16, 1, 64, 1, Material.HOPPER, "Cantidad máxima por flor", " ítems");
   }

   private void buildDefault() {
      this.set(
         22,
         new ItemBuilder(Material.PAPER)
            .name(Text.parse("<yellow>Escenario sin ajustes avanzados</yellow>"))
            .lore(Text.parse("<gray>Este escenario no requiere parámetros adicionales.</gray>"))
            .build(),
         null
      );
   }

   private void playClickSound() {
      try {
         this.viewer.playSound(this.viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.8F, 1.2F);
      } catch (Throwable var2) {
      }
   }
}
