package com.srinivaskannan.divyaprabhandham.data

import com.srinivaskannan.divyaprabhandham.prefs.ScriptChoice
import java.util.Collections

/**
 * Splits a section's flat text into stanzas.
 *
 * The rules are a direct port of the iOS build, and they matter more than
 * they look: the pasuram *numbering* drives bookmark keys, the jump-to-pasuram
 * index, the Divya Desam cross-references and the Margazhi day lookup. Getting
 * a block boundary wrong here silently shifts a bookmark onto a different verse.
 *
 * Structure is always derived from the authoritative Tamil, never from the
 * romanisation, so section keys and ranges are identical across scripts; only
 * the displayed text swaps. Transliteration preserves line count, so Tamil and
 * display lines align 1:1 — and where they somehow don't, we fall back to the
 * Tamil rather than mispairing lines.
 *
 * Unlike iOS, where `stanzas` was a computed property recalculated on every
 * access, results are memoised. The reader asks for them on every
 * recomposition and the corpus-wide pasuram index asks for every section at
 * once; parsing 3,884 verses repeatedly is the difference between a smooth
 * scroll and a stuttering one.
 */
object StanzaParser {

    /**
     * A leading 1–4 digit number introduces a new numbered pasuram, with an
     * optional ".M" sub-unit (the Thirumadals, which the tradition divides
     * into "2673.1"…"2673.40" and "2674.1"…"2674.78"). The base integer is
     * the stable identity; the full "N.M" becomes the badge label. A plain
     * "N" leaves the label null and behaves exactly as it always did.
     */
    private val numberedLine = Regex("""^(\d{1,4})(?:\.(\d{1,3}))?\s+(.*)$""")

    /** Zero-width non-joiner, which the OCR pipeline leaves in some headings. */
    private const val ZWNJ = '\u200C'

    /** Invisible Private Use Area marker inserted at the content level for the
     *  handful of pasurams (5 across the whole corpus) that carry a short
     *  editorial prelude before the verse proper begins. Stripped here during
     *  parsing; its position becomes [Stanza.preludeEnd] so [Stanza.text] is
     *  always clean wherever it's read. */
    private const val PRELUDE_MARKER = '\uE000'

    private val cache =
        Collections.synchronizedMap(HashMap<String, List<Stanza>>())

    fun stanzas(section: BookSection, script: ScriptChoice): List<Stanza> {
        val cacheKey = "${section.id}|${script.key}"
        cache[cacheKey]?.let { return it }
        val parsed = parse(section, script)
        cache[cacheKey] = parsed
        return parsed
    }

    /** Drops every memoised result. Only needed by tests. */
    fun clearCache() = cache.clear()

    private fun parse(section: BookSection, script: ScriptChoice): List<Stanza> {
        val tamilLines = section.content.split("\n")
        val displaySource = section.content(script)
        var displayLines = displaySource.split("\n")
        if (displayLines.size != tamilLines.size) displayLines = tamilLines

        val blocks = mutableListOf<Stanza>()
        var current = mutableListOf<String>()
        var currentNumber: Int? = null
        var currentDisplayNumber: String? = null
        var isAdivaravuBlock = false

        fun flush() {
            val raw = current.joinToString("\n").trim()
            current = mutableListOf()
            val displayNumber = currentDisplayNumber
            currentDisplayNumber = null
            val adivaravu = isAdivaravuBlock
            isAdivaravuBlock = false
            if (raw.isEmpty()) return
            val markerIndex = raw.indexOf(PRELUDE_MARKER)
            val text = if (markerIndex >= 0) raw.removeRange(markerIndex, markerIndex + 1) else raw
            val preludeEnd = if (markerIndex >= 0) markerIndex else null
            blocks += Stanza(
                index = blocks.size,
                number = currentNumber,
                displayNumber = displayNumber,
                text = text,
                preludeEnd = preludeEnd,
                isAdivaravu = adivaravu,
            )
        }

        for (i in tamilLines.indices) {
            val tamilLine = tamilLines[i].trim()
            val displayLine = displayLines[i].trim()
            val numbered = numberedLine.matchEntire(tamilLine)

            when {
                isAttributionHeading(tamilLine) -> {
                    flush()
                    currentNumber = null
                    blocks += Stanza(
                        index = blocks.size,
                        number = null,
                        text = displayLine.trim { it == '(' || it == ')' },
                        isHeading = true,
                    )
                }

                isSalutation(tamilLine) -> {
                    flush()
                    currentNumber = null
                    blocks += Stanza(
                        index = blocks.size,
                        number = null,
                        text = displayLine,
                        isSalutation = true,
                    )
                }

                numbered != null -> {
                    flush()
                    currentNumber = numbered.groupValues[1].toIntOrNull()
                    val sub = numbered.groupValues[2]
                    currentDisplayNumber =
                        if (sub.isEmpty()) null else "${numbered.groupValues[1]}.$sub"
                    // Strip the same leading marker from the display line.
                    val displayMatch = numberedLine.matchEntire(displayLine)
                    current = mutableListOf(displayMatch?.groupValues?.get(3) ?: displayLine)
                }

                // Closes a decade: an index of each pasuram's opening words,
                // not part of the last pasuram. Detected from the Tamil line,
                // kept in the display script, as iOS does.
                tamilLine.startsWith("அடிவரவு") -> {
                    flush()
                    currentNumber = null
                    isAdivaravuBlock = true
                    current = mutableListOf(displayLine)
                }

                tamilLine.isEmpty() -> {
                    if (current.isNotEmpty()) current += ""
                }

                else -> current += displayLine
            }
        }
        flush()

        // The opening block of a thirumozhi section is not a verse: it is
        // either a decad reference line ("பெரியாழ்வார் திருமொழி 1-1") or a
        // parenthetical theme note. Classify it from the authoritative Tamil.
        val first = blocks.firstOrNull()
        if (first != null && first.number == null && !first.isHeading) {
            val cleaned = section.content.replace(ZWNJ.toString(), "").trim()
            val firstLine = cleaned.split("\n").firstOrNull().orEmpty()
            // "திருவாய்மொழி 1-1" doesn't contain "திருமொழி", so it is named on
            // its own; missed, every Thiruvaimozhi decade's heading read as a
            // pasuram card and took a turn in the recitation highlight.
            val isDecadeRef = (firstLine.contains("திருமொழி") || firstLine.contains("திருவாய்மொழி")) &&
                firstLine.any { it.isDigit() }
            val isThemeNote =
                cleaned.startsWith("(") && cleaned.endsWith(")") && cleaned.length < 80
            // A work's thaniyan section opens with its own title ("மூன்றாம்
            // திருவந்தாதி தனியன்"), and some works with a one-line bracketed
            // note (திருமாலை's "(திருவரங்கத்து எம்பெருமான் விஷயம்)"). Neither
            // is recited; read as a verse, each took a turn in the recitation
            // highlight. In every such section the line is followed straight
            // away by the attribution or the first pasuram.
            val lead = firstLine.trim()
            val isThaniyanTitle = lead.length < 60 && !lead.contains('*') &&
                (lead.endsWith("தனியன்") || lead.endsWith("தனியன்கள்"))
            val isNoteLine = lead.startsWith("(") && lead.endsWith(")") && !lead.contains('*')
            if (isDecadeRef || isThemeNote || isThaniyanTitle || isNoteLine) {
                blocks[0] = first.copy(isDescription = true)
            }
        }

        return blocks
    }

    /**
     * The closing homage after an Azhwar's last pasuram ("பெரியாழ்வார்
     * திருவடிகளே சரணம்"): not part of the verse and not recited. A short line
     * with no asterisk, so a verse line ending the same way could never match.
     */
    private fun isSalutation(raw: String): Boolean {
        val s = raw.replace(ZWNJ.toString(), "").trim()
        return s.length < 60 && !s.contains("*") && s.endsWith("திருவடிகளே சரணம்")
    }

    /**
     * Attribution lines like "நாதமுனிகள் அருளிச் செய்தது" introduce a taniyan
     * and are rendered as headings rather than verse cards. The length and
     * asterisk guards keep a verse that happens to contain "அருளிச்" from
     * being swallowed as a header.
     */
    private fun isAttributionHeading(raw: String): Boolean {
        var s = raw.replace(ZWNJ.toString(), "").trim()
        s = s.trim { it == '(' || it == ')' }
        if (s.length >= 60 || s.contains("*")) return false
        if (!s.contains("அருளிச்")) return false
        return s.endsWith("செய்தது") || s.endsWith("செய்தவை") || s.endsWith("செய்த")
    }
}
