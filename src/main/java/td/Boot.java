package td;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.Objects;

/** До запуска миров подключает набор данных из плагина: в нём биомы карт, то есть цвет неба, тумана, воды и подсветки. */
public final class Boot implements PluginBootstrap {
    @Override
    public void bootstrap(BootstrapContext context) {
        context.getLifecycleManager().registerEventHandler(LifecycleEvents.DATAPACK_DISCOVERY, e -> {
            try {
                e.registrar().discoverPack(Objects.requireNonNull(Boot.class.getResource("/pack")).toURI(), "maps", c -> c.autoEnableOnServerStart(true));
            } catch (URISyntaxException | IOException x) {
                throw new IllegalStateException("Биомы карт не подключились", x);
            }
        });
    }
}
