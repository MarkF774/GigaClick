<p align="center"><img src="docs/banner.png" alt="AutoClicker Pro" width="100%"></p>

<p align="center">
  <a href="../../releases/latest"><b>⬇ Скачать APK / Download APK</b></a> ·
  <img alt="License: MIT" src="https://img.shields.io/badge/license-MIT-8B7CFF">
  <img alt="Android 8+" src="https://img.shields.io/badge/Android-8.0%2B-3DD6F5">
  <img alt="No internet" src="https://img.shields.io/badge/internet-not%20used-3DDC97">
</p>

# AutoClicker Pro

**RU.** Открытый автокликер для Android: тапы, свайпы, мультитач и запись ваших жестов. Работает поверх любого приложения через плавающую панель, которую можно свернуть в кружок. Тёмный интерфейс в стиле «жидкого стекла», русский и английский языки.

**EN.** An open-source auto clicker for Android: taps, swipes, multitouch and gesture recording. Works over any app through a floating panel that collapses into a bubble. Dark "liquid glass" UI, Russian and English.

## Возможности / Features
- До 10 точек: тап и свайп, перетаскивание маркеров прямо на экране / up to 10 points, draggable on-screen markers
- Запись жестов **с точной траекторией** и мультитач (до 10 пальцев) / gesture recording with exact paths and multitouch
- Время нажатия, паузы, сдвиг старта пальцев в группе / hold time, delays, per-finger start offset
- Повторы (∞), задержка старта, остановка по таймеру, скорость ×0.25–4 / repeats, start delay, stop timer, speed
- Разброс координат и времени (человекоподобные касания) / position and timing jitter
- Профили, копирование и вставка через буфер обмена / profiles, copy & paste via clipboard
- Стоп кнопкой громкости, сворачиваемая панель / volume-down stop, collapsible panel
- Без интернета и без сбора данных ([PRIVACY](PRIVACY.md)) / no internet, no data collection

## Установка / Install
1. Откройте [Releases](../../releases/latest) и скачайте `AutoClickerPro-*.apk` / download the APK from Releases.
2. Установите (разрешите установку из браузера/файлов) / install it.
3. Настройки → Специальные возможности → **AutoClicker Pro** → включить / enable the accessibility service.
   На Android 13+ если пункт недоступен: Инфо о приложении → ⋮ → «Разрешить ограниченные настройки».
4. Откройте приложение → «Показать панель» / open the app → "Show panel".

## Сборка / Build
```bash
git clone <this repo> && cd AutoClickerPro
./gradlew :app:assembleDebug        # JDK 17, Android SDK 34
```
APK: `app/build/outputs/apk/debug/app-debug.apk`. Релизы собирает GitHub Actions (**Release APK**), подпись — [docs/SIGNING.md](docs/SIGNING.md).

## Лицензия / License
[MIT](LICENSE). Значки: [Lucide](https://lucide.dev) (ISC), см. [ICONS-LICENSE.txt](ICONS-LICENSE.txt).
