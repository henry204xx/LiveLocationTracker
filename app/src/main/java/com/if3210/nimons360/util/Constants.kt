package com.if3210.nimons360.util

object Constants {
    const val API_HOST = "mad.labpro.hmif.dev"
    const val BASE_URL = "https://$API_HOST/"
    const val WS_URL = "wss://$API_HOST/ws/live"
    const val API_CERTIFICATE_PIN_PRIMARY = "sha256/Hod//fULy4qSeaufSKJh7e9ZMoSnpkxT7N099wPNji0="
    const val API_CERTIFICATE_PIN_BACKUP = "sha256/AlSQhgtJirc8ahLyekmtX+Iw+v46yPYRLJt9Cq1GlB0="
    val API_CERTIFICATE_PINS = listOf(
        API_CERTIFICATE_PIN_PRIMARY,
        API_CERTIFICATE_PIN_BACKUP,
    )

    private const val FAMILY_ICON_BASE_URL = "https://$API_HOST/assets"

    val FAMILY_ICON_URLS: List<String> = (1..8).map { index ->
        "$FAMILY_ICON_BASE_URL/family_icon_${index}.png"
    }
}
