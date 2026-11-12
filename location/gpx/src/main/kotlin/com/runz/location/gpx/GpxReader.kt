package com.runz.location.gpx

import com.runz.core.Fix
import com.runz.core.Geo
import org.w3c.dom.Element
import java.io.InputStream
import java.time.Instant
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Reads the points of a GPX file (the common file format for recorded routes) as a list of [Fix].
 * Works on a laptop and on the phone.
 */
object GpxReader {
    /** GPX files carry no accuracy. This is a placeholder value: about the GPS error under open sky (research C1). */
    const val DEFAULT_ACCURACY_M = 5f

    fun read(input: InputStream): List<Fix> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isExpandEntityReferences = false
            // Refuse DOCTYPE declarations, so a GPX file can't pull in outside files. Not every XML parser
            // (for example Android's) knows this setting, so a parser without it is used as it is.
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        }
        val doc = factory.newDocumentBuilder().parse(input)
        // Track points first; route points if the file has no track.
        val nodes = doc.getElementsByTagName("trkpt").takeIf { it.length > 0 }
            ?: doc.getElementsByTagName("rtept")

        val fixes = ArrayList<Fix>(nodes.length)
        for (i in 0 until nodes.length) {
            val point = nodes.item(i) as Element
            val lat = point.getAttribute("lat").toDouble()
            val lon = point.getAttribute("lon").toDouble()
            val timeText = point.getElementsByTagName("time").item(0)?.textContent?.trim()
            // Without a time in the file, the points are one second apart.
            val timeMs = timeText?.let { Instant.parse(it).toEpochMilli() }
                ?: ((fixes.lastOrNull()?.timeMs ?: 0L) + 1_000L)
            val previous = fixes.lastOrNull()
            // Speed from the step since the previous point, as GPX 1.1 has no speed field.
            val speed = previous?.let {
                val seconds = (timeMs - it.timeMs) / 1000.0
                if (seconds > 0) (Geo.distanceM(it.lat, it.lon, lat, lon) / seconds).toFloat() else null
            }
            fixes += Fix(lat, lon, DEFAULT_ACCURACY_M, speed, timeMs)
        }
        return fixes
    }
}
