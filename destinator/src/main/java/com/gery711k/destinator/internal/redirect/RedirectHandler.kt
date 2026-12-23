package com.gery711k.destinator.internal.redirect

import com.gery711k.destinator.Destinator
import com.gery711k.destinator.entry.RedirectingDestination

internal class RedirectHandler(private val navigator: Destinator) {

    private var currentRedirection: RedirectingDestination? = null

    fun start(
        destination: RedirectingDestination,
        cleanStack: Boolean,
    ) {
        currentRedirection = destination

        if (cleanStack) {
            navigator.resetTo(destination.initial)
        } else {
            navigator.push(destination.initial)
        }
    }

    fun redirect(): Boolean {
        currentRedirection?.let {
            navigator.replaceTop(it.redirectTo)
            currentRedirection = null

            return true
        }

        return false
    }
}
