package td.play;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import td.core.Game;
import td.core.Mob;
import td.core.Potion;
import td.core.Skill;
import td.core.Tower;
import td.view.Text;

/** Человек в матче: его игрок по правилам и то, что он выбрал в меню. */
public final class Session {
    public final Player p;
    public final Match match;
    public final Game.Gamer g;
    /** Волна, которую он собирает. После отправки остаётся: её можно послать ещё раз. */
    public final List<Mob> wave = new ArrayList<>();
    public Tower lastTower;
    public int lastPath;
    public Potion potion;
    /** Режим прокачки в меню войск. */
    public boolean upgrading;
    /** Волна уходит сама, как только перезарядится. Последние keep монет автоотправка не трогает. */
    public boolean auto;
    public int keep;
    /** Когда последний раз включал способность: одно нажатие Minecraft присылает и дважды. */
    int used = -99;
    /** О какой заряженной способности меча и лука уже был звук. */
    final Skill[] ready = new Skill[2];
    /** Панель предметов ждёт обновления: игрок сейчас натягивает лук. */
    boolean stale;

    Session(Player p, Match match, Game.Gamer g) {
        this.p = p;
        this.match = match;
        this.g = g;
    }

    public Game game() {
        return match.game;
    }

    /** Сколько монет ещё не хватает автоотправке. */
    public double lack() {
        return game().price(g, wave) + keep - g.coins;
    }

    /** Выполнено или нет: звук и причина отказа над панелью предметов. */
    public boolean say(Game.Deny no) {
        if (no == null) return true;
        p.sendActionBar(Text.of(no.text, Text.BAD));
        p.playSound(p, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.7f);
        return false;
    }

    public void hint(Component c) {
        p.sendActionBar(c);
    }
}
