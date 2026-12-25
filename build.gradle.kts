// TopikVideo — корневой build-скрипт.
// Плагины объявлены здесь и применяются в модулях (:app).
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
}
