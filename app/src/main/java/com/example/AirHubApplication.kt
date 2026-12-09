package com.example

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.example.notifications.NotificationChannels
import com.example.work.UnreadCatchUpScheduler

class AirHubApplication : Application() {

    private var startedActivityCount = 0

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensureCreated(this)
        UnreadCatchUpScheduler.scheduleHourly(this)

        registerActivityLifecycleCallbacks(
            object : ActivityLifecycleCallbacks {
                override fun onActivityStarted(activity: Activity) {
                    startedActivityCount += 1
                    isAppInForeground = startedActivityCount > 0
                }

                override fun onActivityStopped(activity: Activity) {
                    startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                    isAppInForeground = startedActivityCount > 0
                }

                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
                override fun onActivityResumed(activity: Activity) = Unit
                override fun onActivityPaused(activity: Activity) = Unit
                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
                override fun onActivityDestroyed(activity: Activity) = Unit
            },
        )
    }

    companion object {
        @Volatile
        var isAppInForeground: Boolean = false
            private set
    }
}
