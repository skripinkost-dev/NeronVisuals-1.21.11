package neron;

import java.util.ArrayList;
import java.util.List;

/** Функция мода и её настройки. */
final class Module {
    static final class Opt {
        final String name;
        final String[] values;
        final boolean slider;
        int i;

        Opt(String name, boolean slider, int def, String... values) {
            this.name = name;
            this.slider = slider;
            this.i = def;
            this.values = values;
        }

        String get() { return values[i]; }
        boolean yes() { return get().equals("Да"); }
        void cycle(int d) { i = Math.floorMod(i + d, values.length); }
    }

    static final List<Module> ALL = new ArrayList<>();

    final String id, title, cat;
    final Opt[] opts;
    boolean on;
    // клавиша включения, 0 — не назначена
    int key;
    boolean down;
    // позиция на экране, только для элементов HUD
    int x, y, w, h;
    final boolean hud;

    Module(String id, String title, String cat, Opt... opts) {
        this(id, title, cat, false, 0, 0, opts);
    }

    Module(String id, String title, String cat, boolean hud, int x, int y, Opt... opts) {
        this.id = id;
        this.title = title;
        this.cat = cat;
        this.hud = hud;
        this.x = x;
        this.y = y;
        this.opts = opts;
        ALL.add(this);
    }

    static Opt choice(String name, String... values) { return new Opt(name, false, 0, values); }
    static Opt yes(String name) { return choice(name, "Да", "Нет"); }

    static Opt slider(String name, int min, int max, int step, int def, String unit) {
        String[] v = new String[(max - min) / step + 1];
        for (int i = 0; i < v.length; i++) v[i] = (min + i * step) + unit;
        return new Opt(name, true, (def - min) / step, v);
    }

    static Opt size() { return slider("Размер", 50, 200, 5, 100, "%"); }
    static Opt color() {
        return choice("Цвет", "Фиолетовый", "Голубой", "Красный", "Зелёный", "Розовый", "Белый", "Золотой");
    }

    float scale() { return Integer.parseInt(opts[0].get().replace("%", "")) / 100f; }

    static int rgb(Opt color) {
        return 0xFF000000 | switch (color.get()) {
            case "Голубой" -> 0x35C8FF;
            case "Красный" -> 0xFF3B55;
            case "Зелёный" -> 0x45E67A;
            case "Розовый" -> 0xFF6AD5;
            case "Белый" -> 0xFFFFFF;
            case "Золотой" -> 0xFFC93C;
            default -> 0x9B5CFF;
        };
    }
}
