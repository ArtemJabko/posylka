package ua.rienquunreve.posylka.domain.detect

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import ua.rienquunreve.posylka.domain.model.Carrier

class CarrierDetectorTest {

    @Test
    fun detect_novaPoshta14DigitPrefixes_returnsNovaPoshta() {
        val codes = listOf(
            "20450987654321",
            "59001122334455",
            "10001234567890",
        )

        codes.forEach { code ->
            assertThat(CarrierDetector.detect(code)).isEqualTo(Carrier.NOVA_POSHTA)
            assertThat(CarrierDetector.isValidTrackingNumber(code)).isTrue()
        }
    }

    @Test
    fun detect_ukrposhta13Digits_returnsUkrposhta() {
        val codes = listOf(
            "0500123456789",
            "4900012345678",
        )

        codes.forEach { code ->
            assertThat(CarrierDetector.detect(code)).isEqualTo(Carrier.UKRPOSHTA)
            assertThat(CarrierDetector.isValidTrackingNumber(code)).isTrue()
        }
    }

    @Test
    fun detect_ukrposhtaInternationalS10Ua_returnsUkrposhta() {
        val codes = listOf(
            "RA123456789UA",
            "CP987654321UA",
            "rr112233445ua",
            "CV123456789UA",
        )

        codes.forEach { code ->
            assertThat(CarrierDetector.detect(code)).isEqualTo(Carrier.UKRPOSHTA)
            assertThat(CarrierDetector.isValidTrackingNumber(code)).isTrue()
        }
    }

    @Test
    fun detect_meestFormats_returnsMeest() {
        val codes = listOf(
            "CV123456789US",
            "CV123456789DE",
            "CV987654321PL",
            "CV111222333GB",
            "CV111222333CN",
            "CV111222333CA",
            "CV111222333FR",
            "CV111222333IT",
            "CV111222333ES",
            "CV111222333CZ",
            "MYCV123456",
            "MYCV0123456789AB",
            "MGRMY12345678",
            "MGRMY12345678901234",
            "RO123456789EE",
            "UA123456789MG",
            "cv123456789de",
        )

        codes.forEach { code ->
            assertThat(CarrierDetector.detect(code)).isEqualTo(Carrier.MEEST)
            assertThat(CarrierDetector.isValidTrackingNumber(code)).isTrue()
        }
    }

    @Test
    fun detect_chinaIntlAndAliExpressTemuFormats_returnsChinaIntlAndPreservesUkrposhtaAndMeest() {
        val chinaCodes = listOf(
            "LP00648291047218",
            "lp006000000000",
            "AENM12345678",
            "CNUA12345678",
            "YT12345678901234",
            "SY123456789",
            "SYAE12345678901",
            "UH12345678901",
            "UH123456789TR",
            "CAINIAO123456",
            "RB123456789CN",
            "LK123456789HK",
            "LB123456789SG",
            "UD123456789LV",
            "LA123456789NL",
            "EE123456789EE",
            "EA123456789BE",
            "RR123456789HU",
            "CP123456789UZ",
            "RE123456789MY",
        )

        chinaCodes.forEach { code ->
            assertThat(CarrierDetector.detect(code)).isEqualTo(Carrier.CHINA_INTL)
            assertThat(CarrierDetector.isValidTrackingNumber(code)).isTrue()
        }

        // Ukrposhta UA and Meest prefixes must stay with their respective carriers.
        assertThat(CarrierDetector.detect("UH123456789UA")).isEqualTo(Carrier.UKRPOSHTA)
        assertThat(CarrierDetector.detect("CV123456789CN")).isEqualTo(Carrier.MEEST)
        assertThat(CarrierDetector.detect("RO123456789EE")).isEqualTo(Carrier.MEEST)
        assertThat(CarrierDetector.detect("UA123456789MG")).isEqualTo(Carrier.MEEST)
    }

    @Test
    fun normalizeAndDetect_stripsWhitespaceHyphensDashesAndUnderscores() {
        assertThat(CarrierDetector.normalize("  20 4509-8765_4321\u00A0"))
            .isEqualTo("20450987654321")
        assertThat(CarrierDetector.normalize(" ra\t1234–5678—9 ua "))
            .isEqualTo("RA123456789UA")
        assertThat(CarrierDetector.normalize("  cv-123456789-de  "))
            .isEqualTo("CV123456789DE")

        assertThat(CarrierDetector.detect("20 4509-8765-4321")).isEqualTo(Carrier.NOVA_POSHTA)
        assertThat(CarrierDetector.detect("5900_1122–3344—55")).isEqualTo(Carrier.NOVA_POSHTA)
        assertThat(CarrierDetector.detect("0500 1234-56789")).isEqualTo(Carrier.UKRPOSHTA)
        assertThat(CarrierDetector.detect(" ra 123456789 ua ")).isEqualTo(Carrier.UKRPOSHTA)
        assertThat(CarrierDetector.detect("  cv 123456789\u00A0de  ")).isEqualTo(Carrier.MEEST)
    }

    @Test
    fun detect_unknownAndInvalidInputs_returnsUnknown() {
        val invalidCodes = listOf(
            "",
            "   ",
            "12345",
            "380671234567",
            "123456789012345",
            "4149499112345678",
            "RA123456789US",
            "CV123456789XX",
            "MYCV12345",
            "MGRMY1234567",
            "NOT-A-TRACKING-CODE",
        )

        invalidCodes.forEach { code ->
            assertThat(CarrierDetector.detect(code)).isEqualTo(Carrier.UNKNOWN)
            assertThat(CarrierDetector.isValidTrackingNumber(code)).isFalse()
        }
    }

    @Test
    fun extractFromText_novaPoshtaUkrainianSms_extractsNormalizedCode() {
        assertThat(
            CarrierDetector.extractFromText("Ваша посилка 20450987654321 вже у відділенні!"),
        ).isEqualTo("20450987654321" to Carrier.NOVA_POSHTA)

        assertThat(
            CarrierDetector.extractFromText("Нова пошта: ЕН 59001122334455 прямує до м. Львів."),
        ).isEqualTo("59001122334455" to Carrier.NOVA_POSHTA)

        assertThat(
            CarrierDetector.extractFromText(
                "Тел. +380991234567. Ваша посилка 20450987654321 вже у відділенні!",
            ),
        ).isEqualTo("20450987654321" to Carrier.NOVA_POSHTA)
    }

    @Test
    fun extractFromText_groupedDigitsInSms_extractsNormalizedCode() {
        assertThat(
            CarrierDetector.extractFromText("ТТН: 2045-0987-6543-21 очікує у поштоматі"),
        ).isEqualTo("20450987654321" to Carrier.NOVA_POSHTA)

        assertThat(
            CarrierDetector.extractFromText("Посилка 0500 1234 56789 вже на відділенні"),
        ).isEqualTo("0500123456789" to Carrier.UKRPOSHTA)
    }

    @Test
    fun extractFromText_ukrposhta13DigitAndS10Sms_extractsNormalizedCode() {
        assertThat(
            CarrierDetector.extractFromText(
                "Укрпошта: відправлення 0500123456789 прибуло до відділення",
            ),
        ).isEqualTo("0500123456789" to Carrier.UKRPOSHTA)

        assertThat(
            CarrierDetector.extractFromText(
                "Міжнародне відправлення ra-123456789-ua пройшло митницю",
            ),
        ).isEqualTo("RA123456789UA" to Carrier.UKRPOSHTA)
    }

    @Test
    fun extractFromText_meestCodesInSms_extractsNormalizedCode() {
        assertThat(
            CarrierDetector.extractFromText("Meest: посилка CV-123456789-DE передана кур'єру"),
        ).isEqualTo("CV123456789DE" to Carrier.MEEST)

        assertThat(
            CarrierDetector.extractFromText("Замовлення mycv12345678 вже в дорозі"),
        ).isEqualTo("MYCV12345678" to Carrier.MEEST)

        assertThat(
            CarrierDetector.extractFromText("Трек MGRMY0001234567 очікує на відправку"),
        ).isEqualTo("MGRMY0001234567" to Carrier.MEEST)

        assertThat(
            CarrierDetector.extractFromText("Посилка RO123456789EE прибула на термінал"),
        ).isEqualTo("RO123456789EE" to Carrier.MEEST)

        assertThat(
            CarrierDetector.extractFromText("Відправлення UA123456789MG прямує в Україну"),
        ).isEqualTo("UA123456789MG" to Carrier.MEEST)
    }

    @Test
    fun extractFromText_chinaIntlCodesInText_extractsNormalizedCode() {
        assertThat(
            CarrierDetector.extractFromText("AliExpress parcel LP00648291047218 is on the way"),
        ).isEqualTo("LP00648291047218" to Carrier.CHINA_INTL)

        assertThat(
            CarrierDetector.extractFromText("Temu order AENM12345678 shipped"),
        ).isEqualTo("AENM12345678" to Carrier.CHINA_INTL)

        assertThat(
            CarrierDetector.extractFromText("Track: cnua-12345678"),
        ).isEqualTo("CNUA12345678" to Carrier.CHINA_INTL)

        assertThat(
            CarrierDetector.extractFromText("Yanwen YT12345678901234 departed"),
        ).isEqualTo("YT12345678901234" to Carrier.CHINA_INTL)

        assertThat(
            CarrierDetector.extractFromText("Post: RB 123456789 CN arrived"),
        ).isEqualTo("RB123456789CN" to Carrier.CHINA_INTL)
    }

    @Test
    fun extractFromText_ignoresPhonesPaymentCardsAndBlankText() {
        val nonTrackingTexts = listOf(
            "",
            "   ",
            "Привіт! Зустрінемось о 18:00 біля метро.",
            "Зателефонуйте +380 67 123 45 67 або 0671234567",
            "Номер картки 4149499112345678 для оплати",
            "Оплата карткою 4149 4991 1234 5678 на суму 500 грн",
        )

        nonTrackingTexts.forEach { text ->
            assertThat(CarrierDetector.extractFromText(text)).isNull()
        }
    }

    @Test
    fun officialWebUrl_returnsCarrierSpecificUrlsAndResolvesUnknown() {
        assertThat(CarrierDetector.officialWebUrl(Carrier.NOVA_POSHTA, "2045 0987-6543-21"))
            .isEqualTo("https://tracking.novaposhta.ua/#/uk?id=20450987654321")

        assertThat(CarrierDetector.officialWebUrl(Carrier.UKRPOSHTA, "0500 1234 56789"))
            .isEqualTo("https://track.ukrposhta.ua/tracking_UA.html?barcode=0500123456789")

        assertThat(CarrierDetector.officialWebUrl(Carrier.UKRPOSHTA, "ra-123456789-ua"))
            .isEqualTo("https://track.ukrposhta.ua/tracking_UA.html?barcode=RA123456789UA")

        assertThat(CarrierDetector.officialWebUrl(Carrier.MEEST, "cv 123456789 de"))
            .isEqualTo("https://t.meest-group.com/ua/CV123456789DE")

        assertThat(CarrierDetector.officialWebUrl(Carrier.CHINA_INTL, "lp00648291047218"))
            .isEqualTo("https://global.cainiao.com/newDetail.htm?mailNoList=LP00648291047218")

        assertThat(CarrierDetector.officialWebUrl(Carrier.UNKNOWN, "0500123456789"))
            .isEqualTo("https://track.ukrposhta.ua/tracking_UA.html?barcode=0500123456789")

        assertThat(CarrierDetector.officialWebUrl(Carrier.UNKNOWN, "CV123456789US"))
            .isEqualTo("https://t.meest-group.com/ua/CV123456789US")

        assertThat(CarrierDetector.officialWebUrl(Carrier.UNKNOWN, "abc-123"))
            .isEqualTo("https://tracking.novaposhta.ua/#/uk?id=ABC123")
    }
}
