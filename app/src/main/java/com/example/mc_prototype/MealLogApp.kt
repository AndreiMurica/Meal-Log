package com.example.mc_prototype

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Application class: Hilt generates the app-wide dependency container from this annotation.
 * Classes marked @AndroidEntryPoint (like MainActivity) get their dependencies from it.
 *
 * It is also WorkManager's [Configuration.Provider], so that workers are built by Hilt.
 */
@HiltAndroidApp
class MealLogApp : Application(), Configuration.Provider {

    /** lateinit: Android creates this class, so Hilt fills the field in instead of the constructor. */
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    /** WorkManager reads this the first time it is used (its automatic start is off in the manifest). */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}
