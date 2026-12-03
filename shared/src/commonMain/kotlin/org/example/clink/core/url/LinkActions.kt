package org.example.clink.core.url

interface LinkActions {
    /** true = the platform accepted the request. */
    suspend fun open(url: String): Boolean
    fun share(url: String, title: String)
    fun copy(url: String)
}
