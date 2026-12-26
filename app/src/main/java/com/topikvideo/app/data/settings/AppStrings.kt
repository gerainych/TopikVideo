package com.topikvideo.app.data.settings

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Локальные строки интерфейса. Полноценного ресурсного перевода нет:
 * меню, кнопки и вкладки переключаются мгновенно при смене языка.
 */
class AppStrings(private val language: AppLanguage) {

    private fun t(ru: String, en: String, uk: String): String = when (language) {
        AppLanguage.RUSSIAN -> ru
        AppLanguage.ENGLISH -> en
        AppLanguage.UKRAINIAN -> uk
    }

    val search: String get() = t("Поиск", "Search", "Пошук")
    val magnet: String get() = t("Вставить Magnet", "Add Magnet", "Вставити Magnet")
    val settings: String get() = t("Настройки", "Settings", "Налаштування")
    val refresh: String get() = t("Обновить", "Refresh", "Оновити")
    val updating: String get() = t("Обновление…", "Refreshing…", "Оновлення…")
    val retry: String get() = t("Повторить", "Retry", "Повторити")
    val back: String get() = t("Назад", "Back", "Назад")
    val close: String get() = t("Закрыть", "Close", "Закрити")
    val watch: String get() = t("Смотреть", "Watch", "Дивитися")
    val quickWatch: String get() = t("Быстрый просмотр", "Quick watch", "Швидкий перегляд")

    val tabGeneral: String get() = t("Основные", "General", "Основні")
    val tabPlayer: String get() = t("Проигрыватель", "Player", "Програвач")
    val tabNetwork: String get() = t("Сетевые настройки", "Network", "Мережа")

    val checkUpdates: String get() = t("Проверить обновления", "Check for updates", "Перевірити оновлення")
    val sendReport: String get() = t("Отправить отчёт разработчику", "Send report", "Надіслати звіт")
    val interfaceLanguage: String get() = t("Язык интерфейса", "Interface language", "Мова інтерфейсу")
    val interfaceMode: String get() = t("Режим интерфейса", "Interface mode", "Режим інтерфейсу")
    val performance: String get() = t("Производительность", "Performance", "Продуктивність")
    val quality: String get() = t("Качество визуала", "Visual quality", "Якість вигляду")
    val uiScale: String get() = t("Масштаб интерфейса", "UI scale", "Масштаб інтерфейсу")
    val about: String get() = t("О программе", "About", "Про програму")
    val support: String get() = t("Поддержать проект и автора", "Support the project", "Підтримати проєкт")
    val defaultPlayer: String get() = t("Плеер по умолчанию", "Default player", "Плеєр за замовчуванням")
    val audioLanguage: String get() = t("Язык звуковых дорожек", "Audio track language", "Мова звукових доріжок")
    val autoplayNext: String get() = t("Автозапуск следующей серии", "Autoplay next episode", "Автозапуск наступної серії")
    val components: String get() = t("Установка компонентов", "Install components", "Встановлення компонентів")
    val torrentEngine: String get() = t("Торрент-движок", "Torrent engine", "Торрент-рушій")
    val servers: String get() = t("Адреса серверов", "Server addresses", "Адреси серверів")
    val on: String get() = t("Вкл", "On", "Увімк")
    val off: String get() = t("Выкл", "Off", "Вимк")
    val install: String get() = t("Установить", "Install", "Встановити")
    val installed: String get() = t("Установлен", "Installed", "Встановлено")
    val nextEpisode: String get() = t("Запуск следующей серии", "Playing next episode", "Запуск наступної серії")
    val watchNow: String get() = t("Смотреть сейчас", "Watch now", "Дивитися зараз")
    val cancel: String get() = t("Отмена", "Cancel", "Скасувати")
}

val LocalAppStrings = staticCompositionLocalOf { AppStrings(AppLanguage.DEFAULT) }
