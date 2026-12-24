package td.core;

import java.util.List;

/** Что случилось за тик: по этим событиям показ рисует выстрелы, взрывы и звуки. На правила не влияет. */
public final class Ev {
    public enum Type {
        /** Построили, улучшили, продали, потеряли башню. */
        BUILT, UPGRADED, SOLD, LOST,
        /** Пошла волна, сменилась стадия матча, кинули зелье. */
        WAVE, PHASE, POTION,
        /** Моб погиб, скелет потерял скакуна, замок получил удар. */
        DIE, FALL, CASTLE,
        /** Стрела, ядро, взрыв, волна по всем в радиусе, огненный шар, зверь, удар голема. */
        ARROW, BOMB, BOOM, PULSE, BALL, BEAST, GOLEM,
        /** Молния башни, молния зелья, лучи и разряд Пиявки, выстрел стража. */
        ZAP, SKY, BEAM, RAY, GUARD,
        /** Удар мечом, способность оружия, отправленная волна кончилась. */
        SLASH, SKILL, DONE,
        /** Ведьма бросила зелье раненому (он в units), игрок сбил её ударом. */
        BREW, HUSH
    }

    public final Type type;
    public final int team;
    public Game.Built tower;
    public Game.Unit unit;
    public List<Game.Unit> units = List.of();
    public Game.Cloud cloud;
    public Game.Wave wave;
    public Skill skill;
    public double s, side, radius, damage, coins;
    public int player = -1, count;
    /** Горящая стрела, камикадзе, выжженная клетка. */
    public boolean flag;

    Ev(Type type, int team) {
        this.type = type;
        this.team = team;
    }

    Ev tower(Game.Built w) { tower = w; return this; }

    Ev unit(Game.Unit m) {
        unit = m;
        s = m.s;
        side = m.side;
        return this;
    }

    Ev units(List<Game.Unit> l) { units = l; return this; }
    Ev cloud(Game.Cloud c) { cloud = c; return this; }
    Ev wave(Game.Wave w) { wave = w; return this; }
    Ev skill(Skill k) { skill = k; return this; }
    Ev at(double s, double side) { this.s = s; this.side = side; return this; }
    Ev radius(double r) { radius = r; return this; }
    Ev damage(double d) { damage = d; return this; }
    Ev coins(double c) { coins = c; return this; }
    Ev player(int p) { player = p; return this; }
    Ev count(int n) { count = n; return this; }
    Ev flag(boolean f) { flag = f; return this; }
}
