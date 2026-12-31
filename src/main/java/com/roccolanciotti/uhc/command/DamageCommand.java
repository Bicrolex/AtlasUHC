package com.roccolanciotti.uhc.command;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.PlayerData;
import com.roccolanciotti.uhc.scenario.PvpDamageTracker;
import com.roccolanciotti.uhc.scenario.impl.DamageSurge;
import com.roccolanciotti.uhc.scenario.impl.PvpRewards;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/** /damage: daño PvP hecho en la partida, quién recibe el próximo Damage Surge y tu progreso de PvP Rewards. */
public final class DamageCommand implements CommandExecutor, TabCompleter {
   private final UHCPlugin plugin;

   public DamageCommand(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   private static String hearts(double hp) {
      return String.format(Locale.ROOT, "%.1f", hp / 2.0) + "❤";
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!this.plugin.game().state().running()) {
         sender.sendMessage(Text.parse(this.plugin.messages().raw("prefix") + "<red>No hay ninguna partida en curso."));
         return true;
      }

      PvpDamageTracker t = this.plugin.scenarios().damageTracker();
      boolean surgeOn = this.plugin.scenarios().isEnabled("damage-surge");
      boolean rewardsOn = this.plugin.scenarios().isEnabled("pvp-rewards");
      DamageSurge surge = (DamageSurge)this.plugin.scenarios().get("damage-surge");
      PvpRewards rewards = (PvpRewards)this.plugin.scenarios().get("pvp-rewards");
      boolean admin = sender.hasPermission("uhc.admin");
      boolean playing = sender instanceof Player sp && this.plugin.game().isAlive(sp.getUniqueId());
      // Con Anonymous los jugadores vivos solo ven lo suyo: la lista revelaría los nombres
      boolean onlyMine = playing && !admin && this.plugin.scenarios().isEnabled("anonymous");
      Set<UUID> next = surgeOn && surge != null ? surge.nextTargets() : Set.of();
      List<PlayerData> rows = new ArrayList<>();
      for (PlayerData d : this.plugin.game().participants()) {
         if (d.alive()) {
            rows.add(d);
         }
      }

      rows.sort((a, b) -> Double.compare(t.dealt(b.uuid()), t.dealt(a.uuid())));
      StringBuilder sb = new StringBuilder("<gold><b>⚔ Daño PvP de la partida</b></gold>");
      int pos = 1;
      for (PlayerData d : rows) {
         boolean mine = sender instanceof Player sp && sp.getUniqueId().equals(d.uuid());
         if (!onlyMine || mine) {
            OfflinePlayer op = Bukkit.getOfflinePlayer(d.uuid());
            String name = op.getName() != null ? op.getName() : "?";
            sb.append("\n<gray>#").append(pos).append(" ").append(mine ? "<yellow>" : "<white>").append(name).append("</white> <gray>- <red>")
               .append(hearts(t.dealt(d.uuid()))).append("</red>");
            if (next.contains(d.uuid())) {
               sb.append(" <dark_red>⚠ PRÓXIMO CASTIGO</dark_red>");
            }
         }

         pos++;
      }

      if (surgeOn && surge != null) {
         long left = surge.secondsLeft();
         sb.append("\n<gray>Damage Surge (<white>").append(String.format(Locale.ROOT, "%.1f", surge.currentHearts())).append("❤</white>): ").append(left < 0L ? "<yellow>empieza " + (surge.startAtMeetup() ? "con el meetup" : "con el PvP") : "<white>próximo en " + left + "s")
            .append(" <dark_gray>| <gray>castiga a <white>").append(surge.targets()).append("</white> cada <white>").append(surge.interval()).append("s");
      }

      if (rewardsOn && rewards != null && sender instanceof Player p && this.plugin.game().isAlive(p.getUniqueId())) {
         double mine = rewards.progress(p.getUniqueId());
         UUID me = p.getUniqueId();
         sb.append("\n<gold>PvP Rewards</gold> <gray>(progreso: <white>").append(hearts(mine)).append("</white>)</gray>:");
         if (rewards.sharpnessOn()) {
            sb.append(" <gray>Filo ").append(rewards.hasSharp(p.getUniqueId()) ? "<green>✔" : "<white>" + hearts(mine) + "/" + hearts(rewards.sharpThreshold()));
         }

         if (rewards.protectionOn()) {
            sb.append(" <gray>Protección ").append(rewards.hasProt(me) ? "<green>✔" : "<white>" + hearts(mine) + "/" + hearts(rewards.protThreshold()));
         }

         if (rewards.criticalsOn()) {
            double nextCrit = (Math.floor(mine / rewards.critThreshold()) + 1.0) * rewards.critThreshold();
            sb.append(" <gray>Críticos ").append(rewards.hasCrits(me) ? "<green>activos" : "<white>" + hearts(mine) + "/" + hearts(nextCrit));
         }

         if (rewards.heartOn()) {
            sb.append(" <gray>Corazón extra ").append(rewards.hasHeart(me) ? "<green>✔" : "<white>" + hearts(mine) + "/" + hearts(rewards.heartThreshold()));
         }

         if (rewards.strengthOn()) {
            double nextStr = (Math.floor(mine / rewards.strengthInterval()) + 1.0) * rewards.strengthInterval();
            sb.append(" <gray>Fuerza: próxima en <white>").append(hearts(nextStr));
         }

         if (rewards.applesOn()) {
            double nextApple = (Math.floor(mine / rewards.appleInterval()) + 1.0) * rewards.appleInterval();
            sb.append(" <gray>Manzanas: próxima en <white>").append(hearts(nextApple));
         }
      }

      sender.sendMessage(Text.parse(sb.toString()));
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      return List.of();
   }
}
