package com.example.mc_prototype.data.local

import java.io.IOException

/**
 * Keeps recipe photos inside the app.
 *
 * Why: the photo picker gives only temporary access to a photo, so its URI stops working after
 * the app process ends. A copy in the app's own storage stays readable.
 * It is an interface so the ViewModel sees no Android types and tests can use a fake.
 */
interface PhotoStorage {
    /** Copies the photo at [pickedUri] and returns the URI of the copy. */
    @Throws(IOException::class)
    suspend fun copyToAppStorage(pickedUri: String): String
}
