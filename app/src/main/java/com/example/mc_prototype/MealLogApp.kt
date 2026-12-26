package com.example.mc_prototype

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Application class: Hilt generates the app-wide dependency container from this annotation.
 * Classes marked @AndroidEntryPoint (like MainActivity) get their dependencies from it.
 */
@HiltAndroidApp
class MealLogApp : Application()
