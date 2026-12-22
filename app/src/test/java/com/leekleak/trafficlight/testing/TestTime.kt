package com.leekleak.trafficlight.testing

import com.leekleak.core.util.toTimestamp
import org.junit.rules.ExternalResource
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone

class TestClock(var now: LocalDateTime) : Clock() {
    override fun instant(): Instant = Instant.ofEpochMilli(now.toTimestamp())
    override fun getZone(): ZoneId = ZoneId.systemDefault()
    override fun withZone(zone: ZoneId): Clock = this
}

class UtcRule : ExternalResource() {
    private val original = TimeZone.getDefault()

    override fun before() = TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    override fun after() = TimeZone.setDefault(original)
}
