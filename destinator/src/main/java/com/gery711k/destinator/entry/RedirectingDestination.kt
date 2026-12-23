package com.gery711k.destinator.entry

import androidx.navigation3.runtime.NavKey


class RedirectingDestination(
    internal val initial: NavKey,
    internal val redirectTo: NavKey
)
