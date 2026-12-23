package td.ui;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import td.core.Game;
import td.play.Session;
import td.view.Text;

/** Ход матча: начать бой раньше или сдаться. */
public final class MatchMenu extends Menu {
    private final Session s;

    public MatchMenu(Session s) {
        super(s.p, 3, Component.text("Матч"));
        this.s = s;
    }

    @Override
    public boolean stale() {
        return s.game().phase == Game.Phase.END;
    }

    @Override
    protected void draw() {
        boolean prep = s.game().phase == Game.Phase.PREP;
        put(11, Items.of(prep ? Material.GOAT_HORN : Material.GRAY_DYE, Text.of(prep ? "Начать бой сейчас" : "Бой уже идёт", prep ? Text.GOOD : Text.GRAY), Text.of("Монеты за пропущенную подготовку", Text.GRAY), Text.of("начислятся сразу.", Text.GRAY)), c -> {
            if (s.say(s.game().ready())) p.closeInventory();
        });
        put(15, Items.of(Material.WHITE_BANNER, Text.of("Сдаться", Text.BAD), Text.of("ПКМ: закончить матч поражением", Text.GRAY)), c -> {
            if (!c.isRightClick()) return;
            p.closeInventory();
            s.game().finish(1 - s.g.team);
        });
    }
}
