package neron;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Тот же файл и те же ключи, что в версии для 1.21.4. */
final class Config {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("neronvisuals.properties");
    // ключи ещё не перенесённых функций остаются в файле
    private static final Properties P = new Properties();

    static void load() {
        if (!Files.exists(FILE)) return;
        try (InputStream in = Files.newInputStream(FILE)) {
            P.load(in);
        } catch (Exception e) {
            e.printStackTrace();
        }
        for (Module m : Module.ALL) {
            m.on = Boolean.parseBoolean(P.getProperty(m.id, String.valueOf(m.on)));
            m.key = number(m.id + ".key", 0);
            for (int i = 0; i < m.opts.length; i++) {
                int v = number(m.id + "#" + i, m.opts[i].i);
                if (v >= 0 && v < m.opts[i].values.length) m.opts[i].i = v;
            }
            if (m.hud) {
                m.x = number(m.id + ".x", m.x);
                m.y = number(m.id + ".y", m.y);
            }
        }
    }

    private static int number(String key, int def) {
        try {
            return Integer.parseInt(P.getProperty(key, String.valueOf(def)));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    static void save() {
        for (Module m : Module.ALL) {
            P.setProperty(m.id, String.valueOf(m.on));
            P.setProperty(m.id + ".key", String.valueOf(m.key));
            for (int i = 0; i < m.opts.length; i++) P.setProperty(m.id + "#" + i, String.valueOf(m.opts[i].i));
            if (m.hud) {
                P.setProperty(m.id + ".x", String.valueOf(m.x));
                P.setProperty(m.id + ".y", String.valueOf(m.y));
            }
        }
        try (OutputStream out = Files.newOutputStream(FILE)) {
            P.store(out, "NeronVisuals");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
