package com.gery711k.destinator.deeplink

import android.content.Intent
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.deeplink.DeepLinkRequest
import androidx.navigation3.runtime.deeplink.invoke

class DeeplinkResolver(
    val registry: DeeplinkRegistry
) {

    fun resolve(intent: Intent): NavKey? = registry.find(DeepLinkRequest(intent))?.key
}
