package com.example.routewise.ui

// Keep the persisted values stable for state saved by previous app versions.
internal enum class RoutePage(val savedValue: String) {
    EDIT("edit"),
    COMPARE("compare"),
    STEPS("steps"),
    MAP("map");

    companion object {
        fun fromSavedValue(value: String): RoutePage = entries.firstOrNull { it.savedValue == value } ?: EDIT
    }
}
