package com.gery711k.destinator.entry

import androidx.navigation3.runtime.NavKey
import com.gery711k.destinator.Destinator

/**
 * Model representing a redirection flow containing an [initial] destination
 * and a pending [redirectTo] destination.
 *
 * Used with [Destinator.redirected] and [Destinator.redirect].
 *
 * @property initial The initial destination screen where the user lands during redirection.
 * @property redirectTo The ultimate target destination to redirect to upon completion.
 */
class RedirectingDestination(
    internal val initial: NavKey,
    internal val redirectTo: NavKey
)
