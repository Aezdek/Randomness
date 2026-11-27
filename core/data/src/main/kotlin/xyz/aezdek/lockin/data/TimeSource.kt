package xyz.aezdek.lockin.data

import java.time.Clock
import java.time.LocalDateTime

class TimeSource(private val clock: Clock = Clock.systemDefaultZone()) {
    fun now(): LocalDateTime = LocalDateTime.now(clock)
    fun millis(): Long = clock.millis()
    val zone get() = clock.zone
}
