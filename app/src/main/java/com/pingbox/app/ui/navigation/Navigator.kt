package com.pingbox.app.ui.navigation

import androidx.navigation3.runtime.NavKey

/**
 * Mengatur perpindahan rute dan back stack secara searah (Unidirectional Data Flow).
 */
class Navigator(val state: NavigationState) {

    fun navigate(route: NavKey) {
        if (route in state.backStacks.keys) {
            state.topLevelRoute = route
        } else {
            val activeStack = state.backStacks[state.topLevelRoute] ?: return
            if (activeStack.lastOrNull() != route) {
                activeStack.add(route)
            }
        }
    }

    fun goBack() {
        val currentStack = state.backStacks[state.topLevelRoute] ?: return
        val currentRoute = currentStack.lastOrNull()

        if (currentRoute == state.topLevelRoute) {
            state.topLevelRoute = state.startRoute
        } else {
            currentStack.removeLastOrNull()
        }
    }
}
