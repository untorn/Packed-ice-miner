package dev.icebreaker;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.TimeUnit;

/**
 * Runs in its own process, because Windows locks the jar of a running mod and Fabric refuses to start with two versions.
 * It only has the JDK on its class path. If anything fails, the old jar stays.
 */
final class UpdateSwap {
	public static void main(String[] args) throws Exception {
		Path old = Path.of(args[1]), staged = Path.of(args[2]), target = Path.of(args[3]), root = Path.of(args[4]);
		try {
			ProcessHandle game = ProcessHandle.of(Long.parseLong(args[0])).orElse(null);
			if (game != null) game.onExit().get(2, TimeUnit.MINUTES);
			swap(old, staged, target);
		} finally {
			Files.deleteIfExists(root.resolve("dev/icebreaker/UpdateSwap.class"));
			Files.deleteIfExists(root.resolve("dev/icebreaker"));
			Files.deleteIfExists(root.resolve("dev"));
			Files.deleteIfExists(root);
		}
	}

	static void swap(Path old, Path staged, Path target) throws Exception {
		Path backup = old.resolveSibling(old.getFileName() + ".old");
		// Something else, such as a virus scanner or a second game, may hold the jar for a moment.
		for (int tries = 1; ; tries++) {
			try {
				Files.move(old, backup, StandardCopyOption.REPLACE_EXISTING);
				break;
			} catch (IOException e) {
				if (tries == 40) throw e;
				Thread.sleep(500);
			}
		}
		try {
			Files.move(staged, target);
		} catch (IOException e) {
			Files.move(backup, old);
			throw e;
		}
		Files.deleteIfExists(backup);
	}
}
