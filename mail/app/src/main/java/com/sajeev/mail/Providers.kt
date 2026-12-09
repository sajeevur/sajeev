package com.sajeev.mail

/**
 * Where an account's mail lives: IMAP (reading) and SMTP (sending) servers. IMAP port 143 and SMTP ports 587 / 25
 * use STARTTLS; any other port uses TLS from the start.
 */
data class Server(
    val name: String, val imapHost: String, val imapPort: Int, val smtpHost: String, val smtpPort: Int,
    /** Page where the provider makes app passwords (null: none known). */
    val appPasswordUrl: String? = null,
    /** The provider wants an app password (a separate password just for mail apps), not your normal one. */
    val appPassword: Boolean = true,
    /** What to do first, shown under the address (null: the usual app-password note). */
    val hint: String? = null,
) {
    val gmail get() = imapHost == "imap.gmail.com"
}

/**
 * Known email providers, found from the address. Others: the server is guessed from the domain and can be edited.
 * Some can't work with any mail app that signs in with a password (Outlook / Hotmail, Proton, Tuta): [unsupported]
 * says why.
 */
object Providers {
    val GMAIL = Server("Gmail", "imap.gmail.com", 993, "smtp.gmail.com", 465, "https://myaccount.google.com/apppasswords")
    private val YAHOO = Server("Yahoo Mail", "imap.mail.yahoo.com", 993, "smtp.mail.yahoo.com", 465, "https://login.yahoo.com/account/security")
    private val YAHOO_JP = Server("Yahoo! Japan Mail", "imap.mail.yahoo.co.jp", 993, "smtp.mail.yahoo.co.jp", 465, appPassword = false,
        hint = "Yahoo! Japan Mail: use your Yahoo! JAPAN password, and turn on IMAP in Yahoo! Mail settings first.")
    private val AOL = Server("AOL Mail", "imap.aol.com", 993, "smtp.aol.com", 465, "https://login.aol.com/account/security")
    private val ICLOUD = Server("iCloud Mail", "imap.mail.me.com", 993, "smtp.mail.me.com", 587, "https://account.apple.com/account/manage",
        hint = "iCloud Mail: use an app-specific password (Apple Account → Sign-In and Security). Your Apple Account password won't work.")
    private const val ZOHO_HINT = "Zoho Mail: use your Zoho password, or an app password if you use two-factor sign-in. " +
        "IMAP access must be on in Zoho Mail settings (Zoho's free plan may not include it)."
    private val ZOHO = Server("Zoho Mail", "imap.zoho.com", 993, "smtp.zoho.com", 465, "https://accounts.zoho.com/home#security/app_password", false, ZOHO_HINT)
    private val ZOHO_IN = Server("Zoho Mail", "imap.zoho.in", 993, "smtp.zoho.in", 465, "https://accounts.zoho.in/home#security/app_password", false, ZOHO_HINT)
    private val ZOHO_EU = Server("Zoho Mail", "imap.zoho.eu", 993, "smtp.zoho.eu", 465, "https://accounts.zoho.eu/home#security/app_password", false, ZOHO_HINT)
    private val YANDEX = Server("Yandex Mail", "imap.yandex.com", 993, "smtp.yandex.com", 465, "https://id.yandex.com/security/app-passwords",
        hint = "Yandex Mail: use an app password, and allow mail apps in Yandex Mail settings (Mail clients).")
    private val FASTMAIL = Server("Fastmail", "imap.fastmail.com", 993, "smtp.fastmail.com", 465, "https://app.fastmail.com/settings/security/apps")
    private const val GMX_HINT = "GMX: use your GMX password, and turn on IMAP access first (GMX settings → POP3 & IMAP)."
    private val GMX = Server("GMX", "imap.gmx.com", 993, "mail.gmx.com", 465, appPassword = false, hint = GMX_HINT)
    private val GMX_NET = Server("GMX", "imap.gmx.net", 993, "mail.gmx.net", 465, appPassword = false, hint = GMX_HINT)

    private val byDomain = mapOf(
        listOf("gmail.com", "googlemail.com") to GMAIL,
        listOf("ymail.com", "rocketmail.com") to YAHOO,
        listOf("yahoo.co.jp") to YAHOO_JP,
        listOf("aim.com") to AOL,
        listOf("icloud.com", "me.com", "mac.com") to ICLOUD,
        listOf("zoho.com", "zohomail.com") to ZOHO,
        listOf("zoho.in", "zohomail.in") to ZOHO_IN,
        listOf("zoho.eu", "zohomail.eu") to ZOHO_EU,
        listOf("yandex.com", "yandex.ru", "yandex.ua", "yandex.by", "yandex.kz", "ya.ru") to YANDEX,
        listOf("fastmail.com", "fastmail.fm") to FASTMAIL,
        listOf("gmx.com", "gmx.us", "gmx.co.uk", "gmx.fr", "gmx.es") to GMX,
        listOf("gmx.net", "gmx.de", "gmx.at", "gmx.ch") to GMX_NET,
    ).flatMap { (ds, s) -> ds.map { it to s } }.toMap()

    fun domain(email: String) = email.substringAfterLast('@', "").trim().lowercase()

    /**
     * The brand of a big provider's address that comes with many country endings: "yahoo" for yahoo.fr or
     * yahoo.co.in, "hotmail" for hotmail.co.uk. Null for anything else (company domains have longer names).
     */
    private fun brand(d: String): String? {
        val rest = d.substringAfter('.', "")
        val parts = rest.split('.')
        return if (rest.isNotEmpty() && parts.size <= 2 && parts.all { it.length in 2..3 }) d.substringBefore('.') else null
    }

    /** A known provider for this address, or null. */
    fun known(email: String): Server? {
        val d = domain(email)
        byDomain[d]?.let { return it }
        return when (brand(d)) { "yahoo" -> YAHOO; "aol" -> AOL; else -> null }
    }

    private val microsoft = setOf("outlook", "hotmail", "live", "msn", "windowslive", "passport")
    private val proton = setOf("proton.me", "protonmail.com", "protonmail.ch", "pm.me")
    private val tuta = setOf("tuta.com", "tuta.io", "tutanota.com", "tutanota.de", "tutamail.com", "keemail.me")

    /** Why this address can't be added (it can never work with a password), or null if it can. */
    fun unsupported(email: String): String? {
        val d = domain(email)
        return when {
            brand(d) in microsoft -> "Outlook / Hotmail accounts can't be added. Microsoft only lets mail apps in through " +
                "its own sign-in, not with a password. You can forward your Outlook mail to a Gmail account and add that here."
            d in proton -> "Proton Mail can't be added. Proton only lets mail apps in through its Bridge program on a computer."
            d in tuta -> "Tuta (Tutanota) can't be added. Tuta doesn't let other mail apps in at all."
            else -> null
        }
    }

    /** Best guess for an unknown domain (most hosts use these names); the user can change them. */
    fun guess(email: String) = domain(email).let { Server(it, "imap.$it", 993, "smtp.$it", 465, appPassword = false) }
}
