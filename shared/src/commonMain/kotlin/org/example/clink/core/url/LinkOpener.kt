package org.example.clink.core.url

interface LinkOpener {
    /** true = the platform accepted the request. */
    suspend fun open(url: String): Boolean
}
