# QChat / TABUpgrade

QChat — Paper-плагин для графического оформления имён в TAB и игровом чате через серверный ресурспак. Поддерживаемая версия: **Paper 1.21.11**, **Minecraft Java 1.21.11**, **Java 21**.

Плагин предоставляет:

- 22 динамических фона ника;
- 12 графических префиксов;
- 15 графических суффиксов;
- редкие серверные glitch-анимации с независимым ритмом для каждого игрока;
- выбор оформления через меню `/qchat`;
- доступ по группам и эффективным правам LuckPerms;
- сохранение выбора по UUID в `players.yml`;
- обновление прав, меню и TAB без переподключения;
- автоматическую совместимость с NEZNAMY/TAB через его официальный API;
- автоматическую совместимость с Paper ChatRenderer и EssentialsXChat;
- текстовый резервный вид, если ресурспак ещё не загрузился;
- точный расчёт ширины ника и позиции курсора.

Моды на клиент устанавливать не нужно.

## Готовая библиотека

Фоны: `admin_red`, `white`, `black`, `gray`, `orange`, `yellow`, `green`, `lime`, `cyan`, `blue`, `dark_blue`, `purple`, `pink`, `crimson`, `void`, `glitch_red`, `glitch_blue`, `glitch_purple`, `silver`, `gold`, `ice`, `toxic`.

Префиксы: `admin`, `crown`, `pentagram`, `star`, `diamond`, `wing`, `skull`, `eye`, `lightning`, `flame`, `glitch`, `void`.

Суффиксы: `heart`, `flame`, `spark`, `star`, `diamond`, `cross`, `glitch`, `glitch_red`, `glitch_blue`, `glitch_purple`, `eye`, `moon`, `void`, `lightning`, `pixel_wing`.

Полный предпросмотр в масштабе 8×: [`docs/cosmetics-preview.png`](docs/cosmetics-preview.png). Таблица кодпоинтов и размеров: [`docs/glyph-map.md`](docs/glyph-map.md).

Анимируются только существующие glitch-варианты: префикс `glitch`, суффиксы `glitch`,
`glitch_red`, `glitch_blue`, `glitch_purple` и фоны `glitch_red`, `glitch_blue`,
`glitch_purple`. Большую часть времени используется спокойный кадр `idle`, затем на
200 мс проходит короткая последовательность `tear → echo → fragment → recovery`.
Таймеры префикса, суффикса и фона независимы; обычная косметика в цикл не попадает.

## Сборка

На Windows:

```powershell
.\gradlew.bat clean build
```

На Linux/macOS:

```bash
./gradlew clean build
```

Команда запускает модульные тесты и создаёт сразу три файла:

```text
build/libs/qtab.jar
build/qchat-resource-pack.zip
build/qchat-resource-pack.sha1
```

ZIP уже имеет правильный корень:

```text
pack.mcmeta
assets/
```

Отдельные задачи:

```powershell
.\gradlew.bat buildResourcePack
.\gradlew.bat hashResourcePack
```

## Установка плагина

1. Скопируйте `build/libs/qtab.jar` в `plugins/` Paper-сервера.
2. Установите LuckPerms 5.x, если нужны группы и автоматическое обновление доступов. Зависимость необязательная: без LuckPerms плагин запустится и будет использовать права Bukkit плюс базовую группу `default`.
   Для форматирования игрового чата можно установить `EssentialsX` и `EssentialsXChat` одной версии; эти плагины также необязательны.
3. Запустите сервер один раз. Появятся конфиги (а `players.yml` будет создан при первом сохранении игрока):

```text
plugins/TABUpgrade/config.yml
plugins/TABUpgrade/backgrounds.yml
plugins/TABUpgrade/prefixes.yml
plugins/TABUpgrade/suffixes.yml
plugins/TABUpgrade/privileges.yml
plugins/TABUpgrade/players.yml
```

4. Настройте доставку ресурспака одним из двух способов ниже.
5. После изменения `server.properties` полностью перезапустите сервер. Конфиги самого плагина можно перечитать командой `/qchat reload`.

При обновлении со старой версией сохраните резервную копию YAML. Стандартные английские названия из предыдущих версий автоматически отображаются по-русски, а ваши собственные `display-name` и `fallback-text` не изменяются. Новые файлы по умолчанию уже полностью русифицированы.

## Ресурспак через server.properties

Это подходит для уже настроенного «серверного ресурспака». Сам Minecraft-сервер всё равно передаёт клиенту **URL**, а клиент скачивает ZIP по HTTP/HTTPS. Paper не раздаёт произвольный локальный ZIP через игровой порт, поэтому файл должен быть доступен по веб-адресу.

Для текущего адреса пример выглядит так:

```properties
resource-pack=http://195.58.152.222:8123/qtab.zip
resource-pack-id=6b3f10f2-4348-40c1-9f72-946668f7e7e1
resource-pack-prompt={"text":"Для отображения QChat требуется ресурспак","color":"yellow"}
resource-pack-sha1=<SHA-1 из build/qchat-resource-pack.sha1>
require-resource-pack=true
```

Важно: должно быть ровно `http://195...`, а не `http://http//195...`. Свойство называется `resource-pack-sha1`, не просто `sha1`. UUID в `resource-pack-id` должен совпадать с `resource-pack.id` в `config.yml`: так QChat не перепутает свой пак с паком другого плагина.

В `plugins/TABUpgrade/config.yml` при таком варианте оставьте:

```yaml
resource-pack:
  enabled: false
```

Не включайте одновременно отправку одного и того же пака через `server.properties` и через плагин.

### Размещение ZIP на Debian

Загрузите собранный `build/qchat-resource-pack.zip` на сервер и сохраните его как:

```text
/home/ejekaka/artemcraft/qtab.zip
```

Проверьте файл и хэш:

```bash
ls -lh /home/ejekaka/artemcraft/qtab.zip
sha1sum /home/ejekaka/artemcraft/qtab.zip
```

Для быстрой проверки веб-раздачи:

```bash
cd /home/ejekaka/artemcraft
python3 -m http.server 8123 --bind 0.0.0.0
```

Эта команда работает только пока открыт терминал. Для постоянного запуска создайте `/etc/systemd/system/qchat-pack.service`:

```ini
[Unit]
Description=QChat resource-pack HTTP server
After=network-online.target

[Service]
Type=simple
User=ejekaka
WorkingDirectory=/home/ejekaka/artemcraft
ExecStart=/usr/bin/python3 -m http.server 8123 --bind 0.0.0.0
Restart=on-failure

[Install]
WantedBy=multi-user.target
```

Затем:

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now qchat-pack
sudo systemctl status qchat-pack
curl -I http://127.0.0.1:8123/qtab.zip
```

Ожидается `HTTP/1.0 200 OK` или `HTTP/1.1 200 OK`. Также проверьте URL с другого компьютера. Если локальный `curl` работает, а внешний нет, откройте TCP-порт 8123 в межсетевом экране и панели хостинга. Для постоянной работы предпочтительнее Caddy или nginx с HTTPS.

## Ресурспак через QChat

Альтернативно плагин может отправлять современный Adventure `ResourcePackRequest`. Уберите URL ресурспака из `server.properties` и настройте:

```yaml
resource-pack:
  enabled: true
  id: "6b3f10f2-4348-40c1-9f72-946668f7e7e1"
  url: "http://195.58.152.222:8123/qtab.zip"
  sha1: "вставьте 40 символов из build/qchat-resource-pack.sha1"
  required: true
  prompt: "<yellow>Для правильного отображения TAB требуется ресурспак.</yellow>"
```

После каждого изменения ZIP нужно заново загрузить файл и заменить SHA-1. Старый хэш нельзя использовать для нового архива.

## Совместимость с NEZNAMY/TAB

QChat автоматически обнаруживает **NEZNAMY/TAB 6.1.2** на том же Paper-сервере. Дополнительный заполнитель и ручная правка `groups.yml` не нужны.

Когда в TAB включён `tablist-name-formatting`, QChat передаёт ему уже собранную строку целиком через официальный API:

```text
TAB tabprefix = ""
TAB customtabname = полный Component QChat
TAB tabsuffix = ""
```

Это важно: QChat уже содержит собственные префикс, динамический фон и суффикс, поэтому дополнительные `tabprefix`/`tabsuffix` TAB нарушили бы рассчитанную ширину. Сортировка, верхний и нижний колонтитулы, таблица результатов, задержка и надписи над игроками TAB продолжают работать независимо.

Рекомендуемая часть `plugins/TAB/config.yml`:

```yaml
tablist-name-formatting:
  enabled: true
  disable-condition: ''

components:
  minimessage-support: true
```

QChat ждёт асинхронный `PlayerLoadEvent` TAB и автоматически повторно применяет оформление после `/tab reload`. Если форматирование имён в TAB выключено, QChat возвращается к обычному Paper `playerListName(Component)`. Состояние можно проверить командой `/qchat debug <игрок>` в строке `Способ вывода имени`.

Интеграция работает, когда TAB установлен непосредственно на этом Paper-сервере. Если TAB установлен только на Velocity/BungeeCord, его Java API недоступен серверному QChat — для такой архитектуры потребуется отдельный связующий модуль на прокси.

## Чат и EssentialsXChat

QChat автоматически добавляет выбранные фон, префикс и суффикс к имени отправителя в современном Paper-чате. Без EssentialsX сохраняется стандартный формат Paper. При установленном **EssentialsXChat 2.22.0** QChat оборачивает его готовый `ChatRenderer`, поэтому продолжают работать:

- обычные и групповые форматы EssentialsXChat;
- локальный чат, shout/question и фильтрация получателей;
- ники EssentialsX, цвета и форматирование сообщения;
- ограничения, mute, стоимость сообщений и другие обработчики EssentialsX.

QChat меняет только компонент `{DISPLAYNAME}` и не формирует всё сообщение заново. Поэтому формат Essentials должен содержать `{DISPLAYNAME}`. Например:

```yaml
chat:
  format: '<{DISPLAYNAME}> {MESSAGE}'
  paper-chat-events: true
```

`paper-chat-events: true` включён в EssentialsX 2.22.0 по умолчанию. После его изменения требуется полный перезапуск сервера. Legacy-режим `false` использует строковый `AsyncPlayerChatEvent`, который не сохраняет custom-font компоненты ресурспака.

В конфиге QChat вывод можно отключить независимо от TAB:

```yaml
chat:
  enabled: true
```

Оформление выбирается для каждого получателя отдельно: игрок с успешно загруженным ресурспаком видит графику, а консоль или клиент без пака — безопасный текстовый вариант. В чате используется статический `idle`-кадр glitch-косметики, поскольку уже отправленную строку Minecraft переанимировать не может.

Чтобы фон не менял ширину из-за внешнего `bold` или нестандартного шрифта Essentials, текст внутри выбранного фона всегда выводится обычным шрифтом Minecraft и цветом `text-color` этого фона. Без фона и в текстовом резервном варианте компонент ника Essentials сохраняется.

## LuckPerms и привилегии

Цепочка разрешений устроена так:

```text
Группы и эффективные права LuckPerms
    -> объединённый набор доступной косметики
    -> выбор игрока в /qchat
    -> серверная валидация
    -> ResolvedTabStyle
    -> отрисовка TAB
```

Примерные роли `default`, `vip`, `premium`, `admin` находятся в `privileges.yml`. Их названия не зашиты в Java: можно добавлять свои роли, группы, приоритеты, стандартные варианты и наборы доступной косметики.

```yaml
privileges:
  admin:
    display-name: "Администратор"
    priority: 100
    luckperms-groups: ["admin"]
    defaults:
      background: "admin_red"
      prefix: "admin"
      suffix: "none"
    unlocks:
      backgrounds: ["admin_red", "white", "gold"]
      prefixes: ["admin", "crown", "pentagram"]
      suffixes: ["flame", "glitch_red"]
```

Выдать группу:

```text
/lp user Test parent add admin
```

Выдать отдельную косметику через право:

```text
/lp user Test permission set qchat.background.white true
/lp user Test permission set qchat.prefix.pentagram true
/lp user Test permission set qchat.suffix.glitch_purple true
```

Каждая из 49 косметик содержит отдельное уникальное право в соответствующем YAML:

```text
qchat.background.<id>  # 22 фона
qchat.prefix.<id>      # 12 префиксов
qchat.suffix.<id>      # 15 суффиксов
```

Также зарегистрированы групповые узлы `qchat.background.*`, `qchat.prefix.*`, `qchat.suffix.*` и `qchat.cosmetics.*`. Пустое или повторно использованное право теперь считается ошибкой конфигурации.

Доступ разрешён, если элемент открыт подходящей привилегией **или** его эффективное право равно `true`. Наследование рассчитывается через API LuckPerms. Доступы всех совпавших ролей объединяются, а роль с максимальным `priority` используется для названия, стандартного выбора и резервного варианта.

Настоящий Bukkit OP всегда получает доступ ко всем фонам, префиксам и суффиксам, даже если LuckPerms не выдал ему отдельные узлы. Изменение `/op` или `/deop` подхватывается автоматически без переподключения.

Изменения игрока, группы и контекста отслеживаются через события LuckPerms. После добавления или снятия роли без переподключения пересчитываются права, проверяется сохранённый выбор, недоступные элементы заменяются допустимым стандартным вариантом или `none`, обновляются TAB и открытое меню.

## GUI и команды

```text
/qchat
/qchat <игрок>
/qchat animations [on|off]
/qchat reload
/qchat refresh [игрок]
/qchat debug <игрок>
/qchat debugstyle <фон> <префикс> <суффикс>
```

- `/qchat` открывает собственное меню «Префиксы / Фоны / Суффиксы».
- `/qchat <игрок>` открывает администратору меню указанного онлайн-игрока; выбранное оформление сохраняется и применяется именно цели.
- `/qchat animations [on|off]` включает или отключает анимацию для себя; выбранная glitch-косметика при этом сохраняется и остаётся на кадре `idle`.
- Для изменения другого игрока требуется `qchat.admin` или статус OP. Доступность каждого элемента всё равно определяется правами целевого игрока.
- Статусы `ДОСТУПНО`, `ВЫБРАНО` и `ЗАБЛОКИРОВАНО` имеют разное оформление.
- `gui.show-locked-cosmetics: false` полностью скрывает заблокированные элементы.
- Выбор повторно проверяется на сервере и применяется сразу.
- `debugstyle` временно применяет комбинацию вызывающему игроку без сохранения, до выхода, перезагрузки или обычного выбора.

Права команд:

```text
qchat.use    # собственное меню; по умолчанию: true
qchat.admin  # управление другими игроками и административные команды; по умолчанию: op
qchat.cosmetics.*  # все 49 элементов
qchat.background.* # все фоны
qchat.prefix.*     # все префиксы
qchat.suffix.*     # все суффиксы
```

Старый псевдоним `/customtab` сохранён для административных подкоманд.

Примеры визуальной проверки:

```text
/qchat debugstyle white pentagram glitch_purple
/qchat debugstyle admin_red admin none
/qchat debugstyle glitch_purple glitch glitch_red
/qchat debugstyle gold crown star
/qchat debugstyle void eye void
```

## Хранение выбора

Выбор и пользовательский переключатель анимаций хранятся по UUID в `plugins/TABUpgrade/players.yml`. Запись выполняется через временный файл и атомарное перемещение, когда это поддерживает файловая система. Имя игрока не используется как ключ. Изменять вручную ID заблокированной косметики бесполезно: при загрузке и перед отрисовкой выбранное значение проверяется заново. Старые записи без поля `animations` автоматически считаются включёнными.

## Модель отрисовки

`texture-width` — ширина видимых пикселей PNG. `advance-width` — реальное перемещение курсора Minecraft после растрового символа. Для сгенерированных префиксов и суффиксов:

```text
advance-width = texture-width + 1
```

Для фона это лишнее перемещение компенсируется пробельным символом `-1px` после **каждой** границы и секции. Поэтому логические сегменты 1, 2, 4, 8, 16, 32, 64 занимают ровно заявленную ширину и соединяются без накопления зазора.

Пусть:

```text
T = pixel width ника
L = left padding
R = right padding
B = T + L + R
```

Последовательность курсора:

```text
символ префикса -> отступ
символы фона:       0 -> B
отрицательный пробел: B -> 0
левый отступ:       0 -> L
ник:                L -> L + T
возврат курсора:    L + T -> B
отступ -> символ суффикса
```

Таким образом перед suffix курсор всегда находится точно в конце фона. `Kaufmoo`, `The_Trap`, `iiiiiiii` и `WWWWWWWW` получают разные математически корректные ширины. Темы `white`, `yellow`, `lime`, `toxic`, `silver` и `gold` теперь используют белый цвет ника, как и `admin_red`.

Каждый анимированный кадр имеет ту же ширину текстуры, высоту, alpha-геометрию и
`advance-width`, что и `idle`. Планировщик меняет только glyph графического элемента и
перерисовывает только игрока, у которого наступил переход кадра; ник, padding и позиция
курсора не пересчитываются и не двигаются. При ошибке метаданных используется статический
glyph и один раз записывается предупреждение в лог.

Параметры `ascent: 8` и `height: 10` едины для библиотеки и задают вертикальное выравнивание bitmap. Положительные/отрицательные перемещения реализованы современным font provider типа `space` в `qchat:spaces`.

## Конфигурационные файлы

- `config.yml` — период обновления, чат, глобальные отступы, меню, ресурспак и пробельные символы;
- `backgrounds.yml` — границы и сегменты, логические размеры, отступы, цвет текста и право;
- `prefixes.yml` — PNG и символ, размеры текстуры и смещения, высота, отступ и резервный текст;
- `suffixes.yml` — те же параметры для правой модели;
- `privileges.yml` — группы LuckPerms, приоритеты, стандартные варианты и доступы;
- `players.yml` — пользовательский выбор и переключатель анимаций, создаётся автоматически.

При запуске и перезагрузке реестры проверяют повторяющиеся ID, символы и права, ключи шрифтов, размеры, обязательные степени двойки, цвета и ссылки привилегий на неизвестную косметику. При ошибке серверный лог содержит конкретное проблемное поле.

Инструкция по созданию своих тем: [`docs/creating-cosmetics.md`](docs/creating-cosmetics.md).

## Диагностика

- Текст вида `[Пустота] Kaufmoo C` означает безопасный резервный вид: QChat ещё не подтвердил состояние ресурспака. В актуальной сборке `/qchat debug <игрок>` показывает `статус-клиента` и `графика`. Для пака из `server.properties` нормальный результат после переподключения: `статус-клиента=успешно загружен, графика=включена`.
- Если установлен NEZNAMY/TAB, `/qchat debug <игрок>` должен показывать `Способ вывода имени: NEZNAMY/TAB API (активен)`. Состояние `ожидание загрузки игрока` обычно исчезает после асинхронной загрузки; проверьте `tablist-name-formatting.enabled: true`.
- Для EssentialsXChat строка `Вывод имени в чате` должна показывать `EssentialsXChat (Paper ChatRenderer), снимок=готов`. Если косметики нет, проверьте `{DISPLAYNAME}` и `chat.paper-chat-events: true` в `plugins/Essentials/config.yml`.
- Квадраты вместо графики: клиент не загрузил пак, ZIP имеет неверный корень, либо namespace/font key не совпадает.
- Пак не скачивается: проверьте URL извне, `curl -I`, порт хостинга и отсутствие `http://http//`.
- `Failed to connect` на 8123: HTTP-процесс не запущен или завершился вместе с SSH-сессией.
- `Hash mismatch`: загрузите именно новый `build/qchat-resource-pack.zip` и скопируйте новый SHA-1.
- Клиент использует старую графику: перепроверьте SHA-1, удалите кэш server-resource-packs клиента и переподключитесь.
- Сдвиг/шов: сравните `texture-width`, `advance-width` и кодпоинты с `docs/glyph-map.md`.
- `/qchat debug <игрок>` выводит привилегию, данные текстуры и символа, ширину ника, отступы, сегменты, отрицательный сдвиг, состояния glitch-анимации и итоговую ширину.

Для проверки исходных PNG и font JSON можно повторно запустить генератор (нужен Python 3 и Pillow):

```powershell
py -3 -m pip install Pillow
py -3 tools/generate_assets.py
```

Генератор детерминированно пересоздаёт библиотеку, таблицу символов и изображение предпросмотра.
