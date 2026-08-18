# Создание косметики QChat

Это руководство описывает фактическую структуру проекта. Готовые PNG и JSON-шрифты находятся в `resource-pack/`, серверные определения — в `src/main/resources/`, а исходником программно создаваемой графики служит `tools/generate_assets.py`.

## Что где находится

```text
tools/generate_assets.py

resource-pack/
├── pack.mcmeta
└── assets/qchat/
    ├── font/
    │   ├── backgrounds.json
    │   ├── models.json
    │   └── spaces.json
    └── textures/font/
        ├── backgrounds/<background-id>/{left,1,2,4,8,16,32,64,right}.png
        ├── prefixes/<prefix-id>.png
        └── suffixes/<suffix-id>.png

src/main/resources/
├── backgrounds.yml
├── prefixes.yml
├── suffixes.yml
├── privileges.yml
└── config.yml

docs/
├── glyph-map.md
├── cosmetics-preview.png
└── creating-cosmetics.md
```

`resource-pack/assets/custom/` оставлен для совместимости со старой системой. Новые cosmetics добавляйте в namespace `qchat`.

## Общий контракт bitmap glyph

Для текущего renderer действуют фиксированные параметры:

- PNG имеет высоту ровно `10` пикселей и режим RGBA;
- в font JSON используются `height: 10` и `ascent: 8`;
- геометрия рисуется только по целочисленной сетке, без interpolation и antialiasing;
- внешний фон PNG прозрачный, но joining-края background-сегментов непрозрачны;
- последний столбец PNG должен содержать хотя бы один непрозрачный пиксель;
- ID начинается с `[a-z0-9]` и далее содержит только `a-z`, цифры, `_`, `.`, `-`;
- ID `none` зарезервирован и не должен объявляться в YAML.

При таком контракте Minecraft даёт bitmap шириной `W` сырой cursor advance `W + 1`.

### `texture-width` и `advance-width`

Это разные величины:

```text
texture-width = фактическая ширина PNG/ink, W
advance-width = перемещение курсора Minecraft, W + 1
```

Например, для `13×10` PNG:

```yaml
texture-width: 13
advance-width: 14
```

Prefix и suffix используют сырой `advance-width`. Background работает иначе: после каждой cap/segment glyph renderer добавляет корректирующий space. Для сгенерированных частей raw advance равен `W + 1`, logical width равен `W`, поэтому correction всегда `-1`.

Не добавляйте прозрачный пустой столбец справа «для отступа»: Minecraft определяет ширину по последнему ink-пикселю. Отступ задаётся через `advance-width`, `gap-before`, `gap-after` и `rendering.*-gap`.

## Распределение glyph codepoints

Актуальная полная таблица находится в `docs/glyph-map.md`. Сейчас зарезервированы:

| Диапазон | Назначение |
|---|---|
| `U+E100–U+E1C5` | 22 background family по 9 glyph |
| `U+E200–U+E207` | positive spaces `1…128` |
| `U+E210–U+E217` | negative spaces `-1…-128` |
| `U+E300–U+E30B` | prefixes |
| `U+E400–U+E40E` | suffixes |

Следующие свободные позиции при текущем состоянии:

- background: `U+E1C6–U+E1CE` для следующего полного набора из 9 частей;
- prefix: `U+E30C`;
- suffix: `U+E40F`.

Списки `THEMES`, `PREFIX_NAMES` и `SUFFIX_NAMES` в generator определяют allocation по индексу. Новые элементы добавляйте **только в конец** соответствующего списка. Вставка в середину или перестановка существующих записей изменит их glyph и сломает уже развёрнутые конфиги/resource pack.

После любого изменения запустите generator и возьмите окончательные codepoints и размеры из заново созданного `docs/glyph-map.md`. Не назначайте PUA «на глаз» и не используйте диапазоны spaces для bitmap.

## Новый prefix

Ниже используется пример `comet`.

1. В `tools/generate_assets.py` добавьте `"comet"` в конец `PREFIX_NAMES`.
2. Реализуйте функцию, возвращающую RGBA-изображение высотой `TEXTURE_HEIGHT`.
3. Добавьте функцию в `makers` внутри `make_prefix`.
4. Запустите generator.
5. Добавьте серверное определение в `src/main/resources/prefixes.yml`.
6. Добавьте unlock в `privileges.yml` или выдайте permission через LuckPerms.

Минимальный пример функции:

```python
def make_comet(width: int = 14) -> Image.Image:
    img = Image.new("RGBA", (width, TEXTURE_HEIGHT), TRANSPARENT)
    draw = ImageDraw.Draw(img)
    outline = color("#10243a")
    cyan = color("#26d9ff")
    white = color("#e8ffff")
    draw.polygon(((0, 4), (4, 2), (8, 0), (7, 3),
                  (13, 4), (7, 5), (8, 9), (4, 7)), fill=outline)
    draw.polygon(((2, 4), (6, 3), (8, 2), (7, 4),
                  (11, 4), (7, 5), (8, 7), (6, 6)), fill=cyan)
    draw.point((8, 3), fill=white)
    return crop_horizontal(img)
```

Регистрация:

```python
PREFIX_NAMES = (
    # существующие ID не перемещать
    ...,
    "comet",
)

def make_prefix(name: str) -> Image.Image:
    makers = {
        # существующие makers
        "comet": make_comet,
    }
    return makers[name]()
```

После генерации появятся:

```text
resource-pack/assets/qchat/textures/font/prefixes/comet.png
```

и provider в `resource-pack/assets/qchat/font/models.json`. Если итоговый PNG остался `14×10`, запись в `prefixes.yml` выглядит так:

```yaml
prefixes:
  comet:
    display-name: "Comet"
    permission: "qchat.prefix.comet"
    font: "qchat:models"
    glyph: "\\uE30C"
    texture: "qchat:font/prefixes/comet.png"
    texture-width: 14
    advance-width: 15
    ascent: 8
    height: 10
    gui-material: "FIREWORK_STAR"
    fallback-text: "[Comet]"
```

Не копируйте `14/15` из примера, если изменили рисунок. Используйте значения из `docs/glyph-map.md`.

`gap-after` можно не указывать — тогда применяется `rendering.prefix-gap` из `config.yml`. Явное `gap-after: 0` означает отсутствие gap; положительное число переопределяет global value.

## Новый suffix

Процедура та же, но ID добавляется в конец `SUFFIX_NAMES`, maker — в `make_suffix`, а конфигурация — в `suffixes.yml`.

Для примера `rune` следующая свободная позиция сейчас `U+E40F`. После добавления maker и запуска generator проверьте фактический размер, затем добавьте:

```yaml
suffixes:
  rune:
    display-name: "Rune"
    permission: "qchat.suffix.rune"
    font: "qchat:models"
    glyph: "\\uE40F"
    texture: "qchat:font/suffixes/rune.png"
    texture-width: 9       # заменить фактическим значением из glyph-map.md
    advance-width: 10     # texture-width + 1
    ascent: 8
    height: 10
    gui-material: "AMETHYST_SHARD"
    fallback-text: "*"
```

Для suffix наследуемый отступ задаёт `rendering.suffix-gap`. Не указывайте `gap-before`, чтобы наследовать global value; используйте явный `0`, только если suffix должен касаться предыдущего элемента.

## Новый dynamic background

Background состоит из девяти PNG:

```text
left.png
1.png
2.png
4.png
8.png
16.png
32.png
64.png
right.png
```

`left` и `right` — внешние caps. Числовые файлы — body-сегменты с logical widths `1, 2, 4, 8, 16, 32, 64`. Набор позволяет точно собрать любую ширину binary decomposition.

### 1. Добавление темы в generator

Добавьте новую `Theme` в конец `THEMES`. Пример использует уже поддерживаемые pattern и shape:

```python
Theme(
    "nebula", "Nebula", "premium", "void",
    "#080316", "#241044", "#6730a0", "#100721",
    "#d14cff", "void", "#ffffff",
),
```

Если нужен новый pattern, добавьте отдельную ветку в `decorate_background`. Для новой формы cap добавьте обработку в `clip_cap`. Pattern не должен делать joining edges прозрачными и не должен ухудшать читаемость ника.

После запуска generator каталог создаётся автоматически:

```text
resource-pack/assets/qchat/textures/font/backgrounds/nebula/
```

Также в `backgrounds.json` появятся девять bitmap providers. При текущей карте следующий набор будет:

| Часть | Glyph |
|---|---|
| left | `U+E1C6` |
| 1 | `U+E1C7` |
| 2 | `U+E1C8` |
| 4 | `U+E1C9` |
| 8 | `U+E1CA` |
| 16 | `U+E1CB` |
| 32 | `U+E1CC` |
| 64 | `U+E1CD` |
| right | `U+E1CE` |

Всегда сверяйте эту таблицу с regenerated `docs/glyph-map.md`.

### 2. Серверное определение

Добавьте в `src/main/resources/backgrounds.yml`:

```yaml
backgrounds:
  nebula:
    display-name: "Nebula"
    permission: "qchat.background.nebula"
    font: "qchat:backgrounds"
    texture-root: "qchat:font/backgrounds/nebula"
    ascent: 8
    height: 10
    left: "\\uE1C6"
    left-width: 3
    segments:
      1: "\\uE1C7"
      2: "\\uE1C8"
      4: "\\uE1C9"
      8: "\\uE1CA"
      16: "\\uE1CB"
      32: "\\uE1CC"
      64: "\\uE1CD"
    right: "\\uE1CE"
    right-width: 3
    padding: { left: 5, right: 5 }
    text-color: "#FFFFFF"
    gui-material: "ENDER_EYE"
```

Runtime рассчитывает:

```text
target background width = nickname pixel width + left padding + right padding
body width = target width - left cap width - right cap width
```

Для стандартных значений это:

```text
target = textWidth + 5 + 5
body = target - 3 - 3 = textWidth + 4
```

Текст начинается на позиции `5` от левого края фона. После ника renderer восстанавливает курсор на оставшиеся `5` пикселей. Не подменяйте padding увеличением PNG и не включайте caps второй раз в `padding`.

## Font JSON

Generator формирует JSON автоматически:

- backgrounds — `resource-pack/assets/qchat/font/backgrounds.json`;
- prefix и suffix — `resource-pack/assets/qchat/font/models.json`;
- cursor spaces — `resource-pack/assets/qchat/font/spaces.json`.

Пример model provider:

```json
{
  "type": "bitmap",
  "file": "qchat:font/prefixes/comet.png",
  "ascent": 8,
  "height": 10,
  "chars": ["\uE30C"]
}
```

В JSON используется один JSON escape `\uE30C`. В YAML проекта записано `"\\uE30C"`: YAML сначала превращает двойной backslash в literal `\uE30C`, после чего `ConfigManager` преобразует его в один Unicode codepoint.

Не редактируйте generated font JSON отдельно от generator: следующий запуск перезапишет ваши изменения.

## Permission и privilege

У cosmetic желательно задать explicit permission:

```text
qchat.background.<id>
qchat.prefix.<id>
qchat.suffix.<id>
```

Доступ открывается по условию OR:

- cosmetic ID присутствует в `unlocks` любой подходящей роли из `privileges.yml`; или
- effective LuckPerms permission игрока совпадает с `permission` cosmetic.

Пример добавления новых элементов в роль `premium`:

```yaml
privileges:
  premium:
    # остальные поля роли
    unlocks:
      backgrounds: ["white", "gold", "nebula"]
      prefixes: ["pentagram", "comet"]
      suffixes: ["glitch_purple", "rune"]
```

Либо выдайте право напрямую:

```text
/lp group premium permission set qchat.background.nebula true
/lp group premium permission set qchat.prefix.comet true
/lp group premium permission set qchat.suffix.rune true
```

Если cosmetic выбран как `defaults.background`, `defaults.prefix` или `defaults.suffix`, он должен одновременно быть доступен этой роли через `unlocks` или effective permission. Иначе runtime безопасно заменит его на `none`.

После изменения серверных YAML выполните:

```text
/qchat reload
```

Registry отклонит duplicate ID/glyph, некорректный width/font/permission, пропущенный background segment и неизвестные privilege references. Проверяйте консоль сервера, если reload завершился ошибкой.

## Запуск generator

На Windows из корня repository:

```powershell
py -3 -m pip install Pillow
py -3 tools\generate_assets.py
```

На Linux/macOS:

```bash
python3 -m pip install Pillow
python3 tools/generate_assets.py
```

Generator перезаписывает известные PNG, три font JSON, `resource-pack/pack.mcmeta`, `docs/glyph-map.md` и `docs/cosmetics-preview.png`. Серверные `backgrounds.yml`, `prefixes.yml`, `suffixes.yml` и `privileges.yml` он не изменяет — их нужно синхронизировать вручную.

Успешный текущий результат сообщает:

```text
Generated 22 backgrounds (198 PNGs), 12 prefixes, 15 suffixes, three fonts, and an 8x preview.
```

После добавления cosmetic числа увеличатся.

## Сборка resource pack и SHA-1

Точная Gradle task называется `buildResourcePack`:

```powershell
.\gradlew.bat buildResourcePack
```

Она создаёт:

```text
build/qchat-resource-pack.zip
```

ZIP получает правильный root:

```text
pack.mcmeta
assets/
```

Каталог `resource-pack/reference/` и документация в ZIP не включаются.

Task `hashResourcePack` зависит от `buildResourcePack`, поэтому одной команды достаточно для ZIP и SHA-1:

```powershell
.\gradlew.bat hashResourcePack
Get-Content .\build\qchat-resource-pack.sha1
```

Результат:

```text
build/qchat-resource-pack.zip
build/qchat-resource-pack.sha1
```

Полная проверка проекта также собирает pack и hash:

```powershell
.\gradlew.bat clean build
```

Unix-варианты используют `./gradlew` вместо `.\gradlew.bat`.

Для независимой сверки SHA-1 в PowerShell:

```powershell
(Get-FileHash .\build\qchat-resource-pack.zip -Algorithm SHA1).Hash.ToLowerInvariant()
```

Опубликуйте новый ZIP по прямому HTTP(S)-URL и замените старый SHA-1. Если pack отправляет сам плагин (`resource-pack.enabled: true`), меняйте deployed `plugins/TABUpgrade/config.yml`. Файл `src/main/resources/config.yml` — default, копируемый при установке; его изменение само по себе не заменяет уже существующий серверный config.

Если `resource-pack.enabled: false`, pack должен отправляться через `server.properties`; тогда обновите там `resource-pack` и `resource-pack-sha1`. Не включайте одновременно два независимых отправителя pack.

## Визуальная и runtime-проверка

1. Откройте `docs/cosmetics-preview.png`. Это 8× nearest-neighbor sheet размером `4480×3840`.
2. Проверьте новый prefix/suffix: силуэт, последний ink-столбец, отсутствие размытия и выходов за 10px height.
3. Проверьте background на всех четырёх примерах: `Kaufmoo`, `The_Trap`, `WWWWWW`, `iiiiiiii`.
4. Убедитесь, что у ника видимы `5px` padding с обеих сторон, а между segments нет holes или overlap.
5. Выполните `.\gradlew.bat clean build`; все tests должны пройти.
6. Разместите `build/qchat-resource-pack.zip`, обновите SHA-1 и переподключите клиент.
7. Выдайте тестовый permission/роль и откройте `/qchat`.
8. Для диагностики выполните `/qchat debug <игрок>`; команда показывает glyph, texture width, advance width, background width, decomposition и final cursor math.
9. При необходимости временно проверьте комбинацию командой `/qchat debugstyle <background> <prefix> <suffix>` с permission `qchat.admin`.

Финальный checklist:

- glyph уникален и находится в правильном PUA-диапазоне;
- новый ID добавлен в конец generator-списка;
- PNG имеет RGBA, `height=10`, бинарный alpha и crisp pixels;
- `texture-width` совпадает с PNG/ink width;
- `advance-width = texture-width + 1` для prefix/suffix;
- все девять частей background существуют;
- font JSON содержит provider с тем же glyph и texture path;
- YAML использует тот же ID, glyph, font и размеры;
- cosmetic разблокирован privilege или permission;
- preview, build, tests, ZIP root и SHA-1 проверены.
