package org.example.clink

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform