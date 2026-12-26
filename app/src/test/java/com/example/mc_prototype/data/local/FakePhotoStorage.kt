package com.example.mc_prototype.data.local

import kotlinx.coroutines.delay
import java.io.IOException

/** Copies nothing: returns a predictable URI, or throws [error] if a test sets it. */
class FakePhotoStorage : PhotoStorage {
    var error: IOException? = null

    /** How long the copy of a given picked URI takes, in virtual time. */
    val delays = mutableMapOf<String, Long>()

    override suspend fun copyToAppStorage(pickedUri: String): String {
        delay(delays[pickedUri] ?: 0)
        error?.let { throw it }
        return "copy-of-$pickedUri"
    }
}
