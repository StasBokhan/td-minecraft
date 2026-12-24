package td.play;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import td.core.Bot;
import td.core.Game;
import td.core.Mob;
import td.core.Potion;
import td.core.Rules;
import td.core.Skill;
import td.core.Tower;
import td.view.Arena;
import td.view.Text;

/** /td открывает меню. Остальное для ведущего и для автоматической проверки. */
public final class Commands implements BasicCommand {
    private final Lobby lobby;

    public Commands(Lobby lobby) {
        this.lobby = lobby;
    }

    @Override
    public void execute(CommandSourceStack from, String[] a) {
        CommandSender who = from.getSender();
        if (a.length == 0) {
            if (who instanceof Player p) {
                if (lobby.match() == null) lobby.menu(p);
                else p.sendMessage(Text.of("Матч уже идёт. Закончить его раньше можно часами в последней ячейке.", Text.GRAY));
            }
            return;
        }
        if (a[0].equals("guide")) {
            if (who instanceof Player p) lobby.guide(p, null);
            return;
        }
        if (!who.hasPermission("td.admin")) {
            who.sendMessage(Text.of("Эта команда только для ведущего сервера.", Text.BAD));
            return;
        }
        try {
            String r = admin(who, a);
            if (r != null) who.sendMessage(Text.of(r, Text.GRAY));
        } catch (RuntimeException e) {
            who.sendMessage(Text.of("Не получилось: " + e.getMessage(), Text.BAD));
            if (Boolean.getBoolean("td.test")) throw e;
        }
    }

    private String admin(CommandSender who, String[] a) {
        Match m = lobby.match();
        Game g = m == null ? null : m.game;
        switch (a[0]) {
            case "start" -> {
                lobby.start(who instanceof Player p ? p : null);
                return null;
            }
            case "stop" -> {
                lobby.stop();
                return "Матч остановлен";
            }
            case "duel" -> { // бот против бота, люди смотрят
                Game.Options o = lobby.options();
                if (a.length > 1) o.seed = Integer.parseInt(a[1]);
                for (int t = 0; t < 2; t++) o.seats.add(new Game.Seat(t, true, lobby.level, "Бот"));
                lobby.stop();
                lobby.run(o);
                return "Боты начали";
            }
            case "map" -> { // map medieval: перейти на карту
                for (Arena q : lobby.arenas) if (q.map.id.equals(a[1])) {
                    lobby.choose(q, (Player) who);
                    return null;
                }
                return "Такой карты нет";
            }
            case "level" -> {
                lobby.level = Integer.parseInt(a[1]);
                return "Бот: " + Bot.LEVELS[lobby.level].title();
            }
            case "expect" -> {
                if (Boolean.getBoolean("td.test")) return expect((Player) who, a);
            }
        }
        if (g == null) return "Сначала начни матч: /td start";
        int team = who instanceof Player p && m.of(p) != null ? m.of(p).g.team : 0;
        Game.Gamer me = who instanceof Player p && m.of(p) != null ? m.of(p).g : g.players.get(0);
        switch (a[0]) {
            case "money" -> {
                for (Game.Gamer q : g.players) if (q.team == me.team) {
                    q.coins += 1e6;
                    q.exp += 1e6;
                }
                return "Монет и опыта хватит на всё";
            }
            case "skill" -> { // skill QUAKE: взять способность уже заряженной
                Skill k = Skill.valueOf(a[1].toUpperCase(Locale.ROOT));
                me.coins += 1e5;
                g.learn(me, k);
                me.hits[k.blade ? 0 : 1] = k.hits;
                me.damage = 0; // чтобы expect damage увидел урон только от неё
                if (who instanceof Player p && m.of(p) != null) m.hotbar(m.of(p));
                return "Заряжено: " + k.title;
            }
            case "clear" -> { // убрать мобов со своей дороги
                g.teams[team].mobs.clear();
                m.show.resync();
                return null;
            }
            case "wound" -> { // wound 0.3: у мобов на своей дороге остаётся такая доля здоровья
                for (Game.Unit u : g.teams[team].mobs) u.hp = u.max * Double.parseDouble(a[1]);
                return null;
            }
            case "near" -> { // near 3 0.5 CREEPER: встать сбоку от середины волны на своей дороге и смотреть на неё
                List<Game.Unit> q = g.teams[team].mobs.stream().filter(z -> a.length < 4 || z.kind.name().equalsIgnoreCase(a[3])).toList();
                if (q.isEmpty()) return "На дороге пусто";
                Game.Unit u = q.get(q.size() / 2);
                Location l = m.arena.road(team, u.s, Double.parseDouble(a[1]), Double.parseDouble(a[2]));
                Player p = (Player) who;
                l.setDirection(m.show.dolls.at(u, 0.6).subtract(l).subtract(0, p.getEyeHeight(), 0).toVector());
                p.teleport(l);
                return null;
            }
            case "skip" -> { // промотать правила вперёд без показа
                int n = (int) (Double.parseDouble(a[1]) * Rules.TPS);
                for (int i = 0; i < n && g.phase != Game.Phase.END; i++) g.tick();
                g.events.clear();
                m.show.resync();
                return "Прошло " + a[1] + " с";
            }
            case "ready" -> {
                Game.Deny no = g.ready();
                return no == null ? null : no.text;
            }
            case "build" -> { // build ARCHER 3 [уровень] [ветка] [команда]
                int t = a.length > 5 ? Integer.parseInt(a[5]) : team;
                Game.Gamer q = g.players.stream().filter(z -> z.team == t).findFirst().orElseThrow();
                q.coins += 1e5;
                Game.Deny no = g.build(q, Integer.parseInt(a[2]), Tower.valueOf(a[1].toUpperCase(Locale.ROOT)));
                if (no != null) return no.text;
                Game.Built w = g.teams[t].at(Integer.parseInt(a[2]));
                int lv = a.length > 3 ? Integer.parseInt(a[3]) : 1, path = a.length > 4 ? Integer.parseInt(a[4]) : 1;
                while (w.lv < lv) if (g.upgrade(q, w.id, path) != null) break;
                return null;
            }
            case "send" -> { // send ZOMBIE 12 [уровень] [на чью дорогу]
                Mob k = Mob.valueOf(a[1].toUpperCase(Locale.ROOT));
                int n = Integer.parseInt(a[2]), lv = a.length > 3 ? Integer.parseInt(a[3]) : 1, t = a.length > 4 ? Integer.parseInt(a[4]) : team;
                Game.Gamer q = g.players.stream().filter(z -> z.team != t).findFirst().orElseThrow();
                q.coins += 1e6;
                q.exp += 1e6;
                g.learn(q, k, lv);
                q.sendAt = 0;
                Game.Deny no = g.send(q, new ArrayList<>(Collections.nCopies(n, k)));
                return no == null ? null : no.text;
            }
            case "potion" -> {
                Potion k = Potion.valueOf(a[1].toUpperCase(Locale.ROOT));
                me.coins += 1e5;
                me.exp += 1e5;
                me.potionAt = 0;
                g.unlock(me, k);
                Game.Deny no = g.drink(me, k, Double.parseDouble(a[2]));
                return no == null ? null : no.text;
            }
            default -> {
                return "Не знаю команду " + a[0];
            }
        }
    }

    /** Для проверки на GitHub: expect towers 5 [9]. Дошло ли действие игрока до правил, видно по журналу сервера. */
    private String expect(Player p, String[] a) {
        Match m = lobby.match();
        Session s = m == null ? null : m.of(p);
        double v = switch (a[1]) {
            case "match" -> m == null ? 0 : 1;
            case "map" -> lobby.arenas.indexOf(lobby.at(p.getWorld()));
            case "life" -> lobby.life.size();
            case "level" -> lobby.level;
            case "people" -> m == null ? 0 : m.people();
            case "team" -> lobby.team(p);
            case "winner" -> m.game.winner;
            case "phase" -> m.game.phase.ordinal();
            case "towers" -> m.game.teams[s.g.team].towers.size();
            case "foe" -> m.game.teams[1 - s.g.team].towers.size() + m.game.players.stream().filter(q -> q.team != s.g.team).mapToInt(q -> q.mine + q.sent).sum(); // чем занят соперник
            case "levels" -> m.game.teams[s.g.team].towers.stream().mapToInt(w -> w.lv).sum();
            case "lane" -> m.game.teams[s.g.team].mobs.size();
            case "opened" -> Arrays.stream(Mob.SENDABLE).filter(k -> s.g.level(k) > 0).count();
            case "hushed" -> m.game.teams[s.g.team].mobs.stream().filter(u -> u.hush > m.game.t).count(); // сбитые ведьмы
            case "clouds" -> m.game.teams[s.g.team].clouds.size();
            case "sent" -> s.g.sent;
            case "auto" -> s.auto ? 1 : 0;
            case "foes" -> m.game.players.stream().filter(q -> q.team != s.g.team).count();
            case "mine" -> s.g.mine;
            case "bow" -> s.g.bow;
            case "sword" -> s.g.sword;
            case "blade" -> s.g.hits[0]; // заряд меча и лука
            case "charge" -> s.g.hits[1];
            case "damage" -> s.g.damage;
            case "waveexp" -> s.g.done == null ? 0 : s.g.done.exp;
            case "shots" -> s.g.shootAt;
            case "clear" -> p.getEyeLocation().getBlock().isPassable() && p.getLocation().getBlock().isPassable() ? 1 : 0; // не застрял ли в башне
            default -> throw new IllegalArgumentException(a[1]);
        };
        double min = Double.parseDouble(a[2]), max = a.length > 3 ? Double.parseDouble(a[3]) : min;
        boolean ok = v >= min && v <= max;
        String text = "Проверка " + (ok ? "прошла" : "не прошла") + ": " + a[1] + " = " + Text.dec(v) + (ok ? "" : ", а нужно от " + Text.dec(min) + " до " + Text.dec(max));
        Bukkit.getLogger().log(ok ? Level.INFO : Level.SEVERE, text);
        return text;
    }

    @Override
    public Collection<String> suggest(CommandSourceStack from, String[] a) {
        if (a.length > 1) return List.of();
        List<String> l = new ArrayList<>(List.of("guide"));
        if (from.getSender().hasPermission("td.admin")) l.addAll(List.of("start", "stop", "duel", "map", "level", "money", "skip", "ready", "build", "send", "potion", "skill", "near", "wound", "clear"));
        if (a.length == 1) l.removeIf(s -> !s.startsWith(a[0]));
        return l;
    }
}
