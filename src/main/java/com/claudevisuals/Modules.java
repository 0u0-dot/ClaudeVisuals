package com.claudevisuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class Modules {
    private static final String[] COLOR_NAMES = {"Оранжевый", "Красный", "Розовый", "Фиолетовый", "Синий",
            "Голубой", "Зелёный", "Жёлтый", "Белый", "Чёрный", "Радуга"};
    private static final int[] COLORS = {0xD97757, 0xFF4040, 0xFF77C8, 0x9B5CFF, 0x3D6BFF,
            0x45D9FF, 0x4CE06A, 0xFFD83D, 0xFFFFFF, 0x101018};

    public static final class Setting {
        public final String name;
        final String[] choices;
        final float min, max, step;
        final boolean color;
        public float value;

        private Setting(String name, String[] choices, float min, float max, float step, float value, boolean color) {
            this.name = name;
            this.choices = choices;
            this.min = min;
            this.max = max;
            this.step = step;
            this.value = value;
            this.color = color;
        }

        public void cycle(int dir) {
            value = Math.round((value + step * dir) * 100) / 100f;
            if (value > max + 0.001f) value = min;
            if (value < min - 0.001f) value = max;
        }

        public int rgb() {
            int i = (int) value;
            if (i < COLORS.length) return COLORS[i];
            float hue = (System.currentTimeMillis() % 4000L) / 4000f;
            return java.awt.Color.HSBtoRGB(hue, 0.75f, 1f) & 0xFFFFFF;
        }

        public String text() {
            if (choices != null) return choices[(int) value];
            return value == Math.round(value) ? String.valueOf(Math.round(value)) : String.format("%.1f", value);
        }
    }

    public static final class Module {
        public final String id, name, description, category;
        public boolean enabled;
        /** Положение HUD-элемента в долях экрана. */
        public float x, y;
        public final List<Setting> settings = new ArrayList<>();

        private Module(String id, String name, String description, String category, boolean enabled) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.category = category;
            this.enabled = enabled;
            ALL.add(this);
        }

        Module color(String n, int index) {
            settings.add(new Setting(n, COLOR_NAMES, 0, COLOR_NAMES.length - 1, 1, index, true));
            return this;
        }

        Module choice(String n, int index, String... options) {
            settings.add(new Setting(n, options, 0, options.length - 1, 1, index, false));
            return this;
        }

        Module number(String n, float value, float min, float max, float step) {
            settings.add(new Setting(n, null, min, max, step, value, false));
            return this;
        }

        Module at(float fx, float fy) {
            x = fx;
            y = fy;
            return this;
        }

        public Setting s(int index) {
            return settings.get(index);
        }
    }

    public static final List<Module> ALL = new ArrayList<>();
    public static final String[] CATEGORIES = {"Все", "PvP", "Игроки", "Эффекты", "Мир", "Экран"};

    public static final Module HITBOXES = new Module("hitboxes", "Стеклянные хитбоксы", "Цвет меняется при наведении", "Игроки", true)
            .color("Цвет", 5).color("Цвет прицела", 1).number("Заливка", 60, 10, 160, 10)
            .number("Обводка", 2, 1, 5, 1).choice("Мобы", 0, "Нет", "Да");
    public static final Module TARGET = new Module("target", "Кольцо цели", "Вокруг игрока в прицеле", "Игроки", true)
            .color("Цвет", 0).choice("Стиль", 0, "Кольцо", "Орбиты", "Кристаллы");
    public static final Module HAT = new Module("hat", "China Hat", "Шляпа, видна от 3-го лица", "Игроки", true)
            .color("Цвет", 0).number("Размер", 0.6f, 0.4f, 1.0f, 0.1f);
    public static final Module JUMP = new Module("jump", "Круги прыжка", "Волна под ногами", "Эффекты", true)
            .color("Цвет", 3).number("Радиус", 1.2f, 0.6f, 2.4f, 0.2f);
    public static final Module TRAIL = new Module("trail", "Шлейф", "След за тобой", "Эффекты", true)
            .color("Цвет", 10).number("Длина", 20, 5, 60, 5);
    public static final Module HITS = new Module("hits", "Искры удара", "Частицы при ударе", "Эффекты", true)
            .color("Цвет", 7).number("Количество", 20, 5, 60, 5);
    public static final Module SNOW = new Module("snow", "Снегопад", "Свои снежинки вокруг", "Эффекты", false)
            .color("Цвет", 8).number("Густота", 4, 1, 12, 1);
    public static final Module SKY = new Module("sky", "Небо", "Космос и сияния, везде", "Мир", false)
            .choice("Стиль", 0, SkyArt.STYLES).color("Небо", 3).color("Туман", 2)
            .choice("Вращение", 1, "Нет", "Медленно", "Быстро");
    public static final Module TIME = new Module("time", "Время суток", "Только у тебя", "Мир", false)
            .choice("Время", 2, "День", "Закат", "Ночь");
    public static final Module WEATHER = new Module("weather", "Погода", "Только у тебя", "Мир", false)
            .choice("Погода", 0, "Ясно", "Дождь", "Гроза");
    public static final Module INFO = new Module("info", "Инфо-панель", "Название, FPS, координаты", "Экран", true)
            .color("Цвет", 0).choice("Список модулей", 1, "Нет", "Да").at(0f, 0f);
    public static final Module KEYS = new Module("keys", "Keystrokes", "Нажатые клавиши", "Экран", false)
            .color("Цвет", 0).at(0f, 0.72f);
    public static final Module CROSSHAIR = new Module("crosshair", "Прицел", "Свой прицел", "Экран", false)
            .color("Цвет", 6).number("Длина", 4, 2, 10, 1).number("Отступ", 2, 0, 6, 1);

    public static final Module TARGET_HUD = new Module("targethud", "Target HUD", "Здоровье и вещи цели", "PvP", true)
            .color("Цвет", 0).at(0.6f, 0.6f);
    public static final Module ARMOR = new Module("armor", "Броня", "Прочность брони и предмета", "PvP", true)
            .color("Цвет", 0).at(0.66f, 0.83f);
    public static final Module POTIONS = new Module("potions", "Зелья", "Эффекты и таймеры", "PvP", true)
            .color("Цвет", 3).at(0f, 0.48f);
    public static final Module COOLDOWNS = new Module("cooldowns", "Перезарядка", "Откат предметов", "PvP", true)
            .color("Цвет", 5).at(0.3f, 0.66f);
    public static final Module COUNTERS = new Module("counters", "Расходники", "Тотемы, яблоки, перлы, стрелы", "PvP", true)
            .color("Цвет", 7).at(0.18f, 0.9f);
    public static final Module INVENTORY = new Module("inventory", "Инвентарь", "Рюкзак на экране", "PvP", false)
            .color("Цвет", 0).at(1f, 0.7f);
    public static final Module STATS = new Module("stats", "Статистика", "CPS, пинг, скорость, комбо", "PvP", true)
            .color("Цвет", 0).at(0f, 0.16f);
    public static final Module HIT_SOUND = new Module("hitsound", "Звук удара", "Свой звук попадания", "PvP", false)
            .choice("Звук", 0, "Опыт", "Колокольчик", "Дзынь").number("Громкость", 0.6f, 0.2f, 1f, 0.2f);
    public static final Module HIT_MARKER = new Module("hitmarker", "Хитмаркер", "Крестик при попадании", "PvP", true)
            .color("Цвет", 8);
    public static final Module LOW_HP = new Module("lowhp", "Мало HP", "Красные края экрана", "PvP", true)
            .number("Порог", 8, 4, 14, 2);
    public static final Module ZOOM = new Module("zoom", "Зум", "Держи клавишу C", "PvP", true);
    public static final Module WINGS = new Module("wings", "Крылья", "Видны от 3-го лица", "Игроки", false)
            .color("Цвет", 8).number("Размер", 1f, 0.6f, 1.6f, 0.2f);
    public static final Module HALO = new Module("halo", "Нимб", "Виден от 3-го лица", "Игроки", false)
            .color("Цвет", 7);
    public static final Module BUBBLES = new Module("bubbles", "Пузыри ударов", "Волна в месте удара", "Эффекты", true)
            .color("Цвет", 5);
    public static final Module KILL_FX = new Module("killfx", "Эффект убийства", "Когда твоя цель погибла", "Эффекты", true)
            .color("Цвет", 5).choice("Стиль", 0, "Молния", "Взрыв");
    public static final Module FIREFLIES = new Module("fireflies", "Светлячки", "Огоньки вокруг тебя", "Эффекты", false)
            .color("Цвет", 7).number("Количество", 40, 10, 100, 10);
    public static final Module BLOCK = new Module("block", "Подсветка блока", "Блок под прицелом", "Мир", true)
            .color("Цвет", 0).number("Заливка", 40, 0, 120, 20);
    public static final Module HANDS = new Module("hands", "Настройка рук", "Положение предмета в руке", "Экран", false)
            .number("Вбок", 0, -0.6f, 0.6f, 0.1f).number("Высота", 0, -0.6f, 0.6f, 0.1f)
            .number("Дальше", 0, -0.6f, 0.6f, 0.1f).number("Размер", 1, 0.5f, 1.4f, 0.1f)
            .number("Наклон", 0, -45, 45, 5);
    public static final Module NOTIFY = new Module("notify", "Уведомления", "Убийства, прочность, тотемы", "Экран", true)
            .color("Цвет", 0);

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("claudevisuals.json");
    }

    public static void save() {
        JsonObject root = new JsonObject();
        for (Module m : ALL) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.enabled);
            o.addProperty("x", m.x);
            o.addProperty("y", m.y);
            for (Setting s : m.settings) o.addProperty(s.name, s.value);
            root.add(m.id, o);
        }
        try {
            Files.writeString(file(), GSON.toJson(root));
        } catch (IOException e) {
            System.err.println("[Claude Visuals] не удалось сохранить настройки: " + e);
        }
    }

    public static void load() {
        if (!Files.exists(file())) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
            for (Module m : ALL) {
                if (!root.has(m.id)) continue;
                JsonObject o = root.getAsJsonObject(m.id);
                if (o.has("enabled")) m.enabled = o.get("enabled").getAsBoolean();
                if (o.has("x")) m.x = o.get("x").getAsFloat();
                if (o.has("y")) m.y = o.get("y").getAsFloat();
                for (Setting s : m.settings) {
                    if (o.has(s.name)) s.value = Math.max(s.min, Math.min(s.max, o.get(s.name).getAsFloat()));
                }
            }
        } catch (Exception e) {
            System.err.println("[Claude Visuals] настройки повреждены, беру стандартные: " + e);
        }
    }
}
