
package com.example.illumisync_test

import android.app.Activity
import android.content.Intent
import android.view.View
import android.view.animation.DecelerateInterpolator

object PageNavigation {

    fun open(activity: Activity, destination: Class<*>) {
        if (activity.javaClass == destination) return

        val intent = Intent(activity, destination)

        activity.startActivity(intent)
        activity.overridePendingTransition(0, 0)
    }

    fun animatePageContent(activity: Activity) {
        val page = activity.findViewById<View>(R.id.pageContent)
            ?: return

        page.animate().cancel()
        page.alpha = 0f
        page.translationX = 70f

        page.animate()
            .alpha(1f)
            .translationX(0f)
            .setDuration(400L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }
}
