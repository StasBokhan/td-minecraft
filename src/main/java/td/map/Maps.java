package td.map;

import java.util.List;
import java.util.function.Supplier;

/** Все карты в порядке меню. */
public final class Maps {
    private Maps() {}

    public static final List<Supplier<Realm>> ALL = List.of(Islands::build, Medieval::build, Cyber::build, Ocean::build, NewYear::build);
}
