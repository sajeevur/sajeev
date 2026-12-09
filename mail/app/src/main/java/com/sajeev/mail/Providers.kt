package com.sajeev.mail

/** Where an account's mail lives: IMAP (reading) and SMTP (sending) servers. Port 587 means STARTTLS, else SSL. */
data class Server(
    val name: String, val imapHost: String, val imapPort: Int, val smtpHost: String, val smtpPort: Int,
    /** Page where the provider makes app passwords (null: none known). */
    val appPasswordUrl: String? = null,
) {
    val gmail get() = imapHost == "imap.gmail.com"
}

/**
 * Known email providers, found from the address. All of these allow mail apps with an app password (a separate
 * password made in the provider's security settings). Others: the server is guessed from the domain and can be
 * edited. Outlook / Hotmail are not possible: Microsoft only allows its own sign-in for mail apps.
 */
object Providers {
    val GMAIL = Server("Gmail", "imap.gmail.com", 993, "smtp.gmail.com", 465, "https://myaccount.google.com/apppasswords")
    private val YAHOO = Server("Yahoo Mail", "imap.mail.yahoo.com", 993, "smtp.mail.yahoo.com", 465, "https://login.yahoo.com/account/security")
    private val AOL = Server("AOL Mail", "imap.aol.com", 993, "smtp.aol.com", 465, "https://login.aol.com/account/security")
    private val ICLOUD = Server("iCloud Mail", "imap.mail.me.com", 993, "smtp.mail.me.com", 587, "https://account.apple.com/account/manage")
    private val ZOHO = Server("Zoho Mail", "imap.zoho.com", 993, "smtp.zoho.com", 465, "https://accounts.zoho.com/home#security/app_password")
    private val ZOHO_IN = Server("Zoho Mail", "imap.zoho.in", 993, "smtp.zoho.in", 465, "https://accounts.zoho.in/home#security/app_password")
    private val YANDEX = Server("Yandex Mail", "imap.yandex.com", 993, "smtp.yandex.com", 465, "https://id.yandex.com/security/app-passwords")
    private val FASTMAIL = Server("Fastmail", "imap.fastmail.com", 993, "smtp.fastmail.com", 465, "https://app.fastmail.com/settings/security/apps")
    private val GMX = Server("GMX", "imap.gmx.com", 993, "smtp.gmx.com", 465)
    private val GMX_NET = Server("GMX", "imap.gmx.net", 993, "mail.gmx.net", 465)

    private val byDomain = mapOf(
        listOf("gmail.com", "googlemail.com") to GMAIL,
        listOf("yahoo.com", "yahoo.co.in", "yahoo.in", "yahoo.co.uk", "ymail.com", "rocketmail.com") to YAHOO,
        listOf("aol.com") to AOL,
        listOf("icloud.com", "me.com", "mac.com") to ICLOUD,
        listOf("zoho.com", "zohomail.com") to ZOHO,
        listOf("zoho.in", "zohomail.in") to ZOHO_IN,
        listOf("yandex.com", "yandex.ru", "ya.ru") to YANDEX,
        listOf("fastmail.com", "fastmail.fm") to FASTMAIL,
        listOf("gmx.com") to GMX,
        listOf("gmx.net", "gmx.de") to GMX_NET,
    ).flatMap { (ds, s) -> ds.map { it to s } }.toMap()

    private val microsoft = setOf("outlook.com", "hotmail.com", "live.com", "msn.com", "outlook.in", "hotmail.co.uk", "live.in", "passport.com")

    fun domain(email: String) = email.substringAfterLast('@', "").trim().lowercase()

    /** A known provider for this address, or null. */
    fun known(email: String): Server? = byDomain[domain(email)]

    fun isMicrosoft(email: String) = domain(email) in microsoft

    /** Best guess for an unknown domain (most hosts use these names); the user can change them. */
    fun guess(email: String) = domain(email).let { Server(it, "imap.$it", 993, "smtp.$it", 465) }
}
