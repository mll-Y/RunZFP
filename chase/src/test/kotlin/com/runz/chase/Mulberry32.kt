package com.runz.chase

/** The prototype's seeded random numbers (mulberry32), so a test can play the same chase as the JavaScript. */
fun mulberry32(seed: Int): () -> Double {
    var s = seed
    return {
        s += 0x6d2b79f5
        var t = (s xor (s ushr 15)) * (1 or s)
        t = (t + ((t xor (t ushr 7)) * (61 or t))) xor t
        ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL).toDouble() / 4294967296.0
    }
}
