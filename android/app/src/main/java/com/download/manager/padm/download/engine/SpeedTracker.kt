package com.download.manager.padm.download.engine

import java.util.LinkedList

class SpeedTracker(private val windowSizeMillis: Long = 5000) {
    private val samples = LinkedList<Pair<Long, Long>>() // timestamp, bytes

    @Synchronized
    fun addSample(bytes: Long) {
        samples.add(System.currentTimeMillis() to bytes)
        cleanup()
    }

    @Synchronized
    fun getSpeed(): Long {
        cleanup()
        if (samples.isEmpty()) return 0L
        val timeDiff = samples.last().first - samples.first().first
        if (timeDiff <= 0) return 0L
        val totalBytes = samples.sumOf { it.second }
        return (totalBytes * 1000 / timeDiff)
    }

    private fun cleanup() {
        val now = System.currentTimeMillis()
        while (samples.isNotEmpty() && now - samples.first().first > windowSizeMillis) {
            samples.removeFirst()
        }
    }
}
