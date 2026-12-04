package ua.rienquunreve.posylka.domain.detect

import java.net.URLEncoder
import java.util.Locale
import ua.rienquunreve.posylka.domain.model.Carrier

/**
 * Pure regex-based carrier detection, normalization, clipboard extraction, and official web URLs.
 *
 * Detection priority rules (evaluated on normalized uppercase input with spaces/dashes stripped):
 * 1. **Nova Poshta (`Carrier.NOVA_POSHTA`)**:
 *    - Any 14-digit numeric TTN (`^\d{14}$`), including standard prefixes `20`, `59`, `10`.
 * 2. **Meest (`Carrier.MEEST`)**:
 *    - Inbound international parcel codes `^CV\d{9}(US|DE|PL|GB|CN|CA|FR|IT|ES|CZ)$`.
 *    - Meest China / Meest Shop codes `^MYCV[A-Z0-9]{6,14}$` and `^MGRMY\d{8,14}$`.
 *    - Estonia-routed Meest international codes `^RO\d{9}EE$`.
 *    - Meest Group international codes `^UA\d{9}MG$`.
 * 3. **Ukrposhta (`Carrier.UKRPOSHTA`)**:
 *    - Domestic 13-digit numeric barcode (`^\d{13}$`, e.g. `050...`, `490...`).
 *    - International UPU S10 13-character barcode ending in `UA` (`^[A-Z]{2}\d{9}UA$`).
 * 4. **AliExpress / Temu (`Carrier.CHINA_INTL`)**:
 *    - Cainiao / AliExpress / Temu codes (`^LP\d{12,18}$`, `^AENM\d{8,}$`, `^CNUA[A-Z0-9]{8,}$`,
 *      `^YT\d{14,20}$`, `^SY[A-Z]{0,2}\d{9,14}$`, `^UH\d{9,14}[A-Z]{0,2}$`, `^CAINIAO[A-Z0-9]+$`).
 *    - International UPU S10 `^[A-Z]{2}\d{9}(CN|HK|SG|LV|NL|EE|BE|HU|UZ|MY)$` (when not Meest/Ukrposhta).
 * 5. Otherwise returns `Carrier.UNKNOWN`.
 */
object CarrierDetector {
    private val SEPARATOR_REGEX = Regex("[\\s\\u00A0\\-–—_]+")

    private val NOVA_POSHTA_REGEX = Regex("^\\d{14}$")
    private val MEEST_CV_REGEX = Regex("^CV\\d{9}(US|DE|PL|GB|CN|CA|FR|IT|ES|CZ)$")
    private val MEEST_MYCV_REGEX = Regex("^MYCV[A-Z0-9]{6,14}$")
    private val MEEST_MGRMY_REGEX = Regex("^MGRMY\\d{8,14}$")
    private val MEEST_RO_EE_REGEX = Regex("^RO\\d{9}EE$")
    private val MEEST_UA_MG_REGEX = Regex("^UA\\d{9}MG$")
    private val UKRPOSHTA_DIGITS_REGEX = Regex("^\\d{13}$")
    private val UKRPOSHTA_S10_UA_REGEX = Regex("^[A-Z]{2}\\d{9}UA$")
    private val CHINA_LP_REGEX = Regex("^LP\\d{12,18}$")
    private val CHINA_AENM_REGEX = Regex("^AENM\\d{8,}$")
    private val CHINA_CNUA_REGEX = Regex("^CNUA[A-Z0-9]{8,}$")
    private val CHINA_YT_REGEX = Regex("^YT\\d{14,20}$")
    private val CHINA_SY_REGEX = Regex("^SY[A-Z]{0,2}\\d{9,14}$")
    private val CHINA_UH_REGEX = Regex("^UH\\d{9,14}[A-Z]{0,2}$")
    private val CHINA_CAINIAO_REGEX = Regex("^CAINIAO[A-Z0-9]*$")
    private val CHINA_S10_REGEX = Regex("^[A-Z]{2}\\d{9}(CN|HK|SG|LV|NL|EE|BE|HU|UZ|MY)$")

    // Patterns used when extracting a tracking code from free-form SMS / Viber / Telegram text.
    private val TEXT_ALPHANUMERIC_PATTERNS = listOf(
        Regex("(?<![A-Za-z0-9])CV[ \\t\\u00A0\\-–—]?\\d{9}[ \\t\\u00A0\\-–—]?(?:US|DE|PL|GB|CN|CA|FR|IT|ES|CZ)(?![A-Za-z0-9])", RegexOption.IGNORE_CASE),
        Regex("(?<![A-Za-z0-9])MYCV[ \\t\\u00A0\\-–—]?[A-Z0-9]{6,14}(?![A-Za-z0-9])", RegexOption.IGNORE_CASE),
        Regex("(?<![A-Za-z0-9])MGRMY[ \\t\\u00A0\\-–—]?\\d{8,14}(?![A-Za-z0-9])", RegexOption.IGNORE_CASE),
        Regex("(?<![A-Za-z0-9])RO[ \\t\\u00A0\\-–—]?\\d{9}[ \\t\\u00A0\\-–—]?EE(?![A-Za-z0-9])", RegexOption.IGNORE_CASE),
        Regex("(?<![A-Za-z0-9])UA[ \\t\\u00A0\\-–—]?\\d{9}[ \\t\\u00A0\\-–—]?MG(?![A-Za-z0-9])", RegexOption.IGNORE_CASE),
        Regex("(?<![A-Za-z0-9])[A-Z]{2}[ \\t\\u00A0\\-–—]?\\d{9}[ \\t\\u00A0\\-–—]?UA(?![A-Za-z0-9])", RegexOption.IGNORE_CASE),
        Regex("(?<![A-Za-z0-9])LP[ \\t\\u00A0\\-–—]?\\d{12,18}(?![A-Za-z0-9])", RegexOption.IGNORE_CASE),
        Regex("(?<![A-Za-z0-9])AENM[ \\t\\u00A0\\-–—]?\\d{8,}(?![A-Za-z0-9])", RegexOption.IGNORE_CASE),
        Regex("(?<![A-Za-z0-9])CNUA[ \\t\\u00A0\\-–—]?[A-Z0-9]{8,}(?![A-Za-z0-9])", RegexOption.IGNORE_CASE),
        Regex("(?<![A-Za-z0-9])YT[ \\t\\u00A0\\-–—]?\\d{14,20}(?![A-Za-z0-9])", RegexOption.IGNORE_CASE),
        Regex("(?<![A-Za-z0-9])SY[A-Z]{0,2}[ \\t\\u00A0\\-–—]?\\d{9,14}(?![A-Za-z0-9])", RegexOption.IGNORE_CASE),
        Regex("(?<![A-Za-z0-9])UH[ \\t\\u00A0\\-–—]?\\d{9,14}[A-Z]{0,2}(?![A-Za-z0-9])", RegexOption.IGNORE_CASE),
        Regex("(?<![A-Za-z0-9])CAINIAO[ \\t\\u00A0\\-–—]?[A-Z0-9]+(?![A-Za-z0-9])", RegexOption.IGNORE_CASE),
        Regex("(?<![A-Za-z0-9])[A-Z]{2}[ \\t\\u00A0\\-–—]?\\d{9}[ \\t\\u00A0\\-–—]?(?:CN|HK|SG|LV|NL|EE|BE|HU|UZ|MY)(?![A-Za-z0-9])", RegexOption.IGNORE_CASE),
    )

    private val TEXT_CONTIGUOUS_14_REGEX = Regex("(?<!\\d)\\d{14}(?!\\d)")
    private val TEXT_CONTIGUOUS_13_REGEX = Regex("(?<!\\d)\\d{13}(?!\\d)")
    private val TEXT_GROUPED_DIGITS_REGEX = Regex("(?<!\\d)\\d+(?:[ \\t\\u00A0\\-–—]\\d+)+(?!\\d)")

    /** Trims, removes whitespace/dashes/underscores, and converts to uppercase ASCII. */
    fun normalize(raw: String): String =
        raw.trim()
            .replace(SEPARATOR_REGEX, "")
            .uppercase(Locale.ROOT)

    /** Detects the carrier from a raw or normalized tracking number. */
    fun detect(rawTrackingNumber: String): Carrier {
        val code = normalize(rawTrackingNumber)
        if (code.isEmpty()) return Carrier.UNKNOWN
        return when {
            NOVA_POSHTA_REGEX.matches(code) -> Carrier.NOVA_POSHTA
            isMeestCode(code) -> Carrier.MEEST
            UKRPOSHTA_DIGITS_REGEX.matches(code) || UKRPOSHTA_S10_UA_REGEX.matches(code) ->
                Carrier.UKRPOSHTA
            isChinaIntlCode(code) -> Carrier.CHINA_INTL
            else -> Carrier.UNKNOWN
        }
    }

    /** Returns true when the raw input matches a known Ukrainian carrier tracking format. */
    fun isValidTrackingNumber(rawTrackingNumber: String): Boolean =
        detect(rawTrackingNumber) != Carrier.UNKNOWN

    /**
     * Scans arbitrary clipboard, SMS, or messenger text and returns the first recognized
     * `(normalizedTrackingNumber, carrier)` pair, or `null` if none is found.
     *
     * Avoids false positives on 10–12 digit Ukrainian phone numbers and 16-digit payment cards.
     */
    fun extractFromText(clipboardText: String): Pair<String, Carrier>? {
        if (clipboardText.isBlank()) return null

        // 1. Distinct alphanumeric codes (Meest / Ukrposhta S10).
        val alphaCandidates = TEXT_ALPHANUMERIC_PATTERNS
            .mapNotNull { regex -> regex.find(clipboardText) }
            .sortedBy { it.range.first }
        for (match in alphaCandidates) {
            val normalized = normalize(match.value)
            val carrier = detect(normalized)
            if (carrier != Carrier.UNKNOWN) return normalized to carrier
        }

        // 2. Contiguous 14-digit Nova Poshta TTN (checked before 13-digit and grouped digits).
        TEXT_CONTIGUOUS_14_REGEX.find(clipboardText)?.let { match ->
            val normalized = normalize(match.value)
            return normalized to Carrier.NOVA_POSHTA
        }

        // 3. Contiguous 13-digit Ukrposhta barcode.
        TEXT_CONTIGUOUS_13_REGEX.find(clipboardText)?.let { match ->
            val normalized = normalize(match.value)
            return normalized to Carrier.UKRPOSHTA
        }

        // 4. Space- or dash-grouped numeric codes (e.g. "20 4500 1234 5678", "2045-0012-3456-78").
        //    Only matches when the entire grouped sequence has exact length 14 or 13, preventing
        //    partial matches inside 16-digit card numbers.
        for (match in TEXT_GROUPED_DIGITS_REGEX.findAll(clipboardText)) {
            val normalized = normalize(match.value)
            val carrier = detect(normalized)
            if (carrier == Carrier.NOVA_POSHTA || carrier == Carrier.UKRPOSHTA) {
                return normalized to carrier
            }
        }

        return null
    }

    /** Returns the official public web tracking URL for the given carrier and tracking number. */
    fun officialWebUrl(carrier: Carrier, trackingNumber: String): String {
        val clean = normalize(trackingNumber)
        val resolvedCarrier = if (carrier == Carrier.UNKNOWN) detect(clean) else carrier
        val encoded = URLEncoder.encode(clean, "UTF-8")
        return when (resolvedCarrier) {
            Carrier.NOVA_POSHTA -> "https://tracking.novaposhta.ua/#/uk?id=$encoded"
            Carrier.UKRPOSHTA -> "https://track.ukrposhta.ua/tracking_UA.html?barcode=$encoded"
            Carrier.MEEST -> "https://t.meest-group.com/ua/$encoded"
            Carrier.CHINA_INTL -> "https://global.cainiao.com/newDetail.htm?mailNoList=$encoded"
            Carrier.UNKNOWN -> "https://tracking.novaposhta.ua/#/uk?id=$encoded"
        }
    }

    private fun isMeestCode(code: String): Boolean =
        MEEST_CV_REGEX.matches(code) ||
            MEEST_MYCV_REGEX.matches(code) ||
            MEEST_MGRMY_REGEX.matches(code) ||
            MEEST_RO_EE_REGEX.matches(code) ||
            MEEST_UA_MG_REGEX.matches(code)

    private fun isChinaIntlCode(code: String): Boolean =
        CHINA_LP_REGEX.matches(code) ||
            CHINA_AENM_REGEX.matches(code) ||
            CHINA_CNUA_REGEX.matches(code) ||
            CHINA_YT_REGEX.matches(code) ||
            CHINA_SY_REGEX.matches(code) ||
            CHINA_UH_REGEX.matches(code) ||
            CHINA_CAINIAO_REGEX.matches(code) ||
            CHINA_S10_REGEX.matches(code)
}
