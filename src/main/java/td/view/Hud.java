package td.view;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import td.core.Game;
import td.core.Rules;
import td.play.Session;

/** Что видит игрок по краям экрана: прочность замков сверху, монеты и таймеры справа, откат волны на шкале опыта. */
public final class Hud {
    private final Session s;
    private final Player p;
    private final Game game;
    private final Game.Gamer g;
    private final BossBar mine, foe;
    private final Objective side;
    private final List<Component> shown = new ArrayList<>();

    public Hud(Session s) {
        this.s = s;
        p = s.p;
        game = s.game();
        g = s.g;
        mine = BossBar.bossBar(Component.empty(), 1, g.team == 0 ? BossBar.Color.BLUE : BossBar.Color.RED, BossBar.Overlay.NOTCHED_10);
        foe = BossBar.bossBar(Component.empty(), 1, g.team == 0 ? BossBar.Color.RED : BossBar.Color.BLUE, BossBar.Overlay.NOTCHED_10);
        p.showBossBar(mine);
        p.showBossBar(foe);
        Scoreboard b = Bukkit.getScoreboardManager().getNewScoreboard();
        side = b.registerNewObjective("td", Criteria.DUMMY, Text.bold("ЗАМОК НА ЗАМОК", Text.GOLD));
        side.setDisplaySlot(DisplaySlot.SIDEBAR);
        side.numberFormat(NumberFormat.blank());
        p.setScoreboard(b);
        tick();
    }

    public void close() {
        p.hideBossBar(mine);
        p.hideBossBar(foe);
        p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        p.setExp(0);
        p.setLevel(0);
    }

    private void castle(BossBar b, String who, int team) {
        double hp = game.teams[team].hp;
        b.progress((float) Math.max(0, Math.min(1, hp / Rules.CASTLE)));
        b.name(Text.line(Text.TEAM[team], who + "  ", Text.WHITE, Text.num(Math.ceil(hp))));
    }

    private Component wave(int wait) {
        if (game.phase == Game.Phase.END) return Text.of("⚔ Сейчас вернёмся в лобби", Text.GRAY);
        if (!game.fighting()) return Text.of(s.auto ? "⚔ Авто: после подготовки" : "⚔ Волны после подготовки", Text.GRAY);
        if (wait > 0) return Text.line(Text.GRAY, s.auto ? "⚔ Авто через " : "⚔ Волна через ", Text.WHITE, (int) Math.ceil(wait / 20.0) + " с");
        if (!s.auto) return Text.of("⚔ Волна готова", Text.GOOD);
        return s.wave.isEmpty() ? Text.of("⚔ Авто: волна пустая", Text.BAD) : Text.line(Text.GRAY, "⚔ Авто: ждёт ", Text.GOLD, Text.num(Math.ceil(Math.max(0, s.lack()))) + " монет");
    }

    /** Вызывается пару раз в секунду. */
    public void tick() {
        castle(mine, "Твой замок", g.team);
        castle(foe, "Замок врага", 1 - g.team);
        int wait = g.sendAt - game.t;
        double k = game.fighting() ? 1 - Math.max(0, wait) / (Rules.SEND_COOLDOWN * Rules.TPS) : 0;
        p.setExp((float) Math.max(0, Math.min(0.999, k)));
        p.setLevel(Math.max(0, (int) Math.ceil(wait / (double) Rules.TPS)));

        List<Component> l = new ArrayList<>();
        l.add(switch (game.phase) {
            case PREP -> Text.line(Text.GRAY, "До боя ", Text.WHITE, Text.time(Rules.PREP - game.t / 20.0));
            case PLAY -> Text.line(Text.GRAY, "Бой ", Text.WHITE, Text.time(game.fightTime()), Text.DIM, game.o.when == Rules.When.NEVER ? "" : "  Армагеддон " + Text.time(game.o.when.at - game.fightTime()));
            case ARMA -> Text.line(Text.BAD, "Армагеддон: " + game.arma.title.toLowerCase() + " ", Text.WHITE, Text.time(game.o.when.at + Rules.ARMA_LASTS - game.fightTime()));
            case END -> Text.of("Матч окончен", Text.GRAY);
        });
        l.add(Component.empty());
        l.add(Text.line(Text.GOLD, "⛃ " + Text.num(g.coins), Text.DIM, "  +" + Text.num(game.income(g)) + "/с"));
        l.add(Text.line(Text.EXP, "✦ " + Text.num(g.exp), Text.DIM, "  опыт" + (g.done == null ? "" : ", волна +" + Text.num(g.done.exp))));
        l.add(Text.line(Text.GRAY, "⛏ Шахта ", Text.WHITE, Text.roman(g.mine + 1)));
        l.add(Component.empty());
        l.add(wave(wait));
        l.add(Text.line(Text.GRAY, "☠ На твоей дороге ", Text.WHITE, String.valueOf(game.teams[g.team].mobs.size())));
        l.add(Text.line(Text.GRAY, "☠ На дороге врага ", Text.WHITE, String.valueOf(game.teams[1 - g.team].mobs.size())));
        for (int i = 0; i < l.size(); i++) {
            if (i < shown.size() && shown.get(i).equals(l.get(i))) continue;
            Score c = side.getScore("l" + i);
            if (i >= shown.size()) {
                c.setScore(l.size() - i);
                shown.add(l.get(i));
            } else shown.set(i, l.get(i));
            c.customName(l.get(i));
        }
    }
}
