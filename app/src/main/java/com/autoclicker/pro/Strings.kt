package com.autoclicker.pro

object S {
    private val ru = mapOf(
        "tab_home" to "Главная", "tab_steps" to "Действия", "tab_settings" to "Настройки",
        "status" to "Статус", "acc_on" to "Служба доступности включена", "acc_off" to "Нужно включить службу доступности",
        "enable" to "Включить в настройках", "show_panel" to "Показать плавающую панель", "hide_panel" to "Скрыть панель",
        "how" to "Как пользоваться",
        "how_text" to "1. Включите службу доступности (Установленные службы → AutoClicker Pro).\n2. Нажмите «Показать панель» — поверх любого приложения появится панель.\n3. ＋ добавляет тап, ⇢ — свайп. Перетащите точку куда нужно, долгое нажатие — удалить.\n4. ▶ запуск, ■ стоп (или кнопка громкости вниз).\n5. ● запись: делайте касания в нужном приложении — они сохранятся в новый профиль.\n6. Точные значения, задержки и параметры — на вкладке «Действия».",
        "active_profile" to "Активный профиль", "profile" to "Профиль", "rename" to "Переименовать",
        "params" to "Параметры запуска", "loops" to "Повторов (0 = ∞)", "stop_after" to "Стоп через, сек (0 = выкл)",
        "start_delay" to "Старт через, мс", "loop_pause" to "Пауза между циклами, мс",
        "speed" to "Скорость", "jitter" to "Разброс координат", "tjitter" to "Разброс времени",
        "steps" to "Действия", "no_steps" to "Пока пусто. Добавьте точки здесь или на плавающей панели.",
        "add_tap" to "＋ Тап", "add_swipe" to "⇢ Свайп", "tap" to "Тап", "swipe" to "Свайп",
        "with_prev" to "С предыдущим", "duration" to "Длит., мс", "delay" to "Пауза, мс",
        "language" to "Язык", "theme" to "Тема", "theme_sys" to "Система", "theme_light" to "Светлая", "theme_dark" to "Тёмная",
        "amoled" to "AMOLED чёрный", "accent" to "Акцентный цвет",
        "panel" to "Панель и управление", "opacity" to "Прозрачность панели", "haptic" to "Вибро-отклик",
        "vol_stop" to "Стоп кнопкой громкости вниз", "pass_through" to "При записи пропускать касания в приложение",
        "about" to "Лимиты",
        "limits" to "До 10 точек вручную; до 10 одновременных касаний в группе («С предыдущим»); запись до 100 действий. Если точка под панелью — сдвиньте панель.",
        "limit" to "Максимум 10 точек", "rec_saved" to "Запись сохранена в новый профиль",
        "copied" to "Профиль скопирован", "pasted" to "Профиль вставлен", "paste_err" to "В буфере нет профиля",
        "no_steps_run" to "Нет действий для запуска",
    )
    private val en = mapOf(
        "tab_home" to "Home", "tab_steps" to "Actions", "tab_settings" to "Settings",
        "status" to "Status", "acc_on" to "Accessibility service is on", "acc_off" to "Accessibility service must be enabled",
        "enable" to "Enable in settings", "show_panel" to "Show floating panel", "hide_panel" to "Hide panel",
        "how" to "How to use",
        "how_text" to "1. Enable the accessibility service (Installed services → AutoClicker Pro).\n2. Tap “Show panel” — a panel appears over any app.\n3. ＋ adds a tap, ⇢ a swipe. Drag points where needed, long-press to delete.\n4. ▶ start, ■ stop (or Volume Down).\n5. ● record: tap inside the target app — it's saved as a new profile.\n6. Exact values, delays and options are on the “Actions” tab.",
        "active_profile" to "Active profile", "profile" to "Profile", "rename" to "Rename",
        "params" to "Run options", "loops" to "Repeats (0 = ∞)", "stop_after" to "Stop after, s (0 = off)",
        "start_delay" to "Start delay, ms", "loop_pause" to "Pause between loops, ms",
        "speed" to "Speed", "jitter" to "Position jitter", "tjitter" to "Timing jitter",
        "steps" to "Actions", "no_steps" to "Empty. Add points here or from the floating panel.",
        "add_tap" to "＋ Tap", "add_swipe" to "⇢ Swipe", "tap" to "Tap", "swipe" to "Swipe",
        "with_prev" to "With previous", "duration" to "Hold, ms", "delay" to "Delay, ms",
        "language" to "Language", "theme" to "Theme", "theme_sys" to "System", "theme_light" to "Light", "theme_dark" to "Dark",
        "amoled" to "AMOLED black", "accent" to "Accent color",
        "panel" to "Panel & controls", "opacity" to "Panel opacity", "haptic" to "Haptic feedback",
        "vol_stop" to "Stop with Volume Down", "pass_through" to "Pass touches to the app while recording",
        "about" to "Limits",
        "limits" to "Up to 10 points manually; up to 10 simultaneous touches per group (“With previous”); recording up to 100 actions. If a point is under the panel, move the panel.",
        "limit" to "Max 10 points", "rec_saved" to "Recording saved as a new profile",
        "copied" to "Profile copied", "pasted" to "Profile pasted", "paste_err" to "No profile in clipboard",
        "no_steps_run" to "No actions to run",
    )

    fun t(k: String): String = (if (Store.settings.lang == "ru") ru else en)[k] ?: k
}
