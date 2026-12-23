package td.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/**
 * Настоящий клиент Minecraft, который заходит на сервер Paper и делает снимки по сценарию.
 * Сценарий лежит в обычном текстовом файле (client-test/shots.txt), по команде на строку.
 */
@SuppressWarnings("UnstableApiUsage")
public class ShotRunner implements FabricClientGameTest {
	private static final Logger LOG = LoggerFactory.getLogger("td-shots");
	private int width = 1280;
	private int height = 720;

	@Override
	public void runTest(ClientGameTestContext c) {
		String address = System.getProperty("td.server", "localhost:25565");
		List<String> script;

		try {
			script = Files.readAllLines(Path.of(System.getProperty("td.script")));
		} catch (Exception e) {
			throw new IllegalStateException("Нет сценария снимков", e);
		}

		c.runOnClient(mc -> {
			mc.options.renderDistance().set(Integer.getInteger("td.distance", 10));
			ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(address), new ServerData("td", address, ServerData.Type.OTHER), false, null);
		});
		long until = System.currentTimeMillis() + 120_000;

		while (!c.computeOnClient(mc -> mc.level != null && mc.player != null && !(mc.gui.screen() instanceof LevelLoadingScreen))) {
			if (System.currentTimeMillis() > until || c.computeOnClient(mc -> mc.gui.screen() instanceof DisconnectedScreen)) {
				c.takeScreenshot("connect_failed");
				throw new AssertionError("Не удалось зайти на сервер");
			}

			c.waitTick();
		}

		LOG.info("Зашли на сервер");
		c.getInput().resizeWindow(width, height);

		for (String raw : script) {
			String line = raw.strip();

			if (line.isEmpty() || line.startsWith("#")) {
				continue;
			}

			LOG.info("> {}", line);
			run(c, line);
		}

		c.runOnClient(mc -> {
			mc.level.disconnect(Component.literal("Готово"));
			mc.disconnectWithSavingScreen();
		});
		c.waitFor(mc -> mc.level == null);
		c.waitTicks(2);
		c.setScreen(TitleScreen::new);
	}

	private void run(ClientGameTestContext c, String line) {
		int i = line.indexOf(' ');
		String op = i < 0 ? line : line.substring(0, i);
		String arg = i < 0 ? "" : line.substring(i + 1).strip();
		String[] a = arg.split("\\s+");

		switch (op) {
			case "cmd" -> c.runOnClient(mc -> mc.player.connection.sendCommand(arg));
			case "ms" -> pause(c, Long.parseLong(arg));
			case "chunks" -> {
				long until = System.currentTimeMillis() + Long.parseLong(arg);

				do {
					c.waitTicks(5);
				} while (System.currentTimeMillis() < until && !c.computeOnClient(mc -> mc.levelRenderer.hasRenderedAllSections()));
			}
			case "size" -> {
				width = Integer.parseInt(a[0]);
				height = Integer.parseInt(a[1]);
				c.getInput().resizeWindow(width, height);
			}
			case "shot" -> c.takeScreenshot(TestScreenshotOptions.of(arg).withSize(width, height));
			case "f1" -> {
				c.getInput().pressKey(InputConstants.KEY_F1);
				c.waitTick();
			}
			case "look" -> c.runOnClient(mc -> {
				mc.player.setYRot(Float.parseFloat(a[0]));
				mc.player.setXRot(Float.parseFloat(a[1]));
			});
			case "scale" -> c.runOnClient(mc -> {
				mc.options.guiScale().set(Integer.parseInt(arg));
				mc.resizeGui();
			});
			case "sneak" -> {
				if (arg.equals("on")) {
					c.getInput().holdKey(o -> o.keyShift);
				} else {
					c.getInput().releaseKey(o -> o.keyShift);
				}

				c.waitTicks(2);
			}
			case "slot" -> {
				c.getInput().pressKey(o -> o.keyHotbarSlots[Integer.parseInt(arg) - 1]);
				c.waitTicks(2);
			}
			case "use" -> {
				c.getInput().pressKey(o -> o.keyUse);
				c.waitTicks(2);
			}
			case "attack" -> {
				c.getInput().pressKey(o -> o.keyAttack);
				c.waitTicks(2);
			}
			case "jump" -> c.getInput().holdKeyFor(o -> o.keyJump, Integer.parseInt(arg));
			case "cursor" -> {
				c.getInput().setCursorPos(Double.parseDouble(a[0]), Double.parseDouble(a[1]));
				c.waitTick();
			}
			case "click" -> {
				c.getInput().pressMouse(arg.equals("right") ? InputConstants.MOUSE_BUTTON_RIGHT : InputConstants.MOUSE_BUTTON_LEFT);
				c.waitTicks(2);
			}
			case "close" -> c.setScreen(() -> null);
			default -> throw new IllegalArgumentException("Непонятная строка сценария: " + line);
		}
	}

	private static void pause(ClientGameTestContext c, long ms) {
		long until = System.currentTimeMillis() + ms;

		while (System.currentTimeMillis() < until) {
			c.waitTick();
		}
	}
}
