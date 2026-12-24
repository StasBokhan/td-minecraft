package td.ui;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import td.core.Bot;
import td.core.Game;
import td.core.Lv;
import td.core.Mob;
import td.core.Potion;
import td.core.Rules;
import td.core.Skill;
import td.core.Tag;
import td.core.Tower;
import td.play.Session;
import td.view.Text;

/** Справочник: слева разделы, справа список и все уровни выбранного. Цифры берёт прямо из правил, поэтому не врёт. */
public final class GuideMenu extends Menu {
    private static final String[] TABS = {"Башни", "Войска", "Оружие", "Зелья", "Правила"};
    private static final Material[] ICONS = {Material.BRICKS, Material.CREEPER_HEAD, Material.IRON_SWORD, Material.BREWING_STAND, Material.WRITABLE_BOOK};
    /** Человек в матче или null, если матча ещё нет. */
    private final Session s;
    private final Game.Options o;
    /** Откуда открыли: туда вернёт стрелка. */
    private final Menu back;
    private int tab;
    private Tower tower = Tower.ARCHER;
    private Mob mob = Mob.ZOMBIE;

    public GuideMenu(Player p, Session s, Game.Options o, Menu back) {
        super(p, 6, Component.text("Справочник"));
        this.s = s;
        this.o = o;
        this.back = back;
        if (back instanceof TroopsMenu) tab = 1;
    }

    /** Открыть сразу на этой башне. */
    GuideMenu at(Tower k) {
        tower = k;
        return this;
    }

    GuideMenu weapons() {
        tab = 2;
        return this;
    }

    /** Что нового умеет моб с этого уровня. null: только цифры больше. */
    static String trait(Mob k, int lv) {
        return switch (k) {
            case SPIDER -> lv == 4 ? "становится невидимым: из башен его берут только Маг и Лёд" : null;
            case SKELETON -> lv == 2 ? "садится верхом: мины не достают, а потеряв скакуна, он встаёт и идёт дальше" : lv == 4 ? "не боится огня и молний" : null;
            case CREEPER -> lv == 2 ? "сам понемногу лечится" : null;
            case SILVERFISH -> lv == 4 ? "не боится Мага" : null;
            case WITCH -> "лечит на " + Text.num(Rules.WITCH_HEAL[lv - 1]) + " за бросок";
            case SLIME -> "делится " + (lv < 2 ? "1 раз" : lv + (lv < 5 ? " раза" : " раз")) + (lv == 3 ? ", и Маг его больше не берёт" : "");
            default -> null;
        };
    }

    /** Чем лучше бить: проверено прогоном, одна прокачанная башня против волны из 12. */
    private static String best(Mob k) {
        return switch (k) {
            case ZOMBIE -> "Артиллерия «Мины», Маг, Колдун «Камикадзе». Подойдёт почти всё.";
            case SPIDER -> "Маг и Артиллерия. С IV уровня только Маг, поэтому хоть один нужен всегда.";
            case PIGMAN -> "Землетряс и Артиллерия «Мины», а кто богаче, Пиявка. Он быстрый: помогает Лёд.";
            case SKELETON -> "Маг и Землетряс. С IV уровня Маг бесполезен: выручают Землетряс и Пиявка.";
            case CREEPER -> "Маг, Землетряс, Артиллерия «Мины», Колдун «Камикадзе».";
            case SILVERFISH -> "Маг и Турель. С IV уровня Турель, Пиявка и Лучники.";
            case BLAZE -> "Турель, Пиявка и Лучники, понемногу помогает Зевс. Наземные башни его не видят.";
            case WITCH -> "Сам: удар мечом или луком сбивает её на " + Text.dec(Rules.WITCH_HUSH) + " с. Из башен Землетряс и Артиллерия «Мины».";
            case SLIME -> "До III уровня Маг, потом Артиллерия «Мины», Колдун «Камикадзе» и Пиявка.";
            case GIANT -> "Маг, Колдун, Турель и Яд «Облако»: бить надо долго, поэтому растяни башни вдоль дороги.";
            case WITHER -> "Лучники, Турель, Зевс, Артиллерия, Колдун и твой лук.";
        };
    }

    private static boolean hits(Tower k, Lv c, Mob m, int lv) {
        return m.can(lv, c.mines > 0 ? Tag.MINE : k.tag) && (!m.fly || k.air || c.air);
    }

    /** Кого не берёт башня на последнем уровне ветки: «Ифрит, Чешуйница, Паук с IV уровня». */
    static String misses(Tower k, int path) {
        Lv c = k.at(k.maxLevel(), path);
        List<String> l = new ArrayList<>();
        for (Mob m : Mob.SENDABLE) for (int lv = 1; lv <= 5; lv++) if (!hits(k, c, m, lv)) {
            l.add(m.title + (lv > 1 ? " с " + Text.roman(lv) + " уровня" : ""));
            break;
        }
        return l.isEmpty() ? "Берёт всех." : (k == Tower.ICE ? "Не замедляет: " : "Не берёт: ") + String.join(", ", l) + ".";
    }

    /** Какие башни бессильны против моба этого уровня. */
    private static String immune(Mob m, int lv) {
        List<String> l = new ArrayList<>();
        for (Tower k : Tower.values()) {
            boolean a = hits(k, k.at(k.maxLevel(), 1), m, lv), b = k.path == null ? a : hits(k, k.at(k.maxLevel(), 2), m, lv);
            if (!a && !b) l.add(k.title);
            else if (!a || !b) l.add(k.title + " «" + k.pathTitle[a ? 1 : 0] + "»");
        }
        return l.isEmpty() ? null : "Не берут: " + String.join(", ", l) + ".";
    }

    private void card(int slot, Material m, String name, String... text) {
        List<Component> l = new ArrayList<>();
        for (String t : text) {
            if (!l.isEmpty()) l.add(Component.empty());
            l.addAll(Items.wrap(t, Text.GRAY));
        }
        put(slot, Items.of(m, 1, false, Text.of(name, Text.GOLD), l));
    }

    @Override
    protected void draw() {
        for (int i = 0; i < TABS.length; i++) {
            int n = i;
            put(i * 9, Items.of(ICONS[i], 1, tab == i, Text.of(TABS[i], tab == i ? Text.GOLD : Text.WHITE), List.of(Text.of(tab == i ? "Раздел открыт" : "ЛКМ: открыть раздел", tab == i ? Text.GRAY : Text.GOOD))), c -> {
                tab = n;
                p.playSound(p, Sound.ITEM_BOOK_PAGE_TURN, 0.7f, 1f);
            });
        }
        if (back != null) put(45, Items.of(Material.ARROW, Text.of("Назад", Text.WHITE)), c -> back.open());
        switch (tab) {
            case 0 -> towers();
            case 1 -> mobs();
            case 2 -> weapons(true);
            case 3 -> potions();
            default -> rules();
        }
    }

    // ---------- башни ----------

    private void towers() {
        for (Tower k : Tower.values()) {
            int i = k.ordinal();
            List<Component> l = new ArrayList<>(Items.wrap(k.text, Text.GRAY));
            l.add(Component.empty());
            l.add(k == tower ? Text.of("Уровни ниже", Text.GOLD) : Text.of("ЛКМ: показать уровни", Text.GOOD));
            put(i < 8 ? 1 + i : 2 + i, Items.of(BuildMenu.icon(k), 1, k == tower, Text.line(k == tower ? Text.GOLD : Text.WHITE, k.title, Text.GRAY, "  клетка " + k.size + "×" + k.size), l), c -> {
                tower = k;
                ok();
            });
        }
        int base = tower.base.length;
        for (int i = 1; i <= base; i++) level(36 + i, i, 0);
        if (tower.path == null) {
            card(44, Material.SPYGLASS, "Против кого", misses(tower, 0));
            return;
        }
        for (int w = 1; w <= 2; w++) {
            int row = w == 1 ? 27 : 45;
            card(row + 4, Stats.branch(tower, w), "Ветка «" + tower.pathTitle[w - 1] + "»", "Выбирается после " + Text.roman(base) + " уровня, поменять нельзя.", misses(tower, w));
            for (int i = 1; i <= tower.path[w - 1].length; i++) level(row + 4 + i, base + i, w);
        }
    }

    private void level(int slot, int lv, int path) {
        Lv c = tower.at(lv, path);
        int sum = 0;
        for (int i = 1; i <= lv; i++) sum += tower.at(i, path).cost;
        List<Component> l = new ArrayList<>(Stats.tower(tower, c, lv == 1 ? null : tower.at(lv - 1, path)));
        if (lv > 1) l.add(Text.line(Text.GRAY, "Всего на башню уйдёт ", Text.GOLD, Text.coins(sum)));
        put(slot, Items.of(BuildMenu.icon(tower), lv, false, Text.line(Text.WHITE, tower.title + " ", Text.SKY, Text.roman(lv), Text.GOLD, "  " + Text.coins(c.cost)), l));
    }

    // ---------- войска ----------

    private void mobs() {
        for (int i = 0; i < Mob.SENDABLE.length; i++) {
            Mob k = Mob.SENDABLE[i];
            List<Component> l = new ArrayList<>(Items.wrap(k.text, Text.GRAY));
            l.add(Component.empty());
            l.add(k == mob ? Text.of("Уровни ниже", Text.GOLD) : Text.of("ЛКМ: показать уровни и цены", Text.GOOD));
            put(1 + i / 5 * 9 + i % 5, Items.of(TroopsMenu.egg(k, 1), 1, k == mob, Text.of(k.title, k == mob ? Text.GOLD : Text.WHITE), l), c -> {
                mob = k;
                ok();
            });
        }
        for (int lv = 1; lv <= 5; lv++) {
            int i = lv - 1;
            List<Component> l = new ArrayList<>();
            l.add(mob.exp[i] == 0 ? Text.of("Открыт с самого начала", Text.EXP) : Text.line(Text.GRAY, lv == 1 ? "Открыть " : "Поднять ", Text.EXP, Text.num(mob.exp[i]) + " опыта"));
            l.add(Text.line(Text.GRAY, "Отправка ", Text.GOLD, Text.coins(mob.cost[i]), Text.GRAY, ", " + Rules.WAVE + " штук ", Text.GOLD, Text.num(mob.cost[i] * Rules.WAVE)));
            l.add(Text.line(Text.GRAY, "Здоровье ", Text.WHITE, Text.num(mob.hp[i]), Text.GRAY, "  Скорость ", Text.WHITE, Text.dec(mob.speed[i])));
            l.add(Text.line(Text.GRAY, "Урон замку ", Text.WHITE, Text.dec(mob.dmg[i]), Text.GRAY, " в секунду"));
            l.add(Text.line(Text.GRAY, "Погибнет: тебе ", Text.EXP, "+" + Text.num(mob.xp[i] * o.pricing.mul) + " опыта", Text.GRAY, ", врагу ", Text.GOLD, "+" + Text.num(Rules.killCoins(mob, lv) * o.pricing.mul)));
            String trait = trait(mob, lv), not = immune(mob, lv);
            if (trait != null) l.addAll(Items.wrap("С этого уровня " + trait + ".", Text.WHITE));
            if (not != null) l.addAll(Items.wrap(not, Text.GRAY));
            boolean mine = s != null && s.g.level(mob) == lv;
            if (mine) l.add(Text.of("Сейчас у тебя этот уровень", Text.GOLD));
            put(37 + i, Items.of(TroopsMenu.egg(mob, lv), lv, mine, Text.line(Text.WHITE, mob.title + " ", Text.SKY, Text.roman(lv), Text.GOLD, "  " + Text.coins(mob.cost[i])), l));
        }
        card(43, Material.TARGET, "Чем его бить", best(mob));
    }

    // ---------- оружие ----------

    /** Сверху меч, снизу лук: уровни и способности. */
    private void weapons(boolean sword) {
        int row = sword ? 1 : 28;
        double[] dmg = sword ? Rules.SWORD : Rules.BOW;
        int[] cost = sword ? Rules.SWORD_COST : Rules.BOW_COST;
        for (int i = 0; i < dmg.length; i++) {
            List<Component> l = new ArrayList<>(Stats.weapon(dmg, i, sword ? Rules.SWORD_PERIOD : Rules.BOW_PERIOD));
            l.add(i == 0 ? Text.of("Есть с самого начала", Text.EXP) : Text.line(Text.GRAY, "Цена: ", Text.GOLD, Text.coins(cost[i])));
            put(row + i, Items.of(WeaponMenu.blade(sword, i), i + 1, false, Text.line(Text.WHITE, sword ? "Меч " : "Лук ", Text.SKY, Text.roman(i + 1)), l));
        }
        int at = 0, lv = s == null ? 0 : sword ? s.g.sword : s.g.bow;
        for (Skill k : Skill.values()) {
            if (k.blade != sword) continue;
            List<Component> l = new ArrayList<>(Stats.skill(k, lv));
            l.add(k.cost == 0 ? Text.of("Есть с самого начала", Text.EXP) : Text.line(Text.GRAY, "Цена: ", Text.GOLD, Text.coins(k.cost)));
            put(row + 9 + at++, Items.of(Stats.icon(k), Text.line(Text.GOLD, k.title), l.toArray(new Component[0])));
        }
        if (sword) {
            card(15, Material.PAPER, "Как драться", "Меч бьёт мобов рядом, ЛКМ. Лук достаёт издалека и летунов тоже. Монеты за убитого получаешь ты.", "Попадания заряжают способность, это видно по полоске под предметом. Включить: меч ПКМ, лук ЛКМ.", "Мечом боты тоже дерутся, все, кроме «Лёгкого».");
            weapons(false);
        }
    }

    // ---------- зелья ----------

    private void potions() {
        for (Potion k : Potion.values()) {
            List<Component> l = new ArrayList<>(Items.wrap(k.text, Text.GRAY));
            l.add(Text.line(Text.GRAY, "Кидать на ", Text.WHITE, k.defence ? "свою дорогу" : "дорогу врага"));
            l.add(Text.line(Text.GRAY, "Действует ", Text.WHITE, Text.dec(k.lasts) + " с", Text.GRAY, " на ", Text.WHITE, Text.dec(k.length) + " блоков", Text.GRAY, " дороги"));
            l.add(Text.line(Text.GRAY, "Рецепт ", Text.EXP, Text.num(k.exp) + " опыта", Text.GRAY, ", бросок ", Text.GOLD, Text.coins(k.cost)));
            if (s != null && s.g.has(k)) l.add(Text.of("Рецепт уже открыт", Text.GOLD));
            int i = k.ordinal();
            put(i < 4 ? 11 + i : 25 + i, Items.of(BazaarMenu.icon(k), 1, false, Text.of("Зелье: " + k.title, Text.WHITE), l));
        }
        card(40, Material.SPLASH_POTION, "Как кидать", "Рецепты открываются в лавке замка (каменные кирпичи). Выбранное зелье ложится в пятую ячейку.", "ПКМ по дороге бросает его. Между бросками " + Text.dec(Rules.POTION_COOLDOWN) + " с.");
    }

    // ---------- правила ----------

    private void rules() {
        card(2, Material.WHITE_BANNER, "Как победить", "Сломай замок врага раньше, чем он сломает твой. У каждого " + Text.num(Rules.CASTLE) + " прочности.", "Замок ломают мобы, которые дошли до ворот. Своих отправляй в сундуке, чужих останавливай башнями.");
        StringBuilder mine = new StringBuilder();
        for (int i = 0; i < Rules.MINE.length; i++) mine.append(i == 0 ? "" : ", ").append(Text.num(Rules.MINE[i] * o.pricing.mul));
        StringBuilder cost = new StringBuilder();
        for (int i = 1; i < Rules.MINE_EXP.length; i++) cost.append(i == 1 ? "" : ", ").append(Text.num(Rules.MINE_EXP[i]));
        card(4, Material.RAW_GOLD_BLOCK, "Монеты", "Шахта даёт их каждую секунду. По ступеням: " + mine + ". Цена следующих ступеней: " + cost + " опыта.", "За убитого моба ты получаешь около 40% его цены. За Ведьму 120%, за Слизня 25%, за Гиганта 20%.", "Проданная башня возвращает половину цены.");
        card(6, Material.EXPERIENCE_BOTTLE, "Опыт", "Его дают твои мобы, когда гибнут на дороге врага. Поэтому волны нужны всегда, даже слабые.", "За опыт открываются мобы, шахта и рецепты зелий. Мобы идут по очереди, слева направо: пока закрыт Паук, Свинозомби не откроешь. Прокачивать открытых можно в любом порядке.");
        card(11, Material.CHEST, "Волны", "До " + Rules.WAVE + " мобов раз в " + Text.dec(Rules.SEND_COOLDOWN) + " с. Собранная волна остаётся: ЛКМ сундуком шлёт её ещё раз.", "Shift + ЛКМ сундуком включает автоотправку: волна уходит сама. В меню войск можно задать, сколько монет она не тронет.");
        card(13, Material.BRICKS, "Башни", "Башня бьёт того, кто прошёл дальше всех. Лучники и Турель не попадают по наземным сквозь соседние башни.", "Два Яда или два Землетряса рядом ставить нельзя. Пиявка только одна на игрока.", "Башню напарника можно улучшать, но не продавать.");
        card(15, Material.IRON_SWORD, "Меч и лук", "Ими можно самому бить мобов на своей дороге, даже невидимых пауков.", "Попадания заряжают способность. Уровни и способности покупаются в лавке замка, подробности в разделе «Оружие».");
        String when = o.when == Rules.When.NEVER ? "В этом матче его не будет." : "Наступит, когда бой идёт " + Text.num(o.when.at / 60) + " минут. Меняется в меню матча.";
        card(29, Material.LIGHTNING_ROD, "Армагеддон", when, "Прочность замков падает до " + Text.num(Rules.CASTLE * Rules.CASTLE_ARMAGEDDON) + ". Дальше одно из трёх: молнии жгут башни, к замкам идёт Иссушитель или на дороги валит орда.", "Против Иссушителя: " + best(Mob.WITHER), "Через " + Text.num(Rules.ARMA_LASTS / 60) + " минут побеждает тот, чей замок целее.");
        String[] bots = new String[Bot.LEVELS.length + 1];
        bots[0] = "Ботов столько же, сколько людей против них: на двоих выйдут двое. В меню матча можно взять на одного или двух больше.";
        for (int i = 0; i < Bot.LEVELS.length; i++) bots[i + 1] = Bot.LEVELS[i].title() + ": " + Bot.LEVELS[i].text().substring(0, 1).toLowerCase() + Bot.LEVELS[i].text().substring(1) + ".";
        card(31, Material.WITHER_SKELETON_SKULL, "Боты", bots);
        card(33, Material.COMPASS, "Управление", "Жезл: ПКМ по клетке строит, по башне улучшает. Shift + ПКМ повторяет последнее.", "Сундук: ПКМ открывает войска. Кирпичи: шахта, оружие и зелья. Часы: начать раньше или сдаться.", "Меч: ЛКМ бьёт, ПКМ включает способность. Лук: ПКМ стреляет, ЛКМ включает способность.", "Летать: два раза пробел.");
    }
}
