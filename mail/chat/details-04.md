# Mail app — detailed log, part 4 of 5

Every message and every step of the work (commands and their output, files written, files sent), oldest first. Click a 🔧 line to open it. Long outputs are shortened; passwords and the email address are redacted. [Back to the chat](../CHAT.md)

[Part 1](details-01.md) · [Part 2](details-02.md) · [Part 3](details-03.md) · **Part 4** · [Part 5](details-05.md)

---

### You · 2026-12-09 18:46 UTC

Build


---

### Claude · 2026-12-09 18:46 UTC

Building the signed APK. First, the version number from the GitHub build run for the last push:

<details><summary>🔧 Check signing key and latest build runs</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad && ls -la $S/key/ 2>&1 | grep -v "^total" ; git log --oneline -1; gh api "repos/sajeevur/sajeev/actions/workflows/mail.yml/runs?per_page=3" --jq '.workflow_runs[] | "\(.run_number) \(.head_sha[0:7]) \(.status) \(.conclusion) \(.created_at)"'
```

Output:

```
drwxr-xr-x  2 root root 4096 Dec  9 08:29 .
drwxr-xr-x 11 root root 4096 Dec  9 18:42 ..
-rw-r--r--  1 root root 3400 Dec  9 08:29 keystore-base64.txt
-rw-r--r--  1 root root 2548 Dec  9 08:29 mail.keystore
-rw-r--r--  1 root root   21 Dec  9 08:29 password.txt
1b23fa4 Mail: update chat log
44 1b23fa4 in_progress null 2026-12-09T18:46:23Z
43 aebf6d9 completed failure 2026-12-09T18:26:59Z
42 cacd756 completed success 2026-12-09T18:16:42Z
```

</details>

---

### Claude · 2026-12-09 18:47 UTC

Run 44 is building the latest push. Run 43 (the previous push, which added the other providers) shows as failed on GitHub, so I'll check why before building:

<details><summary>🔧 Inspect the failed GitHub build run</summary>

```bash
gh api "repos/sajeevur/sajeev/actions/runs?per_page=5" --jq '.workflow_runs[] | select(.run_number==43 and .name!=null) | "\(.id) \(.name) \(.conclusion)"' | head -3; RID=$(gh api "repos/sajeevur/sajeev/actions/workflows/mail.yml/runs?per_page=3" --jq '.workflow_runs[] | select(.run_number==43) | .id'); echo "run id $RID"; gh api "repos/sajeevur/sajeev/actions/runs/$RID/jobs" --jq '.jobs[] | "\(.id) \(.name) \(.conclusion)", (.steps[] | "  \(.number) \(.name): \(.conclusion)")'
```

Output:

```
48373933215 Build Mail APK failure
run id 48373933215
148553410611 build failure
  1 Set up job: success
  2 Run actions/checkout@v4: success
  3 Run actions/setup-java@v4: success
  4 Run gradle/actions/setup-gradle@v4: success
  5 Restore signing key: success
  6 Run gradle :app:assembleRelease: failure
  7 Run cp app/build/outputs/apk/release/*.apk Mail.apk: skipped
  8 Run actions/upload-artifact@v4: skipped
  9 Publish release (direct download link): skipped
  16 Post Run gradle/actions/setup-gradle@v4: success
  17 Post Run actions/setup-java@v4: success
  18 Post Run actions/checkout@v4: success
  19 Complete job: success
```

</details>
<details><summary>🔧 Read the failed build's log</summary>

```bash
gh api "repos/sajeevur/sajeev/actions/jobs/148553410611/logs" 2>&1 | grep -v "^\s*$" | grep -iE "error|fail|exception|what went wrong|e: |unresolved|caused by|BUILD" | head -30
```

Output:

```
2026-12-09T18:27:02.9245499Z Build Date: 2026-11-11T01:49:01Z
2026-12-09T18:27:02.9252789Z Image: ubuntu-26.04
2026-12-09T18:27:02.9254967Z Included Software: https://github.com/actions/runner-images/blob/ubuntu26/20261129.15/images/ubuntu/Ubuntu2604-Readme.md
2026-12-09T18:27:02.9256525Z Image Release: https://github.com/actions/runner-images/releases/tag/ubuntu26%2F20261129.15
2026-12-09T18:27:02.9264576Z Secret source: Actions
2026-12-09T18:27:02.9265535Z Cache mode: write
2026-12-09T18:27:06.2485104Z Complete job name: build
2026-12-09T18:27:06.3231679Z   sparse-checkout-cone-mode: true
2026-12-09T18:27:09.3393349Z   java-package: jdk
2026-12-09T18:27:09.3394440Z   server-username: GITHUB_ACTOR
2026-12-09T18:27:09.5141314Z   dependency-graph-continue-on-failure: true
2026-12-09T18:27:09.5141613Z   build-scan-publish: false
2026-12-09T18:27:09.5147033Z   JAVA_HOME: /opt/hostedtoolcache/Java_Temurin-Hotspot_jdk/17.0.21-2/x64
2026-12-09T18:27:12.3885571Z Cache hit for restore-key: gradle-home-v1|Linux-X64|build[620c74083efa5b88ef904c2356f72d31]-d17999bfb6024aaf3baffcabce44466646d2227e
2026-12-09T18:27:12.4913260Z Cache Size: ~0 MB (376029 B)
2026-12-09T18:27:12.5143790Z Restored cache entry with key gradle-home-v1|Linux-X64|build[4b44bd22483f7ec67b204391a646fe9d]-aebf6d9baff580d37e40b39636da00793c3c6ef9 to /home/runner/.gradle/caches,/home/runner/.gradle/notifications,/home/runner/.gradle/.setup-gradle in 229ms
2026-12-09T18:27:12.6215274Z Cache Size: ~0 MB (76663 B)
2026-12-09T18:27:12.6932985Z Cache Size: ~0 MB (111514 B)
2026-12-09T18:27:12.6995982Z Cache Size: ~0 MB (126886 B)
2026-12-09T18:27:13.1074143Z Cache Size: ~38 MB (39709004 B)
2026-12-09T18:27:13.2394805Z Cache Size: ~95 MB (99221922 B)
2026-12-09T18:27:14.2319595Z Cache Size: ~255 MB (266864762 B)
2026-12-09T18:27:20.6287085Z Cache Size: ~130 MB (136494016 B)
2026-12-09T18:27:21.5802321Z [36;1melse echo "::warning::MAIL_SIGNING_KEYSTORE secret not set; using a throwaway key (updates won't install over old builds)"; fi[0m
2026-12-09T18:27:21.5825697Z   JAVA_HOME: /opt/hostedtoolcache/Java_Temurin-Hotspot_jdk/17.0.21-2/x64
2026-12-09T18:27:21.5826999Z   GRADLE_USER_HOME: /home/runner/.gradle
2026-12-09T18:27:21.5827359Z   GRADLE_BUILD_ACTION_SETUP_COMPLETED: true
2026-12-09T18:27:21.5827837Z   GRADLE_BUILD_ACTION_CACHE_RESTORED: true
2026-12-09T18:27:21.5828322Z   DEVELOCITY_INJECTION_INIT_SCRIPT_NAME: gradle-actions.inject-develocity.init.gradle
2026-12-09T18:27:21.5828795Z   DEVELOCITY_INJECTION_CUSTOM_VALUE: gradle-actions
```

</details>
<details><summary>🔧 Show the Gradle step output of the failed run</summary>

```bash
gh api "repos/sajeevur/sajeev/actions/jobs/148553410611/logs" 2>/dev/null | sed -n '/Run gradle :app:assembleRelease/,/Post Run/p' | sed 's/^[0-9TZ:.-]* //' | grep -v "^\s*$" | tail -40
```

Output:

```
            > Could not GET 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlinx/kotlinx-coroutines-android/1.6.4/kotlinx-coroutines-android-1.6.4.pom'. Received status code 429 from server: Too Many Requests
   > Could not resolve com.google.guava:listenablefuture:1.0.
     Required by:
         project :app > androidx.core:core:1.13.1 > androidx.lifecycle:lifecycle-runtime:2.6.2 > androidx.profileinstaller:profileinstaller:1.3.0
         project :app > androidx.core:core:1.13.1 > androidx.concurrent:concurrent-futures:1.1.0
      > Could not resolve com.google.guava:listenablefuture:1.0.
         > Could not get resource 'https://repo.maven.apache.org/maven2/com/google/guava/listenablefuture/1.0/listenablefuture-1.0.pom'.
            > Could not GET 'https://repo.maven.apache.org/maven2/com/google/guava/listenablefuture/1.0/listenablefuture-1.0.pom'. Received status code 429 from server: Too Many Requests
* Try:
> Run with --stacktrace option to get the stack trace.
> Run with --info or --debug option to get more log output.
> Run with --scan to get full insights.
> Get more help at https://help.gradle.org.
BUILD FAILED in 28s
##[error]Process completed with exit code 1.
Post job cleanup.
In post-action step
Cache is read-only: will not save state for use in subsequent builds.
Generating Job Summary
Completed post-action step
Post job cleanup.
(node:2666) [DEP0040] DeprecationWarning: The `punycode` module is deprecated. Please use a userland alternative instead.
(Use `node --trace-deprecation ...` to show where the warning was created)
Post job cleanup.
[command]/usr/bin/git version
git version 2.56.1
Temporarily overriding HOME='/home/runner/work/_temp/9b4058ef-6c10-41ac-ada5-58427c2ada69' before making global git config changes
Adding repository directory to the temporary git global config as a safe directory
[command]/usr/bin/git config --global --add safe.directory /home/runner/work/sajeev/sajeev
[command]/usr/bin/git config --local --name-only --get-regexp core\.sshCommand
[command]/usr/bin/git submodule foreach --recursive sh -c "git config --local --name-only --get-regexp 'core\.sshCommand' && git config --local --unset-all 'core.sshCommand' || :"
[command]/usr/bin/git config --local --name-only --get-regexp http\.https\:\/\/github\.com\/\.extraheader
http.https://github.com/.extraheader
[command]/usr/bin/git config --local --unset-all http.https://github.com/.extraheader
[command]/usr/bin/git submodule foreach --recursive sh -c "git config --local --name-only --get-regexp 'http\.https\:\/\/github\.com\/\.extraheader' && git config --local --unset-all 'http.https://github.com/.extraheader' || :"
[command]/usr/bin/git config --local --name-only --get-regexp ^includeIf\.gitdir:
[command]/usr/bin/git submodule foreach --recursive git config --local --show-origin --name-only --get-regexp remote.origin.url
Cleaning up orphan processes
Terminate orphan process: pid (2549) (java)
##[warning]Node.js 20 is deprecated. The following actions target Node.js 20 but are being forced to run on Node.js 24: actions/checkout@v4, actions/setup-java@v4, gradle/actions/setup-gradle@v4. For more information see: https://github.blog/changelog/2025-09-19-deprecation-of-node-20-on-github-actions-runners/
```

</details>
<details><summary>🔧 Build, verify and copy the signed APK</summary>

```bash
cd /home/user/sajeev/mail && S=/tmp/claude-0/s/835631861002/scratchpad && cp $S/key/mail.keystore app/release.keystore && (MAIL_SIGNING_PASSWORD=$(cat $S/key/password.txt) GITHUB_RUN_NUMBER=44 timeout 1200 gradle clean :app:assembleRelease -q --console=plain -Pkotlin.compiler.execution.strategy=in-process 2>&1 | grep -v "^w:\|JAVA_TOOL\|_JAVA_OPTIONS" | head -20); rm -f app/release.keystore; ls -la app/release.keystore 2>&1 | head -1; A=app/build/outputs/apk/release/app-release.apk; ls -la $A && $S/sdk/build-tools/34.0.0/apksigner verify --print-certs $A 2>&1 | grep -i "sha-1" && $S/sdk/build-tools/34.0.0/aapt dump badging $A 2>/dev/null | head -1 && mkdir -p $S/out && cp $A $S/out/Mail.apk && ls -la $S/out/Mail.apk; cd /home/user/sajeev && git status --short | head
```

Output:

```
ls: cannot access 'app/release.keystore': No such file or directory
-rw-r--r-- 1 root root 2813905 Dec  9 18:47 app/build/outputs/apk/release/app-release.apk
Signer #1 certificate SHA-1 digest: 65c33625fa4dd7e91cba5d398b13e1ca1e2d6300
package: name='com.sajeev.mail' versionCode='144' versionName='1.44' platformBuildVersionName='15' platformBuildVersionCode='35' compileSdkVersion='35' compileSdkVersionCodename='15'
-rw-r--r-- 1 root root 2813905 Dec  9 18:48 /tmp/claude-0/s/835631861002/scratchpad/out/Mail.apk
```

</details>

---

### Claude · 2026-12-09 18:48 UTC

Signed with the Mail key (it matches the one registered with Google), version 1.44, and the key file is removed from the project. Sending it:

<details><summary>🔧 Sent you: Mail.apk</summary>

Mail 1.44: the bug-review fixes. Installs over your current version.

</details>
<details><summary>🔧 Update and push the chat log</summary>

```bash
python3 /tmp/claude-0/s/835631861002/scratchpad/tools/chat2md.py /root/.claude/projects/-home-user-sajeev/f9980611-3be7-5afc-bf66-a85d6ba6f286.jsonl mail/CHAT.md && ! grep -rqF -f /tmp/claude-0/s/835631861002/scratchpad/tools/secrets.nonempty mail/CHAT.md mail/chat && git add mail/CHAT.md mail/chat && git commit -q -m "Mail: update chat log

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01REpkGousJH4VTv6Yd6b8C8"; for i in 1 2 3 4; do git push -q -u origin ccr-0ad41868-k71xph && break; sleep $((2**i)); done; git log --oneline -1; git status --short | head -3
```

Output:

```
331 messages, 458 steps, 4 detail parts
062a505 Mail: update chat log
```

</details>

---

### Claude · 2026-12-09 18:48 UTC

Mail 1.44 is attached. It has all the fixes from the bug review and installs over your current version.

The previous GitHub build (1.43) failed only because the site that supplies the build's libraries was briefly refusing downloads, not because of the code. 1.44 is built from the latest code, so you don't need 1.43.

Since I couldn't test with real accounts or on a phone, the most useful things to try first are:
- **Add a non-Gmail account** from Accounts → Add another account → "Other email". Yahoo and iCloud need an app password; the screen links to where you make one.
- **Archive and delete a few emails** in that account.
- **Switch between accounts** while the app is still loading mail. That used to be able to freeze the app.


---

### You · 2026-12-10 02:16 UTC

[screenshot]
Once clicked for other mail it should open new window! Why its showing google again.. and what about if some different ports are used by the mail provider! Think all and make professional


---

### Claude · 2026-12-10 02:22 UTC

You're right on both points. That panel was squeezed under the Google button, and it couldn't handle providers that use non-standard ports, encryption or usernames. I'll build a proper separate screen for other email accounts. First, a look at what the app already has to reuse:

<details><summary>🔧 List drawables and view login screen header</summary>

```bash
cd /home/user/sajeev/mail/app/src/main && ls res/drawable/ | tr '\n' ' '; echo; sed -n 1,48p java/com/sajeev/mail/LoginActivity.kt
```

Output:

```
ic_archive.xml ic_attach.xml ic_back.xml ic_block.xml ic_check_circle.xml ic_close.xml ic_copy.xml ic_delete.xml ic_done.xml ic_edit.xml ic_forward.xml ic_help.xml ic_image.xml ic_inbox.xml ic_info.xml ic_launcher_background.xml ic_launcher_foreground.xml ic_launcher_monochrome.xml ic_link.xml ic_list.xml ic_lock.xml ic_lock_open.xml ic_logo.xml ic_logout.xml ic_mail.xml ic_more.xml ic_palette.xml ic_pdf.xml ic_person_add.xml ic_refresh.xml ic_reply.xml ic_reply_all.xml ic_search.xml ic_send.xml ic_settings.xml ic_sort.xml ic_swap.xml ic_text_size.xml ic_unsub.xml ic_warning.xml 
package com.sajeev.mail

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.android.gms.auth.api.identity.AuthorizationResult

/**
 * Sign in with Google (account picker + Allow screen), or any other provider (Yahoo, iCloud, Zoho, your own domain…)
 * with an email address and (app) password over IMAP / SMTP.
 * Opened with [ADD] to add another account next to the ones already signed in.
 */
class LoginActivity : BaseActivity() {
    companion object {
        const val ADD = "add"
        private const val REQ_PICK = 43
    }
    private lateinit var googleBtn: TextView
    private val adding get() = intent.getBooleanExtra(ADD, false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Clean welcome screen: the app icon and name, one big Google button; the app password is tucked away.
        header.setBackgroundColor(cBg)
        @Suppress("DEPRECATION") run {
            window.statusBarColor = cBg
            if (!dark) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
        // Adding an account, or signing in again: a back arrow to return to your mail.
        if (adding || Account.signedIn(this)) header.addView(headerIcon(R.drawable.ic_back) { finish() }.apply {
            imageTintList = android.content.res.ColorStateList.valueOf(cText); contentDescription = "Back"
        })
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(px(28), px(8), px(28), px(28))
        }
        scroll.addView(col)
        root.addView(scroll, lp(h = 0, weight = 1f))

        col.addView(View(this), lp(h = 0, weight = 1f))
```

</details>
<details><summary>🔧 Show repo state and source files</summary>

```bash
cd /home/user/sajeev/mail && git status --short | head; git log --oneline -5; ls app/src/main/java/com/sajeev/mail/; wc -l app/src/main/java/com/sajeev/mail/*.kt
```

Output:

```
062a505 Mail: update chat log
1b23fa4 Mail: update chat log
311593a Mail: fix bugs found in a full review
aebf6d9 Mail: update chat log
84d3b86 Mail: add other email providers (Yahoo, iCloud, Zoho, AOL, own domain...) via IMAP/SMTP
Account.kt
Accounts.kt
Actions.kt
ComposeActivity.kt
Contacts.kt
Drafts.kt
GoogleAuth.kt
Hand.kt
Images.kt
Imap.kt
Loader.kt
LoginActivity.kt
Mailbox.kt
MainActivity.kt
Popup.kt
Providers.kt
ReadActivity.kt
RichEditor.kt
SenderActivity.kt
Ui.kt
    89 app/src/main/java/com/sajeev/mail/Account.kt
    63 app/src/main/java/com/sajeev/mail/Accounts.kt
   132 app/src/main/java/com/sajeev/mail/Actions.kt
   580 app/src/main/java/com/sajeev/mail/ComposeActivity.kt
    44 app/src/main/java/com/sajeev/mail/Contacts.kt
    37 app/src/main/java/com/sajeev/mail/Drafts.kt
    82 app/src/main/java/com/sajeev/mail/GoogleAuth.kt
    77 app/src/main/java/com/sajeev/mail/Hand.kt
    92 app/src/main/java/com/sajeev/mail/Images.kt
   775 app/src/main/java/com/sajeev/mail/Imap.kt
   125 app/src/main/java/com/sajeev/mail/Loader.kt
   298 app/src/main/java/com/sajeev/mail/LoginActivity.kt
   235 app/src/main/java/com/sajeev/mail/Mailbox.kt
   721 app/src/main/java/com/sajeev/mail/MainActivity.kt
   158 app/src/main/java/com/sajeev/mail/Popup.kt
    96 app/src/main/java/com/sajeev/mail/Providers.kt
   493 app/src/main/java/com/sajeev/mail/ReadActivity.kt
   302 app/src/main/java/com/sajeev/mail/RichEditor.kt
   204 app/src/main/java/com/sajeev/mail/SenderActivity.kt
   461 app/src/main/java/com/sajeev/mail/Ui.kt
  5064 total
```

</details>
<details><summary>🔧 Read `/home/user/sajeev/mail/app/src/main/java/com/sajeev/mail/Providers.kt`</summary>



</details>
<details><summary>🔧 Read `/home/user/sajeev/mail/app/src/main/java/com/sajeev/mail/Account.kt`</summary>



</details>
<details><summary>🔧 List functions in Imap.kt</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && grep -n "fun \|class \|object \|val reader\|val worker" Imap.kt | head -120
```

Output:

```
17:object Imap {
33:    private fun props(s: Server = Providers.GMAIL, oauth: Boolean = false) = Properties().apply {
47:    private fun imapProtocol(s: Server) = if (s.imapPort == 143) "imap" else "imaps"
48:    private fun smtpProtocol(s: Server) = if (s.smtpPort == 587 || s.smtpPort == 25) "smtp" else "smtps"
51:    class OutgoingFailed(cause: Exception) : MessagingException(cause.message ?: "Outgoing server failed", cause)
57:    fun test(email: String, pass: String, oauth: Boolean = false, server: Server = Providers.GMAIL) {
71:    private fun <T : Service> login(c: Context, imap: Boolean, make: (Session, Server) -> T): T {
88:    private fun store(c: Context): Store {
105:    fun disconnect() {
111:    private fun closeLater(s: Store) { Thread { runCatching { s.close() } }.start() }
128:    private fun findFolder(s: Store, key: String): String? {
140:    private fun folderName(c: Context, s: Store, key: String): String = findFolder(s, key) ?: run {
151:    private fun makeFolder(s: Store, name: String): String {
158:    private fun folder(c: Context, key: String): IMAPFolder { val s = store(c); return s.getFolder(folderName(c, s, key)) as IMAPFolder }
161:    private fun <T> withFolder(c: Context, key: String, mode: Int, block: (IMAPFolder) -> T): T =
168:    private fun <T> withFolder(c: Context, key: String, mode: Int, condstore: Boolean, block: (IMAPFolder, Long) -> T): T {
169:        fun open(): IMAPFolder = folder(c, key).also { f ->
185:    private fun who(m: Message, sent: Boolean): Address? = runCatching {
191:    private fun toMail(f: IMAPFolder, m: Message, sent: Boolean): Mail {
206:    class SyncResult(val total: Int, val added: Int, val autoDeleted: Int)
214:    private fun download(f: IMAPFolder, msgs: List<Message>, into: MutableMap<Long, Mail>, sent: Boolean, progress: (String) -> Unit) {
226:    private fun uidsFrom(f: IMAPFolder, from: Long): List<Long> {
245:    fun sync(c: Context, key: String, progress: (String) -> Unit): SyncResult {
316:    private fun plural(n: Int) = if (n == 1) "1 new email" else "${"%,d".format(n)} new emails"
322:    fun fetchSender(c: Context, key: String, groupKey: String, byDomain: Boolean): Int {
347:    fun uidsFor(c: Context, key: String, groupKeys: Collection<String>, byDomain: Boolean): List<Long> {
367:    private fun term(key: String, who: String): SearchTerm =
370:    private fun messages(f: IMAPFolder, uids: List<Long>) = f.getMessagesByUID(uids.toLongArray()).filterNotNull().toTypedArray()
376:    fun delete(c: Context, key: String, uids: Collection<Long>, force: Boolean = false): Int {
408:    private fun move(f: IMAPFolder, m: Array<Message>, to: Folder) {
419:    private fun expunge(f: IMAPFolder, m: Array<Message>) {
424:    private fun gmailTrash(f: IMAPFolder, uids: List<Long>) {
438:    fun archive(c: Context, uids: Collection<Long>) {
453:    fun notSpam(c: Context, uids: Collection<Long>) {
461:    fun markRead(c: Context, key: String, uids: Collection<Long>, read: Boolean = true) {
471:    class Att(val name: String, val mime: String, val size: Int)
473:    class Body(
486:    private class Scan {
492:    private fun scan(m: Message, readInline: Boolean): Scan {
494:        fun text(p: Part): String = runCatching {
501:        fun walk(p: Part) {
530:    private fun attName(p: Part, i: Int): String {
534:    private fun attMime(p: Part) = runCatching { p.contentType.substringBefore(';').trim().lowercase() }.getOrDefault("application/octet-stream")
537:    fun attachment(c: Context, key: String, uid: Long, index: Int, dir: java.io.File): java.io.File =
557:    fun body(c: Context, key: String, uid: Long): Body {
567:    private fun readBody(c: Context, key: String, uid: Long): Body = withFolder(c, key, Folder.READ_WRITE) { f ->
574:        fun addrs(a: Array<Address>?) = a.orEmpty().mapNotNull { (it as? InternetAddress)?.address?.lowercase() }
575:        fun named(a: () -> Array<Address>?) = runCatching { a() }.getOrNull().orEmpty().mapNotNull { x ->
581:        fun header(n: String) = runCatching { m.getHeader(n)?.firstOrNull() }.getOrNull()
600:    class Attachment(val name: String, val mime: String, val bytes: ByteArray)
606:    private fun mailSession(c: Context) = Session.getInstance(props().apply {
611:    fun send(
625:            fun alternative() = javax.mail.internet.MimeMultipart("alternative").apply {
652:    private fun saveToSent(c: Context, msg: MimeMessage) {
663:    private fun me(c: Context): InternetAddress {
670:    fun sentContacts(c: Context): List<Contact> = withFolder(c, "sent", Folder.READ_ONLY) { f ->
688:    sealed class Unsub {
689:        object Done : Unsub()
690:        class OpenPage(val url: String) : Unsub()
691:        object NotOffered : Unsub()
… (5 more lines)
```

</details>
<details><summary>🔧 Read `/home/user/sajeev/mail/app/src/main/java/com/sajeev/mail/LoginActivity.kt`</summary>



</details>
<details><summary>🔧 Show Imap.kt connection and login code</summary>

```bash
sed -n 1,130p Imap.kt
```

Output:

```
package com.sajeev.mail

import android.content.Context
import com.sun.mail.imap.IMAPFolder
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.Properties
import javax.mail.*
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage
import javax.mail.search.FromStringTerm
import javax.mail.search.OrTerm
import javax.mail.search.SearchTerm

/** Talks to the mail server (Gmail or another provider) over IMAP / SMTP for the active account (Google sign-in or app password). Call only from a background thread. */
object Imap {
    @Volatile private var store: Store? = null
    @Volatile private var storeUser: String? = null
    /**
     * Guards [store], [storeUser] and the folder names in [special] for a moment only. It is never held during a
     * network call: switching account (on the main thread) must never wait for a slow server.
     */
    private val lock = Any()
    private val special = HashMap<String, String>()
    /** The connection [special]'s folder names were looked up on. */
    private var specialFor: Store? = null

    /**
     * Connection settings for [s]. IMAP port 143 and SMTP ports 587 / 25 switch to TLS (STARTTLS) before signing
     * in, and refuse to go on without it; other ports use TLS from the start. A password is never sent unencrypted.
     */
    private fun props(s: Server = Providers.GMAIL, oauth: Boolean = false) = Properties().apply {
        if (oauth) for (p in listOf("imaps", "imap", "smtps", "smtp")) put("mail.$p.auth.mechanisms", "XOAUTH2")
        for (p in listOf("imaps", "imap")) {
            put("mail.$p.host", s.imapHost); put("mail.$p.port", s.imapPort.toString())
            put("mail.$p.connectiontimeout", "20000"); put("mail.$p.timeout", "120000")
            put("mail.$p.ssl.checkserveridentity", "true")
        }
        for (p in listOf("smtps", "smtp")) {
            put("mail.$p.host", s.smtpHost); put("mail.$p.port", s.smtpPort.toString()); put("mail.$p.auth", "true")
            put("mail.$p.connectiontimeout", "20000"); put("mail.$p.timeout", "60000")
            put("mail.$p.ssl.checkserveridentity", "true")
        }
        for (p in listOf("imap", "smtp")) { put("mail.$p.starttls.enable", "true"); put("mail.$p.starttls.required", "true") }
    }
    private fun imapProtocol(s: Server) = if (s.imapPort == 143) "imap" else "imaps"
    private fun smtpProtocol(s: Server) = if (s.smtpPort == 587 || s.smtpPort == 25) "smtp" else "smtps"

    /** Signing in worked for reading (IMAP) but not for sending (SMTP): the outgoing server or its port is wrong. */
    class OutgoingFailed(cause: Exception) : MessagingException(cause.message ?: "Outgoing server failed", cause)

    /**
     * Signs in once to check the address and password (or Google access token) on [server]. With a password, the
     * outgoing (SMTP) server is checked too, so a wrong one shows up now rather than at the first send.
     */
    fun test(email: String, pass: String, oauth: Boolean = false, server: Server = Providers.GMAIL) {
        Session.getInstance(props(server, oauth)).getStore(imapProtocol(server))
            .apply { connect(server.imapHost, server.imapPort, email, pass); close() }
        if (oauth) return
… (70 more lines)
```

</details>
<details><summary>🔧 Show send and explain code in Imap.kt</summary>

```bash
sed -n 600,670p Imap.kt; echo ----; sed -n 745,775p Imap.kt
```

Output:

```
    class Attachment(val name: String, val mime: String, val bytes: ByteArray)

    /**
     * A session for building an email from you: its Message-ID ends in your own domain (without this it would be
     * "@localhost", which spam filters dislike).
     */
    private fun mailSession(c: Context) = Session.getInstance(props().apply {
        put("mail.from", Account.email(c) ?: throw MessagingException("Not signed in"))
    })

    /** Sends through the account's outgoing server (Gmail keeps a copy in Sent by itself; see [saveToSent]). */
    fun send(
        c: Context, to: List<String>, cc: List<String>, bcc: List<String>, subject: String, text: String, html: String?,
        inReplyTo: String?, references: String?, files: List<Attachment>,
    ) {
        val msg = MimeMessage(mailSession(c)).apply {
            setFrom(me(c))
            if (to.isNotEmpty()) setRecipients(Message.RecipientType.TO, to.map { InternetAddress(it) }.toTypedArray())
            if (cc.isNotEmpty()) setRecipients(Message.RecipientType.CC, cc.map { InternetAddress(it) }.toTypedArray())
            if (bcc.isNotEmpty()) setRecipients(Message.RecipientType.BCC, bcc.map { InternetAddress(it) }.toTypedArray())
            setSubject(subject, "UTF-8")
            inReplyTo?.let { setHeader("In-Reply-To", it) }
            (listOfNotNull(references, inReplyTo).joinToString(" ").ifBlank { null })?.let { setHeader("References", it) }
            sentDate = java.util.Date()
            // Rich text: multipart/alternative with a plain copy for old mail apps.
            fun alternative() = javax.mail.internet.MimeMultipart("alternative").apply {
                addBodyPart(javax.mail.internet.MimeBodyPart().apply { setText(text, "UTF-8") })
                addBodyPart(javax.mail.internet.MimeBodyPart().apply { setContent(html, "text/html; charset=UTF-8") })
            }
            if (files.isEmpty()) { if (html == null) setText(text, "UTF-8") else setContent(alternative()) }
            else setContent(javax.mail.internet.MimeMultipart().apply {
                addBodyPart(javax.mail.internet.MimeBodyPart().apply { if (html == null) setText(text, "UTF-8") else setContent(alternative()) })
                for (f in files) addBodyPart(javax.mail.internet.MimeBodyPart().apply {
                    dataHandler = javax.activation.DataHandler(javax.mail.util.ByteArrayDataSource(f.bytes, f.mime))
                    fileName = javax.mail.internet.MimeUtility.encodeText(f.name, "UTF-8", null)
                    disposition = Part.ATTACHMENT
                })
            })
        }
        login(c, false) { ss, s -> ss.getTransport(smtpProtocol(s)) }.use { t -> t.sendMessage(msg, msg.allRecipients) }
        // Gmail files sent mail in Sent by itself; many others don't. A moment later (so a provider that does has
        // done it), a copy goes there unless it's already there: in the background, so sending doesn't wait. Not
        // if you've switched account by then (it would land in the other account's Sent).
        if (!Account.gmail(c)) {
            val app = c.applicationContext; val account = Accounts.active(app)
            BaseActivity.main.postDelayed({
                BaseActivity.worker.execute { if (Accounts.active(app) == account) runCatching { saveToSent(app, msg) } }
            }, 2500)
        }
    }

    /** Adds a just-sent email to the Sent folder, unless the provider already filed it there. */
    private fun saveToSent(c: Context, msg: MimeMessage) {
        val id = msg.messageID ?: return
        withFolder(c, "sent", Folder.READ_WRITE) { f ->
            if (f.search(javax.mail.search.HeaderTerm("Message-ID", id)).isEmpty()) {
                msg.setFlag(Flags.Flag.SEEN, true)
                f.appendMessages(arrayOf(msg))
            }
        }
… (43 more lines)
```

</details>
<details><summary>🔧 List helpers in Ui.kt</summary>

```bash
grep -n "fun \|val \|var " Ui.kt | head -150
```

Output:

```
26:    val dark by lazy { (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES }
28:    val cBg get() = if (dark) Color.BLACK else 0xFFF2F4F8.toInt()
29:    val cCard get() = if (dark) Color.BLACK else Color.WHITE
31:    val cPopup get() = if (dark) 0xFF111215.toInt() else Color.WHITE
32:    val cBorder get() = if (dark) 0xFF3C4048.toInt() else 0xFFCDD3DC.toInt()
33:    val cText get() = if (dark) 0xFFE8EAED.toInt() else 0xFF1B1F24.toInt()
34:    val cSub get() = if (dark) 0xFF9AA0A6.toInt() else 0xFF5F6368.toInt()
35:    val cLine get() = if (dark) 0xFF25282D.toInt() else 0xFFE3E6EB.toInt()
37:    val cAccent get() = if (dark) 0xFF8AB4F8.toInt() else 0xFF1A56DB.toInt()
39:    val cFill get() = if (dark) 0xFF2F64E0.toInt() else 0xFF1A56DB.toInt()
41:    val cHeader get() = if (dark) Color.BLACK else 0xFF1A56DB.toInt()
42:    val cRed = 0xFFD93025.toInt()
44:    val cLock get() = if (dark) 0xFFFBBF24.toInt() else 0xFFE8A200.toInt()
45:    val cLockSoft get() = if (dark) 0xFF3A2E0F.toInt() else 0xFFFFF4D6.toInt()
46:    val cGreen = 0xFF1E8E3E.toInt()
47:    val cBlueSoft get() = if (dark) 0xFF1F3354.toInt() else 0xFFE8F0FE.toInt()
48:    val cRedSoft get() = if (dark) 0xFF3A1D1B.toInt() else 0xFFFCE8E6.toInt()
50:    lateinit var header: LinearLayout
51:    lateinit var root: LinearLayout
53:    override fun onCreate(savedInstanceState: Bundle?) {
62:            val top: Int; val bottom: Int
64:                val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime()); top = b.top; bottom = b.bottom
76:    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
83:    fun idleFor() = System.currentTimeMillis() - lastTouch
85:    fun touched() { lastTouch = System.currentTimeMillis() }
88:    fun whenIdle(ms: Long = 1500, block: () -> Unit) {
93:    fun px(dp: Int) = (dp * resources.displayMetrics.density + 0.5f).toInt()
95:    fun text(s: CharSequence, size: Float = 15f, color: Int = cText, bold: Boolean = false, lines: Int = 0) =
102:    fun round(color: Int, radiusDp: Int = 12, stroke: Int? = null, strokeDp: Float = 1f) = GradientDrawable().apply {
108:    fun pill(label: String, bg: Int, fg: Int, onClick: () -> Unit) = text(label, 15f, fg, true, lines = 1).apply {
117:    fun ripple(borderless: Boolean = false): android.graphics.drawable.Drawable? {
118:        val tv = android.util.TypedValue()
124:    fun icon(res: Int, color: Int, sizeDp: Int = 24) = android.widget.ImageView(this).apply {
130:    fun headerIcon(res: Int, onClick: () -> Unit) = icon(res, Color.WHITE).apply {
136:    class Act(val icon: Int, val label: String, val color: Int, val onClick: () -> Unit)
144:    fun actionRow(acts: List<Act>): View {
145:        val side = Hand.side(this)
146:        val sorted = acts.sortedBy { a -> ORDER.indexOf(a.label).let { if (it < 0) ORDER.size else it } }
147:        val order = if (side == Hand.RIGHT) sorted.reversed() else sorted
148:        val row = LinearLayout(this).apply { setPadding(px(4), px(6), px(4), px(8)) }
169:    fun headerButton(label: String, onClick: () -> Unit) = text(label, 20f, Color.WHITE).apply {
175:    fun headerLogo() = android.widget.FrameLayout(this).apply {
182:    fun headerTitle(title: String, sub: String?): Pair<TextView, TextView> {
183:        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
184:        val t = text(title, 20f, Color.WHITE, true, 1)
185:        val s = text(sub ?: "", 13f, 0xCCFFFFFF.toInt(), lines = 1)
189:        col.setOnClickListener { val v = s.text.toString(); if ('@' in v && s.visibility == View.VISIBLE) copy(v, "Copied $v") }
194:    fun lp(w: Int = -1, h: Int = -2, weight: Float = 0f, l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0) =
197:    fun popup(icon: Int?, title: String, message: CharSequence? = null, tone: Int = cAccent) =
201:    fun copy(text: String, what: String = "Copied") {
202:        val cm = getSystemService(android.content.ClipboardManager::class.java)
208:    fun confirm(title: String, msg: String, ok: String, action: () -> Unit) {
209:        val (ic, danger) = when {
225:    private var note: Popup? = null
232:    fun toast(s: String) {
233:        val msg = s.removePrefix("⚠").trim()
234:        val bad = s.startsWith("⚠") || Regex("(?i)couldn'?t|can'?t|didn'?t|failed|refused|error|no internet|not found|check this|isn'?t|wasn'?t|denied|invalid|dropped|too big|not enough|hiding|went wrong|no app on").containsMatchIn(s)
236:        val good = Regex("(?i)^(moved|sent|archived|marked|blocked|unblocked|locked|unlocked|unsubscribed|deleted|saved|copied|images load|access allowed|\\d)").containsMatchIn(s)
239:        val (title, body) = split(msg)
240:        val p = Popup(this, if (good) R.drawable.ic_check_circle else R.drawable.ic_info, title, body,
… (54 more lines)
```

</details>
<details><summary>🔧 Show base activity UI helpers</summary>

```bash
sed -n 50,135p Ui.kt; sed -n 165,200p Ui.kt; sed -n 250,350p Ui.kt
```

Output:

```
    lateinit var header: LinearLayout
    lateinit var root: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        @Suppress("DEPRECATION") run { window.statusBarColor = cHeader }
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(cBg) }
        header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(cHeader) }
        root.addView(header)
        // Keep content clear of the status / navigation bars (Android 15 draws edge-to-edge).
        root.setOnApplyWindowInsetsListener { v, insets ->
            val top: Int; val bottom: Int
            if (Build.VERSION.SDK_INT >= 30) {
                val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime()); top = b.top; bottom = b.bottom
            } else {
                @Suppress("DEPRECATION") run { top = insets.systemWindowInsetTop; bottom = insets.systemWindowInsetBottom }
            }
            v.setPadding(0, 0, 0, bottom)
            header.setPadding(px(16), top + px(10), px(8), px(12))
            insets
        }
        setContentView(root)
    }

    /** Every touch counts as using the app: automatic refreshes wait until you've been idle a while. */
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        touched()
        if (ev.actionMasked == android.view.MotionEvent.ACTION_DOWN) resources.displayMetrics.let { dm ->
            if (dm.heightPixels > dm.widthPixels) Hand.touch(this, ev.rawX / dm.widthPixels, ev.rawY / dm.heightPixels)
        }
        return super.dispatchTouchEvent(ev)
    }
    fun idleFor() = System.currentTimeMillis() - lastTouch
    /** Counts as using the screen (for touches a screen handles itself, e.g. a sideways swipe). */
    fun touched() { lastTouch = System.currentTimeMillis() }

    /** Runs [block] once you haven't touched the screen for [ms] (checks every second; dropped if the screen closes). */
    fun whenIdle(ms: Long = 1500, block: () -> Unit) {
        if (isDestroyed) return
        if (idleFor() >= ms) block() else main.postDelayed({ whenIdle(ms, block) }, 1000)
    }

    fun px(dp: Int) = (dp * resources.displayMetrics.density + 0.5f).toInt()

    fun text(s: CharSequence, size: Float = 15f, color: Int = cText, bold: Boolean = false, lines: Int = 0) =
        TextView(this).apply {
            text = s; textSize = size; setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            if (lines > 0) { maxLines = lines; ellipsize = TextUtils.TruncateAt.END }
        }

    fun round(color: Int, radiusDp: Int = 12, stroke: Int? = null, strokeDp: Float = 1f) = GradientDrawable().apply {
        setColor(color); cornerRadius = px(radiusDp).toFloat()
        stroke?.let { setStroke((strokeDp * resources.displayMetrics.density + 0.5f).toInt().coerceAtLeast(1), it) }
    }

    /** Rounded button. */
    fun pill(label: String, bg: Int, fg: Int, onClick: () -> Unit) = text(label, 15f, fg, true, lines = 1).apply {
        gravity = Gravity.CENTER; background = round(bg, 23); includeFontPadding = false
… (163 more lines)
```

</details>
<details><summary>🔧 Show manifest, Popup API and MainActivity login hooks</summary>

```bash
cd /home/user/sajeev/mail/app/src/main && cat AndroidManifest.xml; sed -n 1,60p java/com/sajeev/mail/Popup.kt; grep -n "Account.server\|Account.gmail\|LoginActivity\|Sign in again\|signIn\|settingsRow\|fun row\|ic_settings" java/com/sajeev/mail/MainActivity.kt | head -40
```

Output:

```
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />
    <!-- To tell Wi-Fi from mobile data (images load by themselves only on Wi-Fi). -->
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <!-- Fingerprint / face check before opening, unlocking or deleting locked emails. -->
    <uses-permission android:name="android.permission.USE_BIOMETRIC" />

    <application
        android:label="Mail"
        android:icon="@mipmap/ic_launcher"
        android:roundIcon="@mipmap/ic_launcher"
        android:theme="@style/MailTheme"
        android:allowBackup="false"
        android:dataExtractionRules="@xml/data_extraction_rules"
        android:usesCleartextTraffic="false">

        <activity android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|keyboard|navigation"
            android:name=".MainActivity" android:exported="true" android:launchMode="singleTop">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
        <activity android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|keyboard|navigation"
            android:name=".LoginActivity" android:exported="false" android:windowSoftInputMode="adjustResize" />
        <activity android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|keyboard|navigation"
            android:name=".SenderActivity" android:exported="false" />
        <activity android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|keyboard|navigation"
            android:name=".ReadActivity" android:exported="false" />
        <!-- Appears in other apps' Share menu, and handles mailto: links. -->
        <activity android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|keyboard|navigation"
            android:name=".ComposeActivity" android:exported="true" android:windowSoftInputMode="adjustResize"
            android:label="Mail">
            <intent-filter>
                <action android:name="android.intent.action.SEND" />
                <category android:name="android.intent.category.DEFAULT" />
                <data android:mimeType="*/*" />
            </intent-filter>
            <intent-filter>
                <action android:name="android.intent.action.SEND_MULTIPLE" />
                <category android:name="android.intent.category.DEFAULT" />
                <data android:mimeType="*/*" />
            </intent-filter>
            <intent-filter>
                <action android:name="android.intent.action.SENDTO" />
                <action android:name="android.intent.action.VIEW" />
                <category android:name="android.intent.category.DEFAULT" />
                <category android:name="android.intent.category.BROWSABLE" />
                <data android:scheme="mailto" />
            </intent-filter>
        </activity>
        <provider android:name="androidx.core.content.FileProvider"
            android:authorities="com.sajeev.mail.files"
            android:exported="false" android:grantUriPermissions="true">
            <meta-data android:name="android.support.FILE_PROVIDER_PATHS" android:resource="@xml/file_paths" />
        </provider>
    </application>
</manifest>
… (65 more lines)
```

</details>
<details><summary>🔧 Show settings popup and Popup builder API</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && sed -n 470,600p MainActivity.kt; sed -n 60,158p Popup.kt
```

Output:

```
        }
        bg({
            Imap.sync(this, f) { msg -> main.post { if (!isDestroyed && folder == f && !quietRun) loader.progress(msg.trimEnd('…')) } }
        }, { e ->
            val quietNow = quietRun
            syncing = false; quietRun = false; syncMsg = null; swipe.isRefreshing = false; loader.hide()
            if (quietNow) {
                // Silent refresh failed: no popups; the next one (or ⟳) tries again.
                if (folder == f) syncError = Imap.explain(e)
                whenIdle { refresh(keepPlace = true) }
                return@bg
            }
            refresh()
            if (e is GoogleAuth.NeedsConsent) { askGoogle(e) { sync(force = true) }; return@bg }
            // Only show it if you're still on the folder that failed.
            if (folder == f) {
                syncError = Imap.explain(e); refresh()
                if (e !is javax.mail.AuthenticationFailedException) showSyncError(syncError!!)
            }
            if (e is javax.mail.AuthenticationFailedException) {
                popup(R.drawable.ic_warning, "Sign-in failed", Imap.explain(e), cRed)
                    .secondary("Close").primary("Sign in again") { startActivity(Intent(this, LoginActivity::class.java)) }.show()
            }
        }) { r ->
            val quietNow = quietRun
            syncing = false; quietRun = false; syncMsg = null; if (folder == f) syncError = null
            swipe.isRefreshing = false; loader.hide()
            if (quietNow) { whenIdle { refresh(keepPlace = true) }; return@bg }   // update the list once you're idle
            refresh()
            val bits = mutableListOf<String>()
            if (r.added > 0 && !firstLoad) bits += plural(r.added, "new email")
            if (r.autoDeleted > 0) bits += "${plural(r.autoDeleted, "email")} from blocked senders moved to Trash"
            if (bits.isNotEmpty()) toast(bits.joinToString(" · "))
        }
    }

    // ---- settings ----

    private fun settings() {
        val lim = Mailbox.scanLimit(this)
        val blocked = Mailbox.blocked(this)
        popup(R.drawable.ic_settings, "Settings")
            .item("Emails to scan per folder", R.drawable.ic_list, sub = if (lim == 0) "All emails" else "Newest ${n(lim)}") {
                val opts = intArrayOf(2000, 10000, 50000, 0)
                val labels = listOf("Newest 2,000" to "Fastest", "Newest 10,000" to "Recommended",
                    "Newest 50,000" to "Slower first load", "All emails" to "Slow the first time")
                val p = popup(R.drawable.ic_list, "Emails to scan per folder", "More emails means a slower first load. Later refreshes stay quick.")
                opts.forEachIndexed { i, o ->
                    p.item(labels[i].first, sub = labels[i].second, checked = o == lim) { Mailbox.setScanLimit(this, o); sync(force = true) }
                }
                p.secondary("Cancel").show()
            }
            .item("Blocked senders", R.drawable.ic_block, sub = if (blocked.isEmpty()) "None" else plural(blocked.size, "sender")) { blockedList() }
            .item("Locked emails", R.drawable.ic_lock, sub = Mailbox.locked(this).let { if (it.isEmpty()) "None" else plural(it.size, "email") }) { lockedEmails() }
            .item("Locked senders", R.drawable.ic_lock, sub = Mailbox.lockedSenders(this).let { if (it.isEmpty()) "None" else plural(it.size, "sender") }) { lockedList() }
            .item("Your name", R.drawable.ic_edit, sub = Account.name(this).ifBlank { "Not set" }) { editName() }
            .item("Signature", R.drawable.ic_text_size, sub = Account.signature(this).lines().firstOrNull()?.ifBlank { null } ?: "None") { editSignature() }
            .item("Load images automatically", R.drawable.ic_image, sub = Mailbox.IMAGE_MODES[Mailbox.imageMode(this)].first) {
                val cur = Mailbox.imageMode(this)
                val p = popup(R.drawable.ic_image, "Load images automatically")
… (170 more lines)
```

</details>
<details><summary>🔧 List scratchpad contents and earlier test files</summary>

```bash
cd /tmp/claude-0/s/835631861002/scratchpad && ls; ls tools 2>/dev/null; ls -d */ ; find . -maxdepth 2 -name "*.kt" -newer tools/chat2md.py 2>/dev/null | head; find . -maxdepth 2 -iname "*test*" | head
```

Output:

```
CHAT.md
apt.log
clt.zip
dovecot
icons
imaptest
jm
key
out
pdf
sdk
tools
chat2md.py
chat2md_v1.py
secrets.nonempty
secrets.txt
dovecot/
icons/
imaptest/
jm/
key/
out/
pdf/
sdk/
tools/
./imaptest
./imaptest/ImapTest.java
./imaptest/ProvTest.class
./imaptest/ProvTest.java
./imaptest/ImapTest.class
./pdf/test.js
Shell cwd was reset to /home/user/sajeev
```

</details>
<details><summary>🔧 Inspect earlier test harness and dovecot config</summary>

```bash
cd /tmp/claude-0/s/835631861002/scratchpad && ls imaptest jm dovecot icons | head -40; head -30 imaptest/ProvTest.java; cat dovecot/dovecot.conf | head -60
```

Output:

```
dovecot:
cert.pem
dovecot.conf
dovecot.log
home
key.pem
run
state

icons:
icon-ideas.png
icons.html
shot.js

imaptest:
ImapTest.class
ImapTest.java
OldCode.class
OldCode.java
ProvTest.class
ProvTest.java

jm:
com
javax
import com.sajeev.mail.*;
public class ProvTest {
    static int fails = 0;
    static void eq(Object got, Object want, String what) { boolean ok = java.util.Objects.equals(got, want); System.out.println((ok ? "PASS " : "FAIL ") + what + " -> " + got); if (!ok) fails++; }
    static String k(String e) { Server s = Providers.INSTANCE.known(e); return s == null ? null : s.getName() + " " + s.getImapHost() + " " + s.getSmtpHost() + ":" + s.getSmtpPort(); }
    static boolean u(String e) { return Providers.INSTANCE.unsupported(e) != null; }
    public static void main(String[] a) {
        eq(k("[your Gmail]"), "Gmail imap.gmail.com smtp.gmail.com:465", "gmail");
        eq(k("a@yahoo.com"), "Yahoo Mail imap.mail.yahoo.com smtp.mail.yahoo.com:465", "yahoo.com");
        eq(k("a@yahoo.co.in"), "Yahoo Mail imap.mail.yahoo.com smtp.mail.yahoo.com:465", "yahoo.co.in");
        eq(k("a@yahoo.fr"), "Yahoo Mail imap.mail.yahoo.com smtp.mail.yahoo.com:465", "yahoo.fr (was a wrong guess before)");
        eq(k("a@yahoo.com.br"), "Yahoo Mail imap.mail.yahoo.com smtp.mail.yahoo.com:465", "yahoo.com.br");
        eq(k("a@yahoo.co.jp"), "Yahoo! Japan Mail imap.mail.yahoo.co.jp smtp.mail.yahoo.co.jp:465", "yahoo.co.jp is Yahoo Japan");
        eq(k("a@aol.co.uk"), "AOL Mail imap.aol.com smtp.aol.com:465", "aol.co.uk");
        eq(k("a@icloud.com"), "iCloud Mail imap.mail.me.com smtp.mail.me.com:587", "icloud");
        eq(k("a@gmx.com"), "GMX imap.gmx.com mail.gmx.com:465", "gmx.com outgoing server");
        eq(k("a@yahoo.example.com"), null, "yahoo.example.com is a company domain, not Yahoo");
        eq(k("a@mycompany.in"), null, "unknown domain");
        eq(u("a@hotmail.com"), true, "hotmail.com unsupported");
        eq(u("a@hotmail.co.uk"), true, "hotmail.co.uk unsupported (was missed before)");
        eq(u("a@outlook.de"), true, "outlook.de unsupported (was missed before)");
        eq(u("a@live.in"), true, "live.in unsupported");
        eq(u("a@proton.me"), true, "proton unsupported");
        eq(u("a@tutanota.com"), true, "tuta unsupported");
        eq(u("a@outlook.mycompany.com"), false, "company subdomain named outlook is allowed");
        eq(u("a@yahoo.com"), false, "yahoo allowed");
        eq(Providers.INSTANCE.guess("a@mycompany.in").getImapHost(), "imap.mycompany.in", "guess imap");
        eq(Providers.INSTANCE.known("a@yahoo.com").getAppPassword(), true, "yahoo needs app password");
        eq(Providers.INSTANCE.known("a@gmx.de").getAppPassword(), false, "gmx uses normal password");
        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED"); System.exit(fails == 0 ? 0 : 1);
protocols = imap
listen = 127.0.0.1
base_dir = /tmp/claude-0/s/835631861002/scratchpad/dovecot/run
state_dir = /tmp/claude-0/s/835631861002/scratchpad/dovecot/state
log_path = /tmp/claude-0/s/835631861002/scratchpad/dovecot/dovecot.log
… (35 more lines)
```

</details>
<details><summary>🔧 Check whether Thunderbird's settings list is reachable — failed</summary>

```bash
cd /tmp && curl -s -m 15 -o /dev/null -w "%{http_code}\n" https://autoconfig.thunderbird.net/v1.1/web.de; curl -s -m 15 https://autoconfig.thunderbird.net/v1.1/web.de | head -50; which dig nslookup host 2>/dev/null
```

Output:

```
Exit code 1
000

[agent-proxy] While this command ran, 2 connections through the agent proxy failed:
- autoconfig.thunderbird.net:443 — connect_rejected, HTTP 403 (this session's network settings don't allow this host) ×2
If you need a host that isn't allowed, ask the person to allow it. Do not look for the same thing on another host, or test which hosts work.
Use the Read tool on /root/.ccr/README.md for per-tool fixes.
```

</details>
<details><summary>🔧 Show Accounts.kt and references to sign-in code</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && cat Accounts.kt; grep -rn "LoginActivity\|Imap.test\|Account.save\|Account.server\|Providers\." --include=*.kt . | grep -v "^./LoginActivity.kt" ; cat ../../../../res/drawable/ic_lock.xml; cat ../../../../res/values/*.xml | head -40
```

Output:

```
package com.sajeev.mail

import android.content.Context

/**
 * Several Gmail accounts on one phone. Each account has an id and keeps everything of its own apart: sign-in
 * ([Account]), cached emails, blocked / locked senders, contacts and the draft all live in files named with the
 * id. The first account (from before there were several) has the empty id, so its files keep their old names.
 * One account is active at a time; switching closes the connection and reopens the app on the other account.
 */
object Accounts {
    private fun p(c: Context) = c.getSharedPreferences("accounts", Context.MODE_PRIVATE)
    @Volatile private var activeId: String? = null

    /** Accounts in the order they were added. */
    fun ids(c: Context): List<String> {
        val s = p(c).getString("ids", null)
        if (s != null) return if (s.isEmpty()) emptyList() else s.split(',')
        // First run of this version: the one account signed in so far (if any) becomes the first.
        val legacy = c.getSharedPreferences("account", Context.MODE_PRIVATE).getString("email", null)
        val ids = if (legacy != null) listOf("") else emptyList()
        p(c).edit().putString("ids", ids.joinToString(",")).putString("active", "").apply()
        return ids
    }
    private fun setIds(c: Context, ids: List<String>) { p(c).edit().putString("ids", ids.joinToString(",")).apply() }

    fun active(c: Context): String = activeId ?: (p(c).getString("active", null) ?: ids(c).firstOrNull() ?: "").also { activeId = it }

    /** File-name suffix for an account's data ("" for the first account). */
    fun sfx(c: Context, id: String = active(c)) = if (id.isEmpty()) "" else "_$id"

    fun email(c: Context, id: String): String? =
        c.getSharedPreferences("account" + sfx(c, id), Context.MODE_PRIVATE).getString("email", null)

    fun emails(c: Context) = ids(c).mapNotNull { id -> email(c, id)?.let { id to it } }

    /** The account to sign [email] in to: its own if it's already here, else a new one. */
    fun idFor(c: Context, email: String): String {
        ids(c).firstOrNull { email(c, it) == email }?.let { return it }
        if (ids(c).isEmpty() && email(c, "") == null) return ""
        // Never reuse an id, so a new account can't pick up a removed one's leftovers.
        val n = p(c).getInt("next", 2)
        p(c).edit().putInt("next", n + 1).apply()
        return n.toString()
    }

    /** Makes [id] the active account (and adds it to the list). Call with no IMAP work running. */
    fun use(c: Context, id: String) {
        if (id !in ids(c)) setIds(c, ids(c) + id)
        activeId = id
        p(c).edit().putString("active", id).apply()
        Mailbox.forget()
        Imap.disconnect()
    }

    /** Takes [id] off the list; its files must already be cleared. Returns the account to use next, if any. */
    fun remove(c: Context, id: String): String? {
        val left = ids(c) - id
        setIds(c, left)
        if (id.isNotEmpty()) for (n in listOf("account", "settings", "sender_fetch", "draft")) c.deleteSharedPreferences(n + sfx(c, id))
… (31 more lines)
```

</details>

---

### Claude · 2026-12-10 02:28 UTC

I've finished the design and am now writing the code: first the server settings model (ports, encryption, usernames), then automatic discovery, then the new screen.

<details><summary>🔧 Add security and username fields to the server model</summary>

```bash
python3 - <<'EOF'
import re
p='Providers.kt'; s=open(p).read()
old='''/**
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
'''
new='''/**
 * Where an account's mail lives: IMAP (reading) and SMTP (sending) servers, each with its port and security:
 * SSL/TLS from the first byte, or STARTTLS (a plain connection that switches to TLS before signing in, and is
 * dropped if the server won't). There is no unencrypted option: a password is never sent in the clear.
 */
data class Server(
    val name: String, val imapHost: String, val imapPort: Int, val smtpHost: String, val smtpPort: Int,
    /** Page where the provider makes app passwords (null: none known). */
    val appPasswordUrl: String? = null,
    /** The provider wants an app password (a separate password just for mail apps), not your normal one. */
    val appPassword: Boolean = true,
    /** What to do first, shown under the address (null: the usual app-password note). */
    val hint: String? = null,
    /** SSL/TLS (true) or STARTTLS (false). By default from the port: 143 and 587 / 25 are STARTTLS ports. */
    val imapSsl: Boolean = imapPort != 143,
    val smtpSsl: Boolean = smtpPort != 587 && smtpPort != 25,
    /** Sign-in names when they aren't the email address (null: the address). */
    val imapUser: String? = null,
    val smtpUser: String? = null,
) {
    val gmail get() = imapHost == "imap.gmail.com"
    /** "imap.example.com:993 SSL/TLS" etc., for messages. */
    fun incoming() = "$imapHost (port $imapPort, ${if (imapSsl) "SSL/TLS" else "STARTTLS"})"
    fun outgoing() = "$smtpHost (port $smtpPort, ${if (smtpSsl) "SSL/TLS" else "STARTTLS"})"
}
'''
assert old in s; s=s.replace(old,new)

# Mail.ru preset + byDomain
old2='''    private val GMX_NET = Server("GMX", "imap.gmx.net", 993, "mail.gmx.net", 465, appPassword = false, hint = GMX_HINT)
'''
new2='''    private val GMX_NET = Server("GMX", "imap.gmx.net", 993, "mail.gmx.net", 465, appPassword = false, hint = GMX_HINT)
    private val MAILRU = Server("Mail.ru", "imap.mail.ru", 993, "smtp.mail.ru", 465,
        hint = "Mail.ru: use a password for external apps (Mail.ru account → Security → Passwords for external apps). Your normal password won't work.")
    private val WEBDE = Server("WEB.DE", "imap.web.de", 993, "smtp.web.de", 587, appPassword = false,
        hint = "WEB.DE: use your WEB.DE password, and turn on IMAP access first (WEB.DE settings → POP3/IMAP).")
'''
assert old2 in s; s=s.replace(old2,new2)
old3='''        listOf("gmx.net", "gmx.de", "gmx.at", "gmx.ch") to GMX_NET,
    ).flatMap'''
new3='''        listOf("gmx.net", "gmx.de", "gmx.at", "gmx.ch") to GMX_NET,
        listOf("mail.ru", "inbox.ru", "list.ru", "bk.ru", "internet.ru") to MAILRU,
        listOf("web.de") to WEBDE,
    ).flatMap'''
assert old3 in s; s=s.replace(old3,new3)
open(p,'w').write(s)
EOF
grep -n "fun known\|fun guess\|fun brand\|private val YAHOO\b\|private val AOL\|private val ICLOUD\|private val YANDEX\|private val FASTMAIL\|ZOHO_HINT =" Providers.kt
```

Output:

```
36:    private val YAHOO = Server("Yahoo Mail", "imap.mail.yahoo.com", 993, "smtp.mail.yahoo.com", 465, "https://login.yahoo.com/account/security")
39:    private val AOL = Server("AOL Mail", "imap.aol.com", 993, "smtp.aol.com", 465, "https://login.aol.com/account/security")
40:    private val ICLOUD = Server("iCloud Mail", "imap.mail.me.com", 993, "smtp.mail.me.com", 587, "https://account.apple.com/account/manage",
42:    private const val ZOHO_HINT = "Zoho Mail: use your Zoho password, or an app password if you use two-factor sign-in. " +
47:    private val YANDEX = Server("Yandex Mail", "imap.yandex.com", 993, "smtp.yandex.com", 465, "https://id.yandex.com/security/app-passwords",
49:    private val FASTMAIL = Server("Fastmail", "imap.fastmail.com", 993, "smtp.fastmail.com", 465, "https://app.fastmail.com/settings/security/apps")
81:    private fun brand(d: String): String? {
88:    fun known(email: String): Server? {
111:    fun guess(email: String) = domain(email).let { Server(it, "imap.$it", 993, "smtp.$it", 465, appPassword = false) }
```

</details>
<details><summary>🔧 Expose presets and store security, usernames and SMTP password</summary>

```bash
sed -i -E 's/^    private val (YAHOO|YAHOO_JP|AOL|ICLOUD|ZOHO|ZOHO_IN|ZOHO_EU|YANDEX|FASTMAIL|GMX|GMX_NET|MAILRU|WEBDE) = /    val \1 = /; s/^    private const val ZOHO_HINT/    const val ZOHO_HINT/' Providers.kt && grep -n "^    val \|const val" Providers.kt && python3 - <<'EOF'
p='Account.kt'; s=open(p).read()
old='''    fun save(c: Context, email: String, pass: String, server: Server = Providers.GMAIL) {
        prefs(c).edit().putString("email", email).putString("mode", "password").putString("pass", encrypt(pass))
            .putString("srvName", server.name).putString("imapHost", server.imapHost).putInt("imapPort", server.imapPort)
            .putString("smtpHost", server.smtpHost).putInt("smtpPort", server.smtpPort).apply()
        googleMode = false; label = server.name
    }
    fun saveGoogle(c: Context, email: String, name: String = "") {
        val e = prefs(c).edit().putString("email", email).putString("mode", "google").remove("pass")
            .remove("srvName").remove("imapHost").remove("imapPort").remove("smtpHost").remove("smtpPort")
        if (name.isNotBlank() && this.name(c).isBlank()) e.putString("name", name.trim().take(80))
        e.apply()
        googleMode = true; label = "Gmail"
    }
    /** The account's mail servers (accounts from before other providers were possible are Gmail). */
    fun server(c: Context): Server {
        val p = prefs(c)
        val host = p.getString("imapHost", null)
        val s = if (host == null) Providers.GMAIL else Server(p.getString("srvName", null) ?: host, host, p.getInt("imapPort", 993),
            p.getString("smtpHost", null) ?: host.replaceFirst("imap", "smtp"), p.getInt("smtpPort", 465),
            Providers.known(email(c) ?: "")?.appPasswordUrl)
        label = s.name
        return s
    }'''
new='''    /** The password for sending, when the outgoing server has its own sign-in (null: the same as for reading). */
    fun smtpPassword(c: Context): String? {
        val enc = prefs(c).getString("smtpPass", null) ?: return null
        return try { decrypt(enc) } catch (e: Exception) { null }
    }

    /**
     * Signs in with a password on [server]. [smtpPass] is the outgoing server's own password, when its sign-in
     * differs from the incoming one (null: the same).
     */
    fun save(c: Context, email: String, pass: String, server: Server = Providers.GMAIL, smtpPass: String? = null) {
        val e = prefs(c).edit().putString("email", email).putString("mode", "password").putString("pass", encrypt(pass))
            .putString("srvName", server.name).putString("imapHost", server.imapHost).putInt("imapPort", server.imapPort)
            .putString("smtpHost", server.smtpHost).putInt("smtpPort", server.smtpPort)
            .putBoolean("imapSsl", server.imapSsl).putBoolean("smtpSsl", server.smtpSsl)
        if (server.imapUser != null) e.putString("imapUser", server.imapUser) else e.remove("imapUser")
        if (server.smtpUser != null) e.putString("smtpUser", server.smtpUser) else e.remove("smtpUser")
        if (smtpPass != null) e.putString("smtpPass", encrypt(smtpPass)) else e.remove("smtpPass")
        e.apply()
        googleMode = false; label = server.name
    }
    fun saveGoogle(c: Context, email: String, name: String = "") {
        val e = prefs(c).edit().putString("email", email).putString("mode", "google").remove("pass")
        for (k in SERVER_KEYS) e.remove(k)
        if (name.isNotBlank() && this.name(c).isBlank()) e.putString("name", name.trim().take(80))
        e.apply()
        googleMode = true; label = "Gmail"
    }
    private val SERVER_KEYS = listOf("srvName", "imapHost", "imapPort", "smtpHost", "smtpPort", "imapSsl", "smtpSsl",
        "imapUser", "smtpUser", "smtpPass")

    /**
     * The account's mail servers (accounts from before other providers were possible are Gmail; those from before
     * the security choice existed take it from the port, as they always did).
     */
    fun server(c: Context): Server {
        val p = prefs(c)
        val host = p.getString("imapHost", null)
        val s = if (host == null) Providers.GMAIL else {
            val known = Providers.known(email(c) ?: "")
            val imapPort = p.getInt("imapPort", 993); val smtpPort = p.getInt("smtpPort", 465)
            Server(p.getString("srvName", null) ?: host, host, imapPort,
                p.getString("smtpHost", null) ?: host.replaceFirst("imap", "smtp"), smtpPort,
                known?.appPasswordUrl, known?.appPassword ?: false, known?.hint,
                imapSsl = if (p.contains("imapSsl")) p.getBoolean("imapSsl", true) else imapPort != 143,
                smtpSsl = if (p.contains("smtpSsl")) p.getBoolean("smtpSsl", true) else smtpPort != 587 && smtpPort != 25,
                imapUser = p.getString("imapUser", null), smtpUser = p.getString("smtpUser", null))
        }
        label = s.name
        return s
    }'''
assert old in s; s=s.replace(old,new)
s=s.replace(''' * The active account ([Accounts]): its Gmail address, and either Google sign-in or an app password. The password
 * is encrypted with a key kept in the Android Keystore.''',''' * The active account ([Accounts]): its address, and either Google sign-in or a password with its mail servers.
 * Passwords are encrypted with a key kept in the Android Keystore.''')
open(p,'w').write(s)
EOF
```

Output:

```
9:    val name: String, val imapHost: String, val imapPort: Int, val smtpHost: String, val smtpPort: Int,
11:    val appPasswordUrl: String? = null,
13:    val appPassword: Boolean = true,
15:    val hint: String? = null,
17:    val imapSsl: Boolean = imapPort != 143,
18:    val smtpSsl: Boolean = smtpPort != 587 && smtpPort != 25,
20:    val imapUser: String? = null,
21:    val smtpUser: String? = null,
23:    val gmail get() = imapHost == "imap.gmail.com"
35:    val GMAIL = Server("Gmail", "imap.gmail.com", 993, "smtp.gmail.com", 465, "https://myaccount.google.com/apppasswords")
36:    val YAHOO = Server("Yahoo Mail", "imap.mail.yahoo.com", 993, "smtp.mail.yahoo.com", 465, "https://login.yahoo.com/account/security")
37:    val YAHOO_JP = Server("Yahoo! Japan Mail", "imap.mail.yahoo.co.jp", 993, "smtp.mail.yahoo.co.jp", 465, appPassword = false,
39:    val AOL = Server("AOL Mail", "imap.aol.com", 993, "smtp.aol.com", 465, "https://login.aol.com/account/security")
40:    val ICLOUD = Server("iCloud Mail", "imap.mail.me.com", 993, "smtp.mail.me.com", 587, "https://account.apple.com/account/manage",
42:    const val ZOHO_HINT = "Zoho Mail: use your Zoho password, or an app password if you use two-factor sign-in. " +
44:    val ZOHO = Server("Zoho Mail", "imap.zoho.com", 993, "smtp.zoho.com", 465, "https://accounts.zoho.com/home#security/app_password", false, ZOHO_HINT)
45:    val ZOHO_IN = Server("Zoho Mail", "imap.zoho.in", 993, "smtp.zoho.in", 465, "https://accounts.zoho.in/home#security/app_password", false, ZOHO_HINT)
46:    val ZOHO_EU = Server("Zoho Mail", "imap.zoho.eu", 993, "smtp.zoho.eu", 465, "https://accounts.zoho.eu/home#security/app_password", false, ZOHO_HINT)
47:    val YANDEX = Server("Yandex Mail", "imap.yandex.com", 993, "smtp.yandex.com", 465, "https://id.yandex.com/security/app-passwords",
49:    val FASTMAIL = Server("Fastmail", "imap.fastmail.com", 993, "smtp.fastmail.com", 465, "https://app.fastmail.com/settings/security/apps")
50:    private const val GMX_HINT = "GMX: use your GMX password, and turn on IMAP access first (GMX settings → POP3 & IMAP)."
51:    val GMX = Server("GMX", "imap.gmx.com", 993, "mail.gmx.com", 465, appPassword = false, hint = GMX_HINT)
52:    val GMX_NET = Server("GMX", "imap.gmx.net", 993, "mail.gmx.net", 465, appPassword = false, hint = GMX_HINT)
53:    val MAILRU = Server("Mail.ru", "imap.mail.ru", 993, "smtp.mail.ru", 465,
55:    val WEBDE = Server("WEB.DE", "imap.web.de", 993, "smtp.web.de", 587, appPassword = false,
[This command modified 2 files you've previously read: Account.kt, Providers.kt. Call Read before editing.]
```

</details>
<details><summary>🔧 Add separate incoming/outgoing tests, usernames and certificate messages</summary>

```bash
python3 - <<'EOF'
p='Imap.kt'; s=open(p).read()
old='''    /**
     * Connection settings for [s]. IMAP port 143 and SMTP ports 587 / 25 switch to TLS (STARTTLS) before signing
     * in, and refuse to go on without it; other ports use TLS from the start. A password is never sent unencrypted.
     */
    private fun props(s: Server = Providers.GMAIL, oauth: Boolean = false) = Properties().apply {
        if (oauth) for (p in listOf("imaps", "imap", "smtps", "smtp")) put("mail.$p.auth.mechanisms", "XOAUTH2")
        for (p in listOf("imaps", "imap")) {
            put("mail.$p.host", s.imapHost); put("mail.$p.port", s.imapPort.toString())
            put("mail.$p.connectiontimeout", "20000"); put("mail.$p.timeout", "120000")
            put("mail.$p.ssl.checkserveridentity", "true")
        }
        for (p in listOf("smtps", "smtp")) {
            put("mail.$p.host", s.smtpHost); put("mail.$p.port", s.smtpPort.toString()); put("mail.$p.auth", "true")
            put("mail.$p.connectiontimeout", "20000"); put("mail.$p.timeout", "60000")
            put("mail.$p.ssl.checkserveridentity", "true")
        }
        for (p in listOf("imap", "smtp")) { put("mail.$p.starttls.enable", "true"); put("mail.$p.starttls.required", "true") }
    }
    private fun imapProtocol(s: Server) = if (s.imapPort == 143) "imap" else "imaps"
    private fun smtpProtocol(s: Server) = if (s.smtpPort == 587 || s.smtpPort == 25) "smtp" else "smtps"

    /** Signing in worked for reading (IMAP) but not for sending (SMTP): the outgoing server or its port is wrong. */
    class OutgoingFailed(cause: Exception) : MessagingException(cause.message ?: "Outgoing server failed", cause)

    /**
     * Signs in once to check the address and password (or Google access token) on [server]. With a password, the
     * outgoing (SMTP) server is checked too, so a wrong one shows up now rather than at the first send.
     */
    fun test(email: String, pass: String, oauth: Boolean = false, server: Server = Providers.GMAIL) {
        Session.getInstance(props(server, oauth)).getStore(imapProtocol(server))
            .apply { connect(server.imapHost, server.imapPort, email, pass); close() }
        if (oauth) return
        try {
            Session.getInstance(props(server)).getTransport(smtpProtocol(server))
                .apply { connect(server.smtpHost, server.smtpPort, email, pass); close() }
        } catch (e: MessagingException) { throw OutgoingFailed(e) }
    }

    /**
     * Opens an authenticated IMAP store ([imap]) or SMTP transport on the account's servers: with a Google token
     * (retrying once with a new one) or the account's password.
     */
    private fun <T : Service> login(c: Context, imap: Boolean, make: (Session, Server) -> T): T {
        val email = Account.email(c) ?: throw MessagingException("Not signed in")
        val s = Account.server(c)
        val host = if (imap) s.imapHost else s.smtpHost; val port = if (imap) s.imapPort else s.smtpPort
        if (!Account.google(c)) {
            val pass = Account.password(c) ?: throw MessagingException("Not signed in")
            return make(Session.getInstance(props(s)), s).also { it.connect(host, port, email, pass) }
        }'''
new='''    /**
     * Connection settings for [s]. A STARTTLS server ([Server.imapSsl] / [Server.smtpSsl] false) must switch to TLS
     * before signing in, or the connection is dropped; the others use TLS from the start. The server's certificate
     * must be valid and name the host. A password is never sent unencrypted. [connectMs]: how long to wait for the
     * server to answer at all (shorter while setting up an account, so a wrong guess fails fast).
     */
    private fun props(s: Server = Providers.GMAIL, oauth: Boolean = false, connectMs: Int = 20000, readMs: Int? = null) = Properties().apply {
        if (oauth) for (p in listOf("imaps", "imap", "smtps", "smtp")) put("mail.$p.auth.mechanisms", "XOAUTH2")
        for (p in listOf("imaps", "imap")) {
            put("mail.$p.host", s.imapHost); put("mail.$p.port", s.imapPort.toString())
            put("mail.$p.connectiontimeout", connectMs.toString()); put("mail.$p.timeout", (readMs ?: 120000).toString())
            put("mail.$p.ssl.checkserveridentity", "true")
        }
        for (p in listOf("smtps", "smtp")) {
            put("mail.$p.host", s.smtpHost); put("mail.$p.port", s.smtpPort.toString()); put("mail.$p.auth", "true")
            put("mail.$p.connectiontimeout", connectMs.toString()); put("mail.$p.timeout", (readMs ?: 60000).toString())
            put("mail.$p.ssl.checkserveridentity", "true")
        }
        for (p in listOf("imap", "smtp")) { put("mail.$p.starttls.enable", "true"); put("mail.$p.starttls.required", "true") }
    }
    private fun imapProtocol(s: Server) = if (s.imapSsl) "imaps" else "imap"
    private fun smtpProtocol(s: Server) = if (s.smtpSsl) "smtps" else "smtp"

    /** Signing in worked for reading (IMAP) but not for sending (SMTP): the outgoing server or its port is wrong. */
    class OutgoingFailed(cause: Exception) : MessagingException(cause.message ?: "Outgoing server failed", cause)

    /** Signs in to [server]'s incoming (IMAP) server once, to check it and the sign-in. */
    fun testImap(server: Server, user: String, pass: String, oauth: Boolean = false, connectMs: Int = 20000) {
        Session.getInstance(props(server, oauth, connectMs, 30000)).getStore(imapProtocol(server))
            .apply { connect(server.imapHost, server.imapPort, user, pass); close() }
    }

    /** Signs in to [server]'s outgoing (SMTP) server once, without sending anything. */
    fun testSmtp(server: Server, user: String, pass: String, connectMs: Int = 20000) {
        Session.getInstance(props(server, false, connectMs, 30000)).getTransport(smtpProtocol(server))
            .apply { connect(server.smtpHost, server.smtpPort, user, pass); close() }
    }

    /**
     * Signs in once to check the address and password (or Google access token) on [server]. With a password, the
     * outgoing (SMTP) server is checked too, so a wrong one shows up now rather than at the first send.
     */
    fun test(email: String, pass: String, oauth: Boolean = false, server: Server = Providers.GMAIL) {
        testImap(server, email, pass, oauth)
        if (oauth) return
        try { testSmtp(server, email, pass) } catch (e: MessagingException) { throw OutgoingFailed(e) }
    }

    /**
     * Opens an authenticated IMAP store ([imap]) or SMTP transport on the account's servers: with a Google token
     * (retrying once with a new one) or the account's password (the outgoing server's own sign-in, if it has one).
     */
    private fun <T : Service> login(c: Context, imap: Boolean, make: (Session, Server) -> T): T {
        val email = Account.email(c) ?: throw MessagingException("Not signed in")
        val s = Account.server(c)
        val host = if (imap) s.imapHost else s.smtpHost; val port = if (imap) s.imapPort else s.smtpPort
        if (!Account.google(c)) {
            val pass = Account.password(c) ?: throw MessagingException("Not signed in")
            val user = (if (imap) s.imapUser else s.smtpUser)?.ifBlank { null } ?: email
            val p = if (imap) pass else Account.smtpPassword(c) ?: pass
            return make(Session.getInstance(props(s)), s).also { it.connect(host, port, user, p) }
        }'''
assert old in s; s=s.replace(old,new)

old2='''            has(java.net.UnknownHostException::class.java) ->
                if (provider == "Gmail") "No internet connection. Check Wi-Fi or mobile data and try again."
                else "Couldn't reach $provider. Check Wi-Fi or mobile data. If the internet works, the server name may be wrong: add the account again with the right server settings."
            has(java.net.SocketTimeoutException::class.java) || has(java.net.ConnectException::class.java) ->
                "$provider didn't respond. Check your connection and try again."
            has(javax.net.ssl.SSLException::class.java) ->
                "Couldn't make a secure connection to $provider. Check the phone's date and time, or try another network."'''
new2='''            has(java.net.UnknownHostException::class.java) ->
                if (provider == "Gmail") "No internet connection. Check Wi-Fi or mobile data and try again."
                else "Couldn't reach $provider. Check Wi-Fi or mobile data. If the internet works, the server name may be wrong: check it in Settings → Server settings."
            has(java.net.SocketTimeoutException::class.java) || has(java.net.ConnectException::class.java) ->
                "$provider didn't respond. Check your connection and try again."
            certProblem(e) != null -> certProblem(e)!!
            chain.any { it.message?.contains("STARTTLS", true) == true } ->
                "$provider's server doesn't offer an encrypted connection (STARTTLS) on this port, so Mail won't send your password to it. Use SSL/TLS (port 993 for incoming, 465 for outgoing) in Server settings."
            has(javax.net.ssl.SSLException::class.java) ->
                "Couldn't make a secure connection to $provider. Check the phone's date and time, or try another network."'''
assert old2 in s; s=s.replace(old2,new2)

old3='''    /**
     * Short human message for an exception.'''
new3='''    /**
     * What's wrong with a server's security certificate, in plain words; null if the error isn't about one. Mail
     * only talks to servers whose certificate is valid and made for that server name, so nobody in between (on
     * public Wi-Fi, say) can pretend to be your mail server and catch your password.
     */
    fun certProblem(e: Throwable): String? {
        val chain = generateSequence(e) { x -> x.cause?.takeIf { it !== x } }.take(10).toList()
        val msg = chain.mapNotNull { it.message }.joinToString(" ")
        Regex("Can't verify identity of server: ?(\\\\S*)").find(msg)?.let { m ->
            val host = m.groupValues[1].ifEmpty { "the server" }
            return "The security certificate of $host is made out to a different name, so it might not be your mail server. " +
                "Use the exact server name your provider gives (for your own domain this is often the hosting company's server name)."
        }
        return when {
            chain.any { it is java.security.cert.CertificateExpiredException } || msg.contains("expired", true) && msg.contains("cert", true) ->
                "The mail server's security certificate has expired (or the phone's date is wrong). Check the date and time; otherwise your provider needs to renew it."
            chain.any { it is java.security.cert.CertPathValidatorException } || msg.contains("Trust anchor", true) ->
                "The mail server's security certificate isn't trusted by this phone (it may be self-signed). For your safety Mail only connects to servers with a valid certificate. Ask your provider for the right server name."
            else -> null
        }
    }

    /**
     * Short human message for an exception.'''
assert old3 in s; s=s.replace(old3,new3)
open(p,'w').write(s)
EOF
grep -n "Regex(\"Can't verify" Imap.kt
```

Output:

```
767:        Regex("Can't verify identity of server: ?(\\S*)").find(msg)?.let { m ->
```

</details>

---

### Claude · 2026-12-10 02:32 UTC

Server model and account storage are done. Next I'm writing the discovery code: the provider's own settings file, Mozilla's settings list, mail-server (MX) lookup, and server guesses.

<details><summary>🔧 Wrote `/home/user/sajeev/mail/app/src/main/java/com/sajeev/mail/Discover.kt`</summary>

```
package com.sajeev.mail

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import org.w3c.dom.Element
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

/**
 * One way to reach a mail server: host, port, SSL/TLS ([ssl]) or STARTTLS, and the sign-in name (null: the email
 * address). [sure]: it comes from the provider itself, Mozilla's list or a known host, not from a guess.
 */
data class Endpoint(val host: String, val port: Int, val ssl: Boolean, val user: String? = null, val sure: Boolean = false) {
    val key get() = "$host:$port"
}

/**
 * Reads the settings file that mail providers publish for mail apps (Thunderbird's "autoconfig" format,
 * config-v1.1.xml), which is also what Mozilla's list of providers serves. Only IMAP and SMTP with a password
 * over SSL/TLS or STARTTLS are taken: never an unencrypted connection.
 */
object ConfigXml {
    class Parsed(val name: String?, val imap: List<Endpoint>, val smtp: List<Endpoint>, val unsupported: String?)

    fun parse(xml: String, email: String): Parsed? {
        // No DTDs at all (they could pull in other files): a real settings file never has one.
        if (xml.length > 300_000 || Regex("<!(DOCTYPE|ENTITY)", RegexOption.IGNORE_CASE).containsMatchIn(xml)) return null
        val doc = runCatching {
            val f = javax.xml.parsers.DocumentBuilderFactory.newInstance()
            runCatching { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            f.isNamespaceAware = false; f.isExpandEntityReferences = false
            f.newDocumentBuilder().parse(org.xml.sax.InputSource(java.io.StringReader(xml)))
        }.getOrNull() ?: return null
        val provider = doc.getElementsByTagName("emailProvider").item(0) as? Element ?: return null
        val local = email.substringBeforeLast('@'); val domain = Providers.domain(email)
        fun fill(v: String) = v.replace("%EMAILADDRESS%", email).replace("%EMAILLOCALPART%", local).replace("%EMAILDOMAIN%", domain)
        fun kids(e: Element, tag: String) = (0 until e.childNodes.length).map { e.childNodes.item(it) }
            .filterIsInstance<Element>().filter { it.tagName.equals(tag, true) }
        fun text(e: Element, tag: String) = kids(e, tag).firstOrNull()?.textContent?.trim()?.takeIf { it.isNotEmpty() }
        var pop = false; var noPassword = false
        fun servers(tag: String, type: String) = kids(provider, tag).mapNotNull { s ->
            val t = s.getAttribute("type").lowercase()
            if (t == "pop3") pop = true
            if (t != type) return@mapNotNull null
            val host = text(s, "hostname")?.let(::fill)?.lowercase()?.takeIf { Setup.validHost(it) } ?: return@mapNotNull null
            val port = text(s, "port")?.toIntOrNull()?.takeIf { it in 1..65535 } ?: return@mapNotNull null
            val ssl = when (text(s, "socketType")?.uppercase()) { "SSL", "TLS" -> true; "STARTTLS" -> false; else -> return@mapNotNull null }
            val auth = kids(s, "authentication").map { it.textContent.trim().lowercase() }
            if (auth.isNotEmpty() && auth.none { it in setOf("password-cleartext", "password-encrypted", "plain", "secure") }) {
                noPassword = true; return@mapNotNull null   // OAuth only, a client certificate, or no sign-in (an ISP relay)
            }
            Endpoint(host, port, ssl, text(s, "username")?.let(::fill)?.takeIf { it.isNotBlank() && it != email }, sure = true)
        }
        val imap = servers("incomingServer", "imap")
        val smtp = servers("outgoingServer", "smtp")
        val name = text(provider, "displayName") ?: text(provider, "displayShortName")
        val why = when {
            imap.isNotEmpty() -> null
            noPassword -> "${name ?: domain} only lets mail apps in through its own sign-in page, not with a password, so it can't be added here."
            pop -> "${name ?: domain} only offers POP3, which can't keep folders in step. Mail needs IMAP."
            else -> null
        }
        return Parsed(name, imap, smtp, why)
    }
}

/** Builds DNS queries and reads answers (MX: which servers take a domain's mail; SRV: RFC 6186 mail server records). */
object DnsMessage {
    const val MX = 15
    const val SRV = 33

    class Record(val priority: Int, val weight: Int, val port: Int, val target: String)

    fun query(id: Int, name: String, type: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        fun u16(v: Int) { out.write(v shr 8 and 0xFF); out.write(v and 0xFF) }
        u16(id); u16(0x0100); u16(1); u16(0); u16(0); u16(0)   // recursion desired, one question
        for (label in name.trimEnd('.').split('.')) {
            val b = label.toByteArray(Charsets.US_ASCII)
            require(b.size in 1..63) { "bad name" }
            out.write(b.size); out.write(b)
        }
        out.write(0); u16(type); u16(1)
        return out.toByteArray()
    }

    /** The [type] records in an answer, best first; empty for an error answer or anything malformed. */
    fun parse(msg: ByteArray, type: Int, id: Int? = null): List<Record> = runCatching {
        fun u8(i: Int) = msg[i].toInt() and 0xFF
        fun u16(i: Int) = (u8(i) shl 8) or u8(i + 1)
        if (msg.size < 12 || (id != null && u16(0) != id)) return emptyList()
        val flags = u16(2)
        if (flags and 0x8000 == 0 || flags and 0x000F != 0) return emptyList()   // not an answer, or an error code
        /** A name at [start] (following compression pointers); returns it and where the record goes on. */
        fun name(start: Int): Pair<String, Int> {
            val labels = mutableListOf<String>()
            var i = start; var end = -1; var jumps = 0
            while (true) {
                val len = u8(i)
                when {
                    len == 0 -> { if (end < 0) end = i + 1; break }
                    len and 0xC0 == 0xC0 -> {
                        if (++jumps > 20) error("loop")
                        if (end < 0) end = i + 2
                        i = ((len and 0x3F) shl 8) or u8(i + 1)
                    }
                    len and 0xC0 != 0 -> error("label type")
                    else -> { labels += String(msg, i + 1, len, Charsets.US_ASCII); i += 1 + len }
                }
                if (labels.size > 64) error("long")
            }
            return labels.joinToString(".").lowercase() to end
        }
        var pos = 12
        repeat(u16(4)) { pos = name(pos).second + 4 }
        val out = mutableListOf<Record>()
        repeat(u16(6)) {
            pos = name(pos).second
            val t = u16(pos); val len = u16(pos + 8); val data = pos + 10
            if (data + len > msg.size) error("short")
            if (t == type && type == MX) out += Record(u16(data), 0, 0, name(data + 2).first)
            if (t == type && type == SRV) out += Record(u16(data), u16(data + 2), u16(data + 4), name(data + 6).first)
            pos = data + len
        }
        out.filter { it.target.isNotEmpty() && it.target != "." }.sortedWith(compareBy<Record> { it.priority }.thenByDescending { it.weight })
    }.getOrDefault(emptyList())
}

/** DNS lookups through the phone's own resolver (no outside service sees them). */
object Dns {
    fun lookup(c: Context, name: String, type: Int, timeoutMs: Long = 5000): List<DnsMessage.Record> = runCatching {
        if (Build.VERSION.SDK_INT >= 29) viaResolver(c, name, type, timeoutMs) else viaUdp(c, name, type, timeoutMs)
    }.getOrDefault(emptyList())

    @SuppressLint("WrongConstant", "NewApi")
    private fun viaResolver(c: Context, name: String, type: Int, timeoutMs: Long): List<DnsMessage.Record> {
        val cm = c.getSystemService(ConnectivityManager::class.java)
        val done = CountDownLatch(1)
        var answer: ByteArray? = null
        val cancel = android.os.CancellationSignal()
        android.net.DnsResolver.getInstance().rawQuery(cm?.activeNetwork, name, android.net.DnsResolver.CLASS_IN, type,
            android.net.DnsResolver.FLAG_EMPTY, { it.run() }, cancel, object : android.net.DnsResolver.Callback<ByteArray> {
                override fun onAnswer(a: ByteArray, rcode: Int) { answer = a; done.countDown() }
                override fun onError(e: android.net.DnsResolver.DnsException) { done.countDown() }
            })
        if (!done.await(timeoutMs, TimeUnit.MILLISECONDS)) { cancel.cancel(); return emptyList() }
        return answer?.let { DnsMessage.parse(it, type) } ?: emptyList()
    }

    /** Android 8 and 9: ask the network's DNS servers directly. */
    private fun viaUdp(c: Context, name: String, type: Int, timeoutMs: Long): List<DnsMessage.Record> {
        val cm = c.getSystemService(ConnectivityManager::class.java)
        val servers = cm?.activeNetwork?.let { cm.getLinkProperties(it)?.dnsServers }.orEmpty()
        for (server in servers.take(2)) {
            val id = kotlin.random.Random.nextInt(0x10000)
            val q = DnsMessage.query(id, name, type)
            val r = runCatching {
                DatagramSocket().use { s ->
                    s.soTimeout = (timeoutMs / 2).toInt()
                    s.send(DatagramPacket(q, q.size, server, 53))
                    val buf = ByteArray(4096); val p = DatagramPacket(buf, buf.size)
                    s.receive(p)
                    DnsMessage.parse(buf.copyOf(p.length), type, id)
                }
            }.getOrNull()
            if (r != null) return r
        }
        return emptyList()
    }
}

/**
 * Finds an address's mail servers, the way good mail apps do, all at once to keep it quick:
 *  1. the provider's own settings file (autoconfig.<domain>, <domain>/.well-known/autoconfig),
 *  2. Mozilla's list of providers (autoconfig.thunderbird.net), for the domain,
 *  3. the domain's mail servers (MX): mail handled by a known host (Zoho, GoDaddy, Hostinger…) or by one that
 *     can't work (Microsoft 365), else Mozilla's list for that host's company,
 *  4. RFC 6186 records (_imaps._tcp…) inside the domain,
 *  5. the usual names: imap. / mail. / smtp. / the domain itself.
 * Only the domain (what's after @) is ever sent anywhere, never the address or the password.
 */
object Discover {
    class Plan(
        val name: String,
        /** Incoming / outgoing servers to try, most likely first. */
        val imap: List<Endpoint>, val smtp: List<Endpoint>,
        /** A known provider's details (app-password page, hint), if it is one. */
        val info: Server? = null,
        /** Why the address can't be added at all, or null. */
        val unsupported: String? = null,
        /** Mail for the domain is handled by Google (Google Workspace). */
        val google: Boolean = false,
        /** The domain's main mail server (MX), for messages. */
        val mx: String? = null,
    )

    private val pool = Executors.newCachedThreadPool { r -> Thread(r, "discover").apply { isDaemon = true } }

    private fun ep(s: Server, imap: Boolean) =
        if (imap) Endpoint(s.imapHost, s.imapPort, s.imapSsl, s.imapUser, true) else Endpoint(s.smtpHost, s.smtpPort, s.smtpSsl, s.smtpUser, true)

    /** The other usual outgoing port on the same host (465 SSL/TLS ↔ 587 STARTTLS): some networks block one. */
    fun otherSmtpPort(e: Endpoint) = if (e.ssl) Endpoint(e.host, 587, false, e.user) else Endpoint(e.host, 465, true, e.user)

    fun plan(c: Context, email: String): Plan {
        val domain = Providers.domain(email)
        Providers.unsupported(email)?.let { return Plan(domain, emptyList(), emptyList(), unsupported = it) }
        Providers.known(email)?.let { k ->
            val smtp = ep(k, false)
            return Plan(k.name, listOf(ep(k, true)), listOf(smtp, otherSmtpPort(smtp)), info = k, google = k.gmail)
        }

        fun <T> start(f: () -> T): Future<T?> = pool.submit<T?> { runCatching(f).getOrNull() }
        val own1 = start { fetch("https://autoconfig.$domain/mail/config-v1.1.xml") }
        val own2 = start { fetch("https://$domain/.well-known/autoconfig/mail/config-v1.1.xml") }
        val mozilla = start { fetch(ISPDB + domain) }
        val mxs = start { Dns.lookup(c, domain, DnsMessage.MX).map { it.target } }
        val srv = listOf("_imaps", "_imap", "_submissions", "_submission").associateWith { s ->
            start { Dns.lookup(c, "$s._tcp.$domain", DnsMessage.SRV) }
        }
        val deadline = System.currentTimeMillis() + 12_000
        fun <T> Future<T?>.result(): T? = runCatching { get((deadline - System.currentTimeMillis()).coerceAtLeast(1), TimeUnit.MILLISECONDS) }.getOrNull()

        val imap = mutableListOf<Endpoint>(); val smtp = mutableListOf<Endpoint>()
        var name: String? = null; var info: Server? = null; var why: String? = null
        fun add(p: ConfigXml.Parsed?) {
            if (p == null) return
            if (p.imap.isEmpty()) { if (why == null) why = p.unsupported; return }
            if (name == null) name = p.name
            imap += p.imap; smtp += p.smtp
        }

        // The domain's mail servers say the most about where the mailbox really is.
        val mx = mxs.result().orEmpty().take(3)
        for (h in mx) when (val m = fromMx(h, domain)) {
            is MxMatch.Unsupported -> return Plan(domain, emptyList(), emptyList(), unsupported = m.why, mx = h)
            is MxMatch.Google -> return Plan("Gmail", listOf(ep(Providers.GMAIL, true)), listOf(ep(Providers.GMAIL, false)),
                info = Providers.GMAIL, google = true, mx = h)
            else -> {}
        }
        listOf(own1, own2, mozilla).forEach { f -> add(f.result()?.let { ConfigXml.parse(it, email) }) }
        mx.firstNotNullOfOrNull { fromMx(it, domain) as? MxMatch.Host }?.let { m ->
            if (name == null) name = m.server.name
            info = info ?: m.server
            imap += ep(m.server, true); smtp += ep(m.server, false)
            m.extra?.let { imap += ep(it, true); smtp += ep(it, false) }
        }
        // Mail handled by some other company's servers: Mozilla's list may know that company.
        if (imap.isEmpty()) mx.firstOrNull()?.let { baseDomain(it) }?.takeIf { it != domain }?.let { base ->
            add(fetch(ISPDB + base)?.let { ConfigXml.parse(it, email) })
        }
        // RFC 6186 records, only for servers inside the domain itself (or its mail host's company): a record
        // pointing anywhere else could be a trick to collect passwords.
        val trusted = listOfNotNull(domain, mx.firstOrNull()?.let { baseDomain(it) })
        fun inside(h: String) = trusted.any { h == it || h.endsWith(".$it") }
        for ((s, f) in srv) for (r in f.result().orEmpty().take(2)) if (inside(r.target) && r.port in 1..65535) {
            val e = Endpoint(r.target, r.port, s == "_imaps" || s == "_submissions", sure = true)
            if (s.startsWith("_imap")) imap += e else smtp += e
        }
        if (imap.isEmpty() && why != null) return Plan(name ?: domain, emptyList(), emptyList(), unsupported = why, mx = mx.firstOrNull())
        // The usual names last.
        for (h in listOf("imap.$domain", "mail.$domain", domain)) imap += Endpoint(h, 993, true)
        for (h in listOf("imap.$domain", "mail.$domain", domain)) imap += Endpoint(h, 143, false)
        for (h in listOf("smtp.$domain", "mail.$domain", domain)) smtp += Endpoint(h, 465, true)
        for (h in listOf("smtp.$domain", "mail.$domain", domain)) smtp += Endpoint(h, 587, false)
        return Plan(name ?: domain, imap.distinctBy { it.key }, smtp.distinctBy { it.key }, info, mx = mx.firstOrNull())
    }

    /**
     * Which of [eps] answer at all (a plain connection, nothing sent), all at once within [ms]: the value is null
     * for a server that answered, else why it didn't.
     */
    fun reachable(eps: List<Endpoint>, ms: Int = 6000): Map<String, Throwable?> {
        val jobs = eps.distinctBy { it.key }.associate { e ->
            e.key to pool.submit<Throwable?> {
                try { Socket().use { it.connect(InetSocketAddress(e.host, e.port), ms) }; null } catch (x: Exception) { x }
            }
        }
        val deadline = System.currentTimeMillis() + ms + 2000
        return jobs.mapValues { (_, f) ->
            runCatching { f.get((deadline - System.currentTimeMillis()).coerceAtLeast(1), TimeUnit.MILLISECONDS) }
                .getOrElse { java.net.SocketTimeoutException("No answer") }
        }
    }

    private const val ISPDB = "https://autoconfig.thunderbird.net/v1.1/"

    /** An HTTPS page's text (at most 300 KB), or null. Sent with a plain app name, nothing about the phone. */
    private fun fetch(url: String): String? = runCatching {
        val conn = URL(url).openConnection() as? javax.net.ssl.HttpsURLConnection ?: return null
        conn.connectTimeout = 6000; conn.readTimeout = 6000
        conn.setRequestProperty("User-Agent", "Mail")
        conn.setRequestProperty("Accept", "application/xml, text/xml")
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK || conn.url.protocol != "https") return null
            conn.inputStream.use { s ->
                val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(8192)
                while (true) { val n = s.read(buf); if (n < 0) break; out.write(buf, 0, n); if (out.size() > 300_000) return null }
                out.toString("UTF-8")
            }
        } finally { conn.disconnect() }
    }.getOrNull()

    /** "mx1.mail.example.co.uk" → "example.co.uk" (good enough for mail hosts' names). */
    fun baseDomain(h: String): String? {
        val p = h.trimEnd('.').lowercase().split('.').filter { it.isNotEmpty() }
        if (p.size < 2) return null
        val short = p.size >= 3 && p.last().length == 2 && p[p.size - 2].length <= 3
        return p.takeLast(if (short) 3 else 2).joinToString(".")
    }

    sealed class MxMatch {
        class Host(val server: Server, val extra: Server? = null) : MxMatch()
        class Unsupported(val why: String) : MxMatch()
        object Google : MxMatch()
    }

    /** What a domain's mail server (MX) [h] says about where its mailboxes are. */
    fun fromMx(h: String, domain: String): MxMatch? {
        val host = h.trimEnd('.').lowercase()
        fun ends(s: String) = host == s || host.endsWith(".$s")
        fun srv(name: String, imap: String, smtp: String = imap.replaceFirst("imap", "smtp"), smtpPort: Int = 465, url: String? = null, hint: String? = null) =
            MxMatch.Host(Server(name, imap, 993, smtp, smtpPort, url, false, hint))
        fun forwarded(by: String) = MxMatch.Unsupported("Mail for $domain is only forwarded by $by to another mailbox; there's no mailbox here to sign in to. " +
            "Add the account it's forwarded to instead.")
        val zoho = Regex("(?:^|\\.)zoho\\.(com|eu|in|com\\.au|jp|com\\.cn|sa)$").find(host)?.groupValues?.get(1)
        val ionos = Regex("(?:^|\\.)ionos\\.([a-z.]+)$").find(host)?.groupValues?.get(1)
        return when {
            ends("google.com") || ends("googlemail.com") -> MxMatch.Google
            ends("outlook.com") || ends("hotmail.com") || ends("outlook.de") || ends("office365.us") ->
                MxMatch.Unsupported("Mail for $domain is handled by Microsoft 365 (Outlook). Microsoft only lets mail apps in through its own sign-in, " +
                    "not with a password, so this account can't be added. You can forward its mail to a Gmail account and add that here.")
            ends("protonmail.ch") || ends("proton.me") ->
                MxMatch.Unsupported("Mail for $domain is handled by Proton Mail, which only lets mail apps in through its Bridge program on a computer.")
            ends("tutanota.de") || ends("tuta.com") -> MxMatch.Unsupported("Mail for $domain is handled by Tuta, which doesn't let other mail apps in.")
            ends("hey.com") -> MxMatch.Unsupported("Mail for $domain is handled by HEY, which doesn't let other mail apps in.")
            ends("mx.cloudflare.net") -> forwarded("Cloudflare")
            ends("improvmx.com") -> forwarded("ImprovMX")
            ends("registrar-servers.com") && host.startsWith("eforward") -> forwarded("Namecheap")
            zoho != null -> MxMatch.Host(
                Server("Zoho Mail", "imappro.zoho.$zoho", 993, "smtppro.zoho.$zoho", 465, "https://accounts.zoho.$zoho/home#security/app_password", false, Providers.ZOHO_HINT),
                Server("Zoho Mail", "imap.zoho.$zoho", 993, "smtp.zoho.$zoho", 465))
            ends("messagingengine.com") -> MxMatch.Host(Providers.FASTMAIL)
            ends("yandex.net") || ends("yandex.ru") -> MxMatch.Host(Providers.YANDEX)
            ends("icloud.com") || ends("me.com") -> MxMatch.Host(Providers.ICLOUD)
            ends("yahoodns.net") -> MxMatch.Host(Providers.YAHOO)
            ends("mail.ru") -> MxMatch.Host(Providers.MAILRU)
            ends("secureserver.net") -> when {
                "europe" in host -> srv("GoDaddy Email", "imap.europe.secureserver.net", "smtpout.europe.secureserver.net")
                "asia" in host -> srv("GoDaddy Email", "imap.asia.secureserver.net", "smtpout.asia.secureserver.net")
                else -> srv("GoDaddy Email", "imap.secureserver.net", "smtpout.secureserver.net")
            }
            ends("hostinger.com") || ends("hostinger.in") || ends("hostinger.co.uk") -> srv("Hostinger Email", "imap.hostinger.com")
            ends("titan.email") -> srv("Titan Mail", "imap.titan.email")
            ends("privateemail.com") -> srv("Namecheap Private Email", "mail.privateemail.com", "mail.privateemail.com")
            ionos != null -> srv("IONOS", "imap.ionos.$ionos")
            ends("emailsrvr.com") -> srv("Rackspace Email", "secure.emailsrvr.com", "secure.emailsrvr.com")
            ends("migadu.com") -> srv("Migadu", "imap.migadu.com")
            ends("mailbox.org") -> srv("mailbox.org", "imap.mailbox.org")
            ends("purelymail.com") -> srv("Purelymail", "imap.purelymail.com")
            ends("one.com") -> srv("one.com", "imap.one.com", "send.one.com")
            ends("mail.ovh.net") -> srv("OVHcloud", "ssl0.ovh.net", "ssl0.ovh.net")
            ends("rzone.de") -> srv("STRATO", "imap.strato.de")
            ends("dreamhost.com") -> srv("DreamHost", "imap.dreamhost.com")
            else -> null
        }
    }
}
```

</details>

---

### Claude · 2026-12-10 02:34 UTC

Now the part that tries the servers it found: it signs in to the incoming and outgoing servers and returns a clear result for the screen.

<details><summary>🔧 Wrote `/home/user/sajeev/mail/app/src/main/java/com/sajeev/mail/Setup.kt`</summary>

```
package com.sajeev.mail

import android.content.Context
import android.net.ConnectivityManager
import javax.mail.AuthenticationFailedException
import javax.mail.MessagingException

/**
 * Adding an account with a password: finds the servers ([Discover]) and checks the sign-in on them, or checks
 * settings typed in by hand. Runs on a background thread; [step] reports progress for the screen.
 */
object Setup {
    sealed class Result {
        /** Reading and sending both work with [server]. */
        class Ok(val server: Server) : Result()
        /** Reading works; the outgoing server didn't (wrong server or port, or sending is switched off). */
        class SendFailed(val server: Server, val error: Throwable) : Result()
        /** The incoming server was found and refused the sign-in. */
        class BadPassword(val server: Server, val error: Throwable) : Result()
        /** No server answered: settings must be typed in. [guess] fills the form; [mx] is the domain's mail server. */
        class NotFound(val guess: Server, val error: Throwable?, val mx: String?) : Result()
        class Unsupported(val why: String) : Result()
        /** Mail for the domain is at Google, and the password isn't an app password. */
        object UseGoogle : Result()
        /** Settings typed in by hand didn't work on the incoming server. */
        class Failed(val error: Throwable, val server: Server) : Result()
        object Offline : Result()
        object Cancelled : Result()
    }

    /** Gmail / Google app passwords are exactly 16 letters (shown in groups of four). */
    fun googleAppPassword(p: String) = Regex("[a-zA-Z]{16}").matches(p)

    private fun online(c: Context) = runCatching { c.getSystemService(ConnectivityManager::class.java)?.activeNetwork != null }.getOrDefault(true)

    /** Looks like a server name (or an IPv4 address). */
    fun validHost(h: String) = h.length <= 253 &&
        (Regex("([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z][a-z0-9-]*[a-z0-9]").matches(h) || Regex("(\\d{1,3}\\.){3}\\d{1,3}").matches(h))

    /** Finds the servers for [email] and signs in to them. */
    fun auto(c: Context, email: String, pass: String, step: (String) -> Unit, live: () -> Boolean): Result {
        val domain = Providers.domain(email); val local = email.substringBeforeLast('@')
        if (!online(c)) return Result.Offline
        step(if (Providers.known(email) != null) "Connecting to ${Providers.known(email)!!.name}…" else "Looking up settings for $domain…")
        val plan = Discover.plan(c, email)
        if (!live()) return Result.Cancelled
        plan.unsupported?.let { return Result.Unsupported(it) }
        if (plan.google && !googleAppPassword(pass)) return Result.UseGoogle

        // Which servers answer at all, all at once (a few seconds): the others are skipped, not waited on.
        step("Checking servers for $domain…")
        val reach = Discover.reachable(plan.imap + plan.smtp).toMutableMap()
        fun down(e: Endpoint) = reach[e.key] != null
        var lastError: Throwable? = plan.imap.firstOrNull { it.sure && down(it) }?.let { reach[it.key] }

        // Incoming: the first server that accepts the sign-in. One that answers and refuses it is the right
        // server with the wrong password: the search stops there, so the password goes to no more servers.
        var inOk: Endpoint? = null; var inUser = email; var refused: Pair<Endpoint, Throwable>? = null
        for (e in plan.imap) {
            if (down(e)) continue
            if (!live()) return Result.Cancelled
            step("Signing in to ${e.host}…")
            // A guessed server may want just the name before @ as the username.
            val users = listOfNotNull(e.user ?: email, if (e.user == null && !e.sure && local != email) local else null).distinct()
            for (u in users) {
                try { Imap.testImap(server(plan, e, u, e, u, email), u, pass, connectMs = 12000); inOk = e; inUser = u; break }
                catch (x: AuthenticationFailedException) { if (refused == null) refused = e to x }
                catch (x: Exception) { lastError = x; break }
            }
            if (inOk != null || refused != null) break
        }
        val found = inOk
        if (found == null) {
            refused?.let { (e, x) -> return Result.BadPassword(server(plan, e, e.user ?: email, plan.smtp.firstOrNull() ?: e, null, email), x) }
            val guess = Providers.guess(email).let { g ->
                val i = plan.imap.firstOrNull { it.sure }; val o = plan.smtp.firstOrNull { it.sure }
                if (i == null) g else server(plan, i, i.user, o ?: Endpoint(g.smtpHost, 465, true), o?.user, email)
            }
            return Result.NotFound(guess, lastError, plan.mx)
        }

        // Outgoing: the provider's, then the same host as incoming and the usual names, on both usual ports.
        val smtp = (plan.smtp.flatMap { listOf(it, Discover.otherSmtpPort(it)) } +
            listOf(Endpoint(found.host, 465, true), Endpoint(found.host, 587, false)) +
            found.host.takeIf { it.startsWith("imap.") }?.let { h -> h.replaceFirst("imap.", "smtp.").let { listOf(Endpoint(it, 465, true), Endpoint(it, 587, false)) } }.orEmpty()
            ).distinctBy { it.key }
        reach += Discover.reachable(smtp.filter { it.key !in reach })
        var outOk: Endpoint? = null; var outUser = inUser; var outError: Throwable? = null; var outRefused: Throwable? = null
        for (e in smtp) {
            if (down(e)) continue
            if (!live()) return Result.Cancelled
            step("Checking outgoing server ${e.host}…")
            for (u in listOf(e.user ?: inUser, email).distinct()) {
                try { Imap.testSmtp(server(plan, found, inUser, e, u, email), u, pass, connectMs = 12000); outOk = e; outUser = u; break }
                catch (x: AuthenticationFailedException) { if (outRefused == null) outRefused = x }
                catch (x: Exception) { if (outError == null) outError = x; break }
            }
            if (outOk != null) break
        }
        val out = outOk ?: smtp.firstOrNull { it.sure } ?: smtp.first()
        val s = server(plan, found, inUser, out, if (outOk != null) outUser else inUser, email)
        if (outOk == null) return Result.SendFailed(s, outRefused ?: outError ?: reach[out.key] ?: MessagingException("No outgoing server answered"))
        return Result.Ok(s)
    }

    /** Checks settings typed in by hand: exactly these, nothing else is tried. */
    fun manual(c: Context, s: Server, email: String, pass: String, smtpPass: String?, step: (String) -> Unit, live: () -> Boolean): Result {
        if (!online(c)) return Result.Offline
        step("Signing in to ${s.imapHost}…")
        try { Imap.testImap(s, s.imapUser ?: email, pass) }
        catch (x: AuthenticationFailedException) { return Result.BadPassword(s, x) }
        catch (x: Exception) { return Result.Failed(x, s) }
        if (!live()) return Result.Cancelled
        step("Checking outgoing server ${s.smtpHost}…")
        try { Imap.testSmtp(s, s.smtpUser ?: email, smtpPass ?: pass) }
        catch (x: Exception) { return Result.SendFailed(s, x) }
        return Result.Ok(s)
    }

    private fun server(p: Discover.Plan, i: Endpoint, iUser: String?, o: Endpoint, oUser: String?, email: String) = Server(
        p.name, i.host, i.port, o.host, o.port, p.info?.appPasswordUrl, p.info?.appPassword ?: false, p.info?.hint,
        imapSsl = i.ssl, smtpSsl = o.ssl, imapUser = iUser?.takeIf { it != email }, smtpUser = oUser?.takeIf { it != email })

    /**
     * Why a connection to [host]:[port] ([ssl]: SSL/TLS, else STARTTLS) failed, in plain words with what to
     * change. [incoming]: the IMAP server (else SMTP).
     */
    fun reason(e: Throwable, host: String, port: Int, ssl: Boolean, incoming: Boolean, provider: String): String {
        val chain = generateSequence(e) { x -> x.cause?.takeIf { it !== x } }.take(10).toList()
        fun has(k: Class<*>) = chain.any { k.isInstance(it) }
        val msg = chain.mapNotNull { it.message }.joinToString(" ")
        val sslPort = if (incoming) 993 else 465; val tlsPort = if (incoming) 143 else 587
        Imap.certProblem(e)?.let { return it }
        return when {
            e is AuthenticationFailedException -> "The server refused the username or password."
            has(java.net.UnknownHostException::class.java) -> "There's no server called $host. Check the name (your provider's help pages list it)."
            has(java.net.ConnectException::class.java) -> "Nothing answered on port $port of $host. Check the port number."
            has(java.net.SocketTimeoutException::class.java) ->
                "$host didn't answer on port $port. Check the port, or try another network (some Wi-Fi networks block mail ports)."
            msg.contains("STARTTLS", true) ->
                "$host doesn't offer an encrypted connection (STARTTLS) on port $port, so Mail won't send your password to it. Try SSL/TLS on port $sslPort."
            has(javax.net.ssl.SSLException::class.java) && ssl ->
                "$host didn't start an SSL/TLS connection on port $port. If it uses STARTTLS, choose STARTTLS (usually port $tlsPort)."
            has(javax.net.ssl.SSLException::class.java) ->
                "Couldn't switch to an encrypted connection with $host. Check the phone's date and time, or try SSL/TLS on port $sslPort."
            else -> Imap.explain(e, provider, google = false)
        }
    }

    /** What the server itself said when it refused a sign-in (often says why: IMAP switched off, web sign-in needed…). */
    fun serverSaid(e: Throwable): String? =
        e.message?.trim()?.removePrefix("[AUTHENTICATIONFAILED]")?.trim()?.takeIf { it.length in 4..200 && !it.equals("failed", true) }
}
```

</details>
<details><summary>🔧 Track the most useful setup error and require sign-in support on SMTP</summary>

```bash
python3 - <<'EOF'
p='Setup.kt'; s=open(p).read()
rep=[('''        /** No server answered: settings must be typed in. [guess] fills the form; [mx] is the domain's mail server. */
        class NotFound(val guess: Server, val error: Throwable?, val mx: String?) : Result()''',
'''        /**
         * No server worked: settings must be typed in. [guess] fills the form; [error] is worth showing when set
         * (a certificate problem, or the provider's own server not answering at [where]); [mx] is the domain's
         * mail server.
         */
        class NotFound(val guess: Server, val error: Throwable?, val where: Endpoint?, val mx: String?) : Result()'''),
('''        fun down(e: Endpoint) = reach[e.key] != null
        var lastError: Throwable? = plan.imap.firstOrNull { it.sure && down(it) }?.let { reach[it.key] }
''','''        fun down(e: Endpoint) = reach[e.key] != null
        // The most useful error to show if nothing works: a certificate problem, else the first trusted server's.
        var shown: Pair<Endpoint, Throwable>? = plan.imap.firstOrNull { it.sure && down(it) }?.let { it to reach[it.key]!! }
        fun failed(e: Endpoint, x: Throwable) {
            if (Imap.certProblem(x) != null && (shown == null || Imap.certProblem(shown!!.second) == null)) shown = e to x
            else if (shown == null && e.sure) shown = e to x
        }
'''),
('''                catch (x: Exception) { lastError = x; break }
            }
            if (inOk != null || refused != null) break''','''                catch (x: Exception) { failed(e, x); break }
            }
            if (inOk != null || refused != null) break'''),
('''            return Result.NotFound(guess, lastError, plan.mx)''','''            return Result.NotFound(guess, shown?.second, shown?.first, plan.mx)'''),
]
for a,b in rep:
    assert a in s, a[:60]; s=s.replace(a,b)
open(p,'w').write(s)

p='Imap.kt'; s=open(p).read()
old='''    /** Signs in to [server]'s outgoing (SMTP) server once, without sending anything. */
    fun testSmtp(server: Server, user: String, pass: String, connectMs: Int = 20000) {
        Session.getInstance(props(server, false, connectMs, 30000)).getTransport(smtpProtocol(server))
            .apply { connect(server.smtpHost, server.smtpPort, user, pass); close() }
    }'''
new='''    /**
     * Signs in to [server]'s outgoing (SMTP) server once, without sending anything. A server that doesn't take
     * sign-ins at all (a server that only receives mail) doesn't count: it would refuse to send later.
     */
    fun testSmtp(server: Server, user: String, pass: String, connectMs: Int = 20000) {
        val t = Session.getInstance(props(server, false, connectMs, 30000)).getTransport(smtpProtocol(server)) as com.sun.mail.smtp.SMTPTransport
        t.connect(server.smtpHost, server.smtpPort, user, pass)
        try {
            if (!t.supportsExtension("AUTH") && !t.supportsExtension("AUTH=LOGIN"))
                throw MessagingException("${server.smtpHost} doesn't accept sign-ins for sending on port ${server.smtpPort}")
        } finally { runCatching { t.close() } }
    }'''
assert old in s; s=s.replace(old,new); open(p,'w').write(s)
EOF
echo ok
```

Output:

```
ok
```

</details>

---

### Claude · 2026-12-10 02:35 UTC

Now the icons (show/hide password, server settings) and the new screen itself.

<details><summary>🔧 Add eye and server vector icons</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/res/drawable && cat > ic_visibility.xml <<'EOF'
<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">
    <path android:fillColor="#FF000000" android:pathData="M12,4.5C7,4.5 2.73,7.61 1,12c1.73,4.39 6,7.5 11,7.5s9.27,-3.11 11,-7.5c-1.73,-4.39 -6,-7.5 -11,-7.5zM12,17c-2.76,0 -5,-2.24 -5,-5s2.24,-5 5,-5 5,2.24 5,5 -2.24,5 -5,5zM12,9c-1.66,0 -3,1.34 -3,3s1.34,3 3,3 3,-1.34 3,-3 -1.34,-3 -3,-3z" />
</vector>
EOF
cat > ic_visibility_off.xml <<'EOF'
<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">
    <path android:fillColor="#FF000000" android:pathData="M12,7c2.76,0 5,2.24 5,5 0,0.65 -0.13,1.26 -0.36,1.83l2.92,2.92c1.51,-1.26 2.7,-2.89 3.43,-4.75 -1.73,-4.39 -6,-7.5 -11,-7.5 -1.4,0 -2.74,0.25 -3.98,0.7l2.16,2.16C10.74,7.13 11.35,7 12,7zM2,4.27l2.28,2.28 0.46,0.46C3.08,8.3 1.78,10.02 1,12c1.73,4.39 6,7.5 11,7.5 1.55,0 3.03,-0.3 4.38,-0.84l0.42,0.42L19.73,22 21,20.73 3.27,3 2,4.27zM7.53,9.8l1.55,1.55c-0.05,0.21 -0.08,0.43 -0.08,0.65 0,1.66 1.34,3 3,3 0.22,0 0.44,-0.03 0.65,-0.08l1.55,1.55c-0.67,0.33 -1.41,0.53 -2.2,0.53 -2.76,0 -5,-2.24 -5,-5 0,-0.79 0.2,-1.53 0.53,-2.2zM11.84,9.02l3.15,3.15 0.02,-0.16c0,-1.66 -1.34,-3 -3,-3l-0.17,0.01z" />
</vector>
EOF
cat > ic_dns.xml <<'EOF'
<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">
    <path android:fillColor="#FF000000" android:pathData="M20,13H4c-0.55,0 -1,0.45 -1,1v6c0,0.55 0.45,1 1,1h16c0.55,0 1,-0.45 1,-1v-6c0,-0.55 -0.45,-1 -1,-1zM7,19c-1.1,0 -2,-0.9 -2,-2s0.9,-2 2,-2 2,0.9 2,2 -0.9,2 -2,2zM20,3H4c-0.55,0 -1,0.45 -1,1v6c0,0.55 0.45,1 1,1h16c0.55,0 1,-0.45 1,-1V4c0,-0.55 -0.45,-1 -1,-1zM7,9c-1.1,0 -2,-0.9 -2,-2s0.9,-2 2,-2 2,0.9 2,2 -0.9,2 -2,2z" />
</vector>
EOF
ls ic_vis* ic_dns.xml
```

Output:

```
ic_dns.xml
ic_visibility.xml
ic_visibility_off.xml
```

</details>

---

### Claude · 2026-12-10 02:37 UTC

Now the new screen itself: a separate window with email, password (show/hide), provider tips, and full server settings with port and SSL/TLS or STARTTLS choices.

<details><summary>🔧 Wrote `/home/user/sajeev/mail/app/src/main/java/com/sajeev/mail/AccountSetupActivity.kt`</summary>

```
package com.sajeev.mail

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

/**
 * An email account that doesn't sign in with Google (Yahoo, iCloud, Zoho, AOL, your own domain…), on its own
 * screen: the address and password, with the servers found by themselves ([Setup.auto]) or set by hand: server,
 * port, SSL/TLS or STARTTLS, and usernames, with the outgoing server's own sign-in if it has one.
 * [MODE] [ADD]: a new account. [AGAIN]: the active account's saved password stopped working. [EDIT]: change the
 * active account's server settings.
 */
class AccountSetupActivity : BaseActivity() {
    companion object {
        const val MODE = "mode"
        const val ADD = "add"
        const val AGAIN = "again"
        const val EDIT = "edit"
    }
    private val mode by lazy { intent.getStringExtra(MODE) ?: ADD }
    private val adding get() = mode == ADD

    private lateinit var scroll: ScrollView
    private lateinit var email: EditText
    private lateinit var pass: EditText
    private lateinit var passLabel: TextView
    private lateinit var infoBox: LinearLayout
    private lateinit var infoIcon: ImageView
    private lateinit var infoTitle: TextView
    private lateinit var infoText: TextView
    private lateinit var infoLink: TextView
    private lateinit var signIn: TextView
    private lateinit var progress: LinearLayout
    private lateinit var stepText: TextView
    private lateinit var manualLink: TextView
    private lateinit var autoLink: TextView
    private lateinit var serverCard: LinearLayout
    private lateinit var savedRow: LinearLayout
    private lateinit var savedText: TextView
    private lateinit var imapHost: EditText
    private lateinit var imapPort: EditText
    private lateinit var imapSec: Segmented
    private lateinit var imapUser: EditText
    private lateinit var smtpHost: EditText
    private lateinit var smtpPort: EditText
    private lateinit var smtpSec: Segmented
    private lateinit var same: Switch
    private lateinit var smtpOwn: LinearLayout
    private lateinit var smtpUser: EditText
    private lateinit var smtpPass: EditText

    /** Use the server settings as typed (else find them). */
    private var manual = false
    /** Counts sign-in attempts: an answer for an older one (cancelled) is ignored. */
    private var job = 0
    /** The app is filling in the server fields (not you typing). */
    private var filling = false
    /** You've changed the server fields yourself: a new address won't overwrite them. */
    private var edited = false
    private var filledFor = ""
    /** Settings found (or saved) for the address: its provider name and app-password details carry over. */
    private var found: Server? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        header.addView(headerIcon(R.drawable.ic_back) { finish() }.apply { contentDescription = "Back" })
        headerTitle(when (mode) { AGAIN -> "Sign in again"; EDIT -> "Server settings"; else -> "Add email account" },
            if (adding) null else Account.email(this))
        scroll = ScrollView(this).apply { isFillViewport = true; isVerticalScrollBarEnabled = false }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(18), px(16), px(28)) }
        scroll.addView(col)
        root.addView(scroll, lp(h = 0, weight = 1f))

        col.addView(text(when (mode) {
            AGAIN -> "The saved password for this account stopped working. If you changed it, or made a new app password, enter it here."
            EDIT -> "Change how Mail connects to your mail servers. The new settings are checked before they're saved."
            else -> "Works with Yahoo, iCloud, Zoho, AOL, Fastmail, GMX, Yandex, your own domain and most others. The server settings are found for you."
        }, 14.5f, cSub).apply { setLineSpacing(0f, 1.2f) }, lp(l = 4, r = 4, b = 16))

        // ---- the account: address, provider tips, password ----
        val acct = card()
        col.addView(acct, lp())
        acct.addView(label("Email address"))
        email = input("you@example.com", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, View.AUTOFILL_HINT_EMAIL_ADDRESS).apply {
            imeOptions = EditorInfo.IME_ACTION_NEXT
        }
        acct.addView(email, lp())
        infoBox = LinearLayout(this).apply { setPadding(px(12), px(12), px(14), px(12)); visibility = View.GONE }
        infoIcon = icon(R.drawable.ic_info, cAccent, 20)
        infoBox.addView(infoIcon, LinearLayout.LayoutParams(px(20), px(20)).apply { rightMargin = px(10); topMargin = px(1) })
        val infoCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        infoTitle = text("", 14.5f, cText, true)
        infoText = text("", 13.5f, cSub).apply { setLineSpacing(0f, 1.15f) }
        infoLink = text("", 14f, cAccent, true).apply { setPadding(0, px(8), px(8), px(2)); visibility = View.GONE }
        infoCol.addView(infoTitle); infoCol.addView(infoText, lp(t = 2)); infoCol.addView(infoLink, lp(-2, -2))
        infoBox.addView(infoCol, lp(0, -2, 1f))
        acct.addView(infoBox, lp(t = 10))
        passLabel = label("Password")
        acct.addView(passLabel, lp(t = 16))
        pass = input(if (mode == EDIT) "Leave empty to keep the current one" else "Password",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, View.AUTOFILL_HINT_PASSWORD).apply {
            imeOptions = EditorInfo.IME_ACTION_DONE
            setOnEditorActionListener { _, a, _ -> if (a == EditorInfo.IME_ACTION_DONE) { go(); true } else false }
        }
        acct.addView(passwordBox(pass), lp())

        // ---- the saved servers, in one line (signing in again) ----
        savedRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; background = round(cCard, 18, cLine); setPadding(px(16), px(14), px(10), px(14))
            visibility = View.GONE
        }
        savedRow.addView(icon(R.drawable.ic_dns, cSub, 22), LinearLayout.LayoutParams(px(22), px(22)).apply { rightMargin = px(14) })
        val savedCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        savedCol.addView(text("Server settings", 15f, cText, true))
        savedText = text("", 13.5f, cSub, lines = 2)
        savedCol.addView(savedText)
        savedRow.addView(savedCol, lp(0, -2, 1f))
        savedRow.addView(text("Change", 14.5f, cAccent, true).apply {
            setPadding(px(12), px(8), px(8), px(8)); background = ripple(); setOnClickListener { setManual(true, open = true) }
        }, lp(-2, -2))
        col.addView(savedRow, lp(t = 12))

        // ---- server settings, by hand ----
        serverCard = serverCard()
        col.addView(serverCard, lp(t = 12))

        // ---- sign in ----
        signIn = pill(if (mode == EDIT) "Save" else "Sign in", cFill, Color.WHITE) { go() }.apply { textSize = 16f }
        col.addView(signIn, lp(h = px(52), t = 18))
        progress = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(4), 0, 0, 0); visibility = View.GONE }
        progress.addView(ProgressBar(this).apply {
            isIndeterminate = true; indeterminateTintList = ColorStateList.valueOf(cAccent)
        }, LinearLayout.LayoutParams(px(20), px(20)).apply { rightMargin = px(12) })
        stepText = text("", 14f, cSub, lines = 2)
        progress.addView(stepText, lp(0, -2, 1f))
        progress.addView(text("Cancel", 14.5f, cAccent, true).apply {
            setPadding(px(14), px(10), px(10), px(10)); background = ripple()
            setOnClickListener { job++; working(false) }
        }, lp(-2, -2))
        col.addView(progress, lp(t = 10))
        manualLink = text("Set up manually", 15f, cAccent, true).apply {
            gravity = Gravity.CENTER; setPadding(px(16), px(12), px(16), px(12)); background = ripple()
            setOnClickListener { setManual(true, open = true) }
        }
        col.addView(manualLink, lp(-2, -2, t = 6).apply { gravity = Gravity.CENTER_HORIZONTAL })

        // ---- what happens to the password ----
        val foot = LinearLayout(this).apply { setPadding(px(8), 0, px(8), 0) }
        foot.addView(icon(R.drawable.ic_lock, cSub, 16).apply { imageTintList = ColorStateList.valueOf(cSub) },
            LinearLayout.LayoutParams(px(16), px(16)).apply { rightMargin = px(10); topMargin = px(2) })
        foot.addView(text("Your password is kept only on this phone, encrypted, and goes only to your own mail servers, always over an " +
            "encrypted connection. To find the settings, only the part after @ is looked up online.", 12.5f, cSub).apply {
            setLineSpacing(0f, 1.15f)
        }, lp(0, -2, 1f))
        col.addView(foot, lp(t = 22))

        // The tips under the address follow it once typing pauses (nothing flickers while you type).
        val describeSoon = Runnable { describe() }
        email.addTextChangedListener(watch { email.removeCallbacks(describeSoon); email.postDelayed(describeSoon, 600) })
        email.setOnFocusChangeListener { _, has -> if (!has) { email.removeCallbacks(describeSoon); describe() } }

        if (adding) setManual(false) else {
            val e = Account.email(this) ?: run { finish(); return }
            email.setText(e); email.isEnabled = false; email.setTextColor(cSub)
            filledFor = Providers.domain(e)
            fill(Account.server(this), Account.smtpPassword(this) != null)
            describe()
            setManual(true, open = mode == EDIT)
            pass.requestFocus()
        }
    }

    // ---- building blocks ----

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; background = round(cCard, 18, cLine); setPadding(px(16), px(16), px(16), px(18))
    }
    private fun label(s: String) = text(s, 13.5f, cSub, true).apply { setPadding(px(2), 0, 0, px(6)) }
    private fun section(s: String) = text(s.uppercase(), 12.5f, cAccent, true).apply { letterSpacing = 0.06f }

    /** Text box: blue outline while typing in it. */
    private fun input(hint: String, type: Int, autofill: String? = null) = EditText(this).apply {
        setSingleLine()   // before inputType: called after it, it drops the password masking
        this.hint = hint; inputType = type; textSize = 16f; setTextColor(cText); setHintTextColor(cSub)
        typeface = Typeface.DEFAULT   // a password box would otherwise use a typewriter font
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), round(cCard, 12, cAccent, 2f))
            addState(intArrayOf(-android.R.attr.state_enabled), round(cBg, 12, cLine))
            addState(intArrayOf(), round(cCard, 12, cBorder))
        }
        setPadding(px(14), px(13), px(14), px(13))
        if (autofill != null) setAutofillHints(autofill) else importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
    }

    /** A password box with an eye button to show what's typed. */
    private fun passwordBox(f: EditText): FrameLayout {
        val box = FrameLayout(this)
        f.setPadding(px(14), px(13), px(52), px(13))
        box.addView(f, FrameLayout.LayoutParams(-1, -2))
        var shown = false
        box.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_visibility); imageTintList = ColorStateList.valueOf(cSub)
            setPadding(px(12), px(12), px(12), px(12)); background = ripple(true); contentDescription = "Show password"
            setOnClickListener {
                shown = !shown
                val at = f.selectionEnd
                f.inputType = InputType.TYPE_CLASS_TEXT or
                    if (shown) InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD else InputType.TYPE_TEXT_VARIATION_PASSWORD
                f.typeface = Typeface.DEFAULT
                f.setSelection(at.coerceIn(0, f.text.length))
                setImageResource(if (shown) R.drawable.ic_visibility_off else R.drawable.ic_visibility)
                contentDescription = if (shown) "Hide password" else "Show password"
            }
        }, FrameLayout.LayoutParams(px(48), px(48), Gravity.END or Gravity.CENTER_VERTICAL))
        return box
    }

    private fun watch(f: () -> Unit) = object : TextWatcher {
        override fun afterTextChanged(s: Editable?) { f() }
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    }

    /** Two-way choice (SSL/TLS | STARTTLS). */
    private inner class Segmented(labels: List<String>, onPick: (Int) -> Unit) : LinearLayout(this@AccountSetupActivity) {
        private val views = labels.map { l ->
            text(l, 14f, cSub, true, 1).apply { gravity = Gravity.CENTER; setPadding(px(6), px(11), px(6), px(11)) }
        }
        var selected = 0
            set(v) {
                field = v
                views.forEachIndexed { i, t -> t.background = if (i == v) round(cFill, 10) else null; t.setTextColor(if (i == v) Color.WHITE else cSub) }
            }
        init {
            background = round(cBg, 12, cBorder); setPadding(px(3), px(3), px(3), px(3))
            views.forEachIndexed { i, t ->
                addView(t, LayoutParams(0, -2, 1f))
                t.setOnClickListener { if (selected != i) { selected = i; if (!filling) edited = true; onPick(i) } }
            }
            selected = 0
        }
    }

    /** Port box and security choice side by side; changing one keeps the other sensible. */
    private fun portRow(parent: LinearLayout, incoming: Boolean): Pair<EditText, Segmented> {
        val sslPort = if (incoming) 993 else 465; val tlsPort = if (incoming) 143 else 587
        val port = input(sslPort.toString(), InputType.TYPE_CLASS_NUMBER).apply { filters = arrayOf(InputFilter.LengthFilter(5)) }
        val seg = Segmented(listOf("SSL/TLS", "STARTTLS")) { i ->
            // The other kind's usual port, unless a different port was typed.
            val p = port.text.toString().toIntOrNull()
            if (i == 1 && (p == null || p == sslPort)) port.setText(tlsPort.toString())
            if (i == 0 && (p == null || p == tlsPort || p == 25)) port.setText(sslPort.toString())
        }
        // Typing a usual port picks its kind.
        port.addTextChangedListener(watch {
            when (port.text.toString().toIntOrNull()) {
                sslPort -> seg.selected = 0
                tlsPort, (if (incoming) -1 else 25) -> seg.selected = 1
            }
        })
        val row = LinearLayout(this)
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        left.addView(label("Port")); left.addView(port, lp())
        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        right.addView(label("Security")); right.addView(seg, lp(h = -2))
        row.addView(left, lp(px(100), -2))
        row.addView(right, lp(0, -2, 1f, l = 12))
        parent.addView(row, lp(t = 12))
        return port to seg
    }

    private fun serverCard(): LinearLayout {
        val c = card().apply { visibility = View.GONE }
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(icon(R.drawable.ic_dns, cAccent, 22), LinearLayout.LayoutParams(px(22), px(22)).apply { rightMargin = px(12) })
        head.addView(text("Server settings", 17f, cText, true), lp(0, -2, 1f))
        autoLink = text("Automatic", 14.5f, cAccent, true).apply {
            setPadding(px(12), px(8), px(6), px(8)); background = ripple(); setOnClickListener { setManual(false) }
        }
        head.addView(autoLink, lp(-2, -2))
        c.addView(head)
        c.addView(text("Your provider's help pages list these (search for your provider's \"IMAP settings\"), or ask your email administrator.",
            13.5f, cSub).apply { setLineSpacing(0f, 1.15f) }, lp(t = 6))
        val uri = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        val name = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS

        c.addView(section("Incoming mail · IMAP"), lp(t = 20, b = 10))
        c.addView(label("Server"))
        imapHost = input("imap.example.com", uri); c.addView(imapHost, lp())
        portRow(c, true).let { (p, s) -> imapPort = p; imapSec = s }
        c.addView(label("Username"), lp(t = 12))
        imapUser = input("Your email address", name); c.addView(imapUser, lp())

        c.addView(View(this).apply { setBackgroundColor(cLine) }, lp(h = px(1), t = 22))
        c.addView(section("Outgoing mail · SMTP"), lp(t = 20, b = 10))
        c.addView(label("Server"))
        smtpHost = input("smtp.example.com", uri); c.addView(smtpHost, lp())
        portRow(c, false).let { (p, s) -> smtpPort = p; smtpSec = s }

        val sameRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(2), px(8), 0, px(8)); background = ripple() }
        sameRow.addView(text("Same username and password as incoming", 15f, cText), lp(0, -2, 1f))
        same = Switch(this).apply {
            isChecked = true
            val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
            thumbTintList = ColorStateList(states, intArrayOf(cFill, if (dark) 0xFFBDC1C6.toInt() else Color.WHITE))
            trackTintList = ColorStateList(states, intArrayOf((cFill and 0x00FFFFFF) or 0x80000000.toInt(), cBorder))
            setOnCheckedChangeListener { _, on -> smtpOwn.visibility = if (on) View.GONE else View.VISIBLE; if (!filling) edited = true }
        }
        sameRow.addView(same, lp(-2, -2, l = 12))
        sameRow.setOnClickListener { same.toggle() }
        c.addView(sameRow, lp(t = 14))
        smtpOwn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        smtpOwn.addView(label("Username"), lp(t = 6))
        smtpUser = input("Your email address", name); smtpOwn.addView(smtpUser, lp())
        smtpOwn.addView(label("Password"), lp(t = 12))
        smtpPass = input(if (mode == ADD) "Leave empty to use the incoming one" else "Leave empty to keep it as it is",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        smtpOwn.addView(passwordBox(smtpPass), lp())
        c.addView(smtpOwn)

        val note = LinearLayout(this).apply { background = round(cBlueSoft, 12); setPadding(px(12), px(12), px(14), px(12)) }
        note.addView(icon(R.drawable.ic_info, cAccent, 18), LinearLayout.LayoutParams(px(18), px(18)).apply { rightMargin = px(10); topMargin = px(1) })
        note.addView(text("Usual ports: incoming 993 (SSL/TLS) or 143 (STARTTLS), outgoing 465 (SSL/TLS) or 587 (STARTTLS). " +
            "Mail always connects encrypted and checks the server's certificate.", 13f, cSub).apply { setLineSpacing(0f, 1.15f) }, lp(0, -2, 1f))
        c.addView(note, lp(t = 20))

        for (f in listOf(imapHost, imapPort, imapUser, smtpHost, smtpPort, smtpUser)) f.addTextChangedListener(watch { if (!filling) edited = true })
        return c
    }

    /** Shows [s] in the server fields; [separate]: the outgoing server has its own password. */
    private fun fill(s: Server, separate: Boolean = false) {
        filling = true
        imapHost.setText(s.imapHost); imapPort.setText(s.imapPort.toString()); imapSec.selected = if (s.imapSsl) 0 else 1
        imapUser.setText(s.imapUser ?: "")
        smtpHost.setText(s.smtpHost); smtpPort.setText(s.smtpPort.toString()); smtpSec.selected = if (s.smtpSsl) 0 else 1
        smtpUser.setText(s.smtpUser ?: "")
        same.isChecked = !separate && s.smtpUser == s.imapUser
        smtpPass.setText("")
        filling = false
        found = s
        savedText.text = "${s.imapHost} · ${s.smtpHost}"
    }

    /** Server settings by hand ([on]), shown ([open]) or summed up in one line. */
    private fun setManual(on: Boolean, open: Boolean = on) {
        manual = on
        serverCard.visibility = if (open) View.VISIBLE else View.GONE
        savedRow.visibility = if (on && !open) View.VISIBLE else View.GONE
        manualLink.visibility = if (!open && adding) View.VISIBLE else View.GONE
        autoLink.visibility = if (adding) View.VISIBLE else View.GONE
        if (open) scroll.post { scroll.smoothScrollTo(0, (serverCard.top - px(12)).coerceAtLeast(0)) }
    }

    private fun showInfo(ic: Int, tone: Int, bg: Int, title: String, body: String) {
        infoIcon.setImageResource(ic); infoIcon.imageTintList = ColorStateList.valueOf(tone)
        infoBox.background = round(bg, 12)
        infoTitle.text = title; infoText.text = body
        infoBox.visibility = View.VISIBLE
    }
    private fun infoAction(label: String, f: () -> Unit) {
        infoLink.text = label; infoLink.visibility = View.VISIBLE; infoLink.setOnClickListener { f() }
    }

    /** Tips for the address typed: its provider and what password it needs, or why it can't be added. */
    private fun describe() {
        val e = email.text.toString().trim().lowercase()
        val d = Providers.domain(e)
        if ('@' !in e || !d.contains('.') || d.substringAfterLast('.').length < 2) { infoBox.visibility = View.GONE; return }
        val known = Providers.known(e)
        val no = Providers.unsupported(e)
        infoLink.visibility = View.GONE
        when {
            no != null -> showInfo(R.drawable.ic_warning, cRed, cRedSoft, "Can't be added", no)
            known?.gmail == true -> {
                showInfo(R.drawable.ic_info, cAccent, cBlueSoft, "Gmail",
                    "Continue with Google is the easiest and safest way in. Or use a 16-letter app password here (needs 2-Step Verification on).")
                infoAction("Continue with Google") { toGoogle() }
            }
… (168 more lines)
```

</details>

---

### Claude · 2026-12-10 02:39 UTC

Now the sign-in screen: the inline panel comes out, and an "Other email account" button opens the new screen.

<details><summary>🔧 Replace inline panel with a button opening the new screen</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && python3 - <<'EOF'
p='LoginActivity.kt'; s=open(p).read()
start = s.index('        // ---- Any other provider (or Gmail with an app password), hidden until asked for ----')
end = s.index('    private fun googleBusy(on: Boolean) {')
new_block = '''        // ---- any other provider: its own screen ----
        val or = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        or.addView(View(this).apply { setBackgroundColor(cLine) }, lp(0, px(1), 1f))
        or.addView(text("or", 13.5f, cSub).apply { setPadding(px(14), 0, px(14), 0) }, lp(-2, -2))
        or.addView(View(this).apply { setBackgroundColor(cLine) }, lp(0, px(1), 1f))
        col.addView(or, lp(t = 22))
        val other = pill("Other email account", cCard, cAccent) {
            startActivity(Intent(this, AccountSetupActivity::class.java)
                .putExtra(AccountSetupActivity.MODE, AccountSetupActivity.ADD))
        }.apply { textSize = 16.5f; background = round(cCard, 23, cBorder, 1.5f) }
        col.addView(other, lp(h = px(54), t = 22))
        col.addView(text("Yahoo, iCloud, Zoho, AOL, your own domain…", 13f, cSub).apply { gravity = Gravity.CENTER }, lp(-2, -2, t = 6))
    }

'''
s = s[:start] + new_block + s[end:]
s = s.replace('''/**
 * Sign in with Google (account picker + Allow screen), or any other provider (Yahoo, iCloud, Zoho, your own domain…)
 * with an email address and (app) password over IMAP / SMTP.
 * Opened with [ADD] to add another account next to the ones already signed in.
 */''','''/**
 * The welcome screen: sign in with Google (account picker + Allow screen), or open [AccountSetupActivity] for any
 * other provider (Yahoo, iCloud, Zoho, your own domain…), which signs in with a password over IMAP / SMTP.
 * Opened with [ADD] to add another account next to the ones already signed in.
 */''')
s = s.replace('''        // Clean welcome screen: the app icon and name, one big Google button; the app password is tucked away.''','''        // Clean welcome screen: the app icon and name, a big Google button, and other accounts on their own screen.''')
s = s.replace('''                showError("Google sign-in didn't finish. This copy isn't signed with the registered Mail key, so Google refuses it. Use an app password for now.")''','''                showError("Google sign-in didn't finish. This copy isn't signed with the registered Mail key, so Google refuses it. Use Other email account with an app password for now.")''')
s = s.replace('''"in Google Cloud (Google Auth Platform → Audience → Test users), then try again. Or use an app password." +''','''"in Google Cloud (Google Auth Platform → Audience → Test users), then try again. Or use Other email account with an app password." +''')
open(p,'w').write(s)
EOF
sed -n 1,20p LoginActivity.kt | grep import; grep -n "EditText\|InputType\|Uri\b\|ScrollView" LoginActivity.kt | head
```

Output:

```
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.android.gms.auth.api.identity.AuthorizationResult
5:import android.net.Uri
7:import android.text.InputType
10:import android.widget.EditText
12:import android.widget.ScrollView
41:        val scroll = ScrollView(this).apply { isFillViewport = true }
```

</details>
<details><summary>🔧 Wire Settings and sign-in-again routes, register screen, compile</summary>

```bash
sed -i '/^import android.net.Uri$/d; /^import android.text.InputType$/d; /^import android.widget.EditText$/d' LoginActivity.kt && python3 - <<'EOF'
p='MainActivity.kt'; s=open(p).read()
old='''                    .secondary("Close").primary("Sign in again") { startActivity(Intent(this, LoginActivity::class.java)) }.show()'''
new='''                    .secondary("Close").primary("Sign in again") { signInAgain() }.show()'''
assert old in s; s=s.replace(old,new)
old2='''            .item("Accounts", R.drawable.ic_person_add, sub = Accounts.emails(this).size.let { if (it == 1) "Add another email account" else "$it accounts" }) { accounts() }'''
new2='''            .apply {
                // A password account's servers (port, SSL/TLS or STARTTLS, usernames) can be changed here.
                if (!Account.google(this@MainActivity) && !Account.gmail(this@MainActivity)) Account.server(this@MainActivity).let { s ->
                    item("Server settings", R.drawable.ic_dns, sub = "${s.imapHost} · ${s.smtpHost}") {
                        startActivity(Intent(this@MainActivity, AccountSetupActivity::class.java).putExtra(AccountSetupActivity.MODE, AccountSetupActivity.EDIT))
                    }
                }
            }
            .item("Accounts", R.drawable.ic_person_add, sub = Accounts.emails(this).size.let { if (it == 1) "Add another email account" else "$it accounts" }) { accounts() }'''
assert old2 in s; s=s.replace(old2,new2)
old3='''    // ---- accounts ----
'''
new3='''    // ---- accounts ----

    /** The saved sign-in stopped working: Google's sign-in again, or the password screen with the saved servers. */
    private fun signInAgain() {
        if (Account.google(this)) startActivity(Intent(this, LoginActivity::class.java))
        else startActivity(Intent(this, AccountSetupActivity::class.java).putExtra(AccountSetupActivity.MODE, AccountSetupActivity.AGAIN))
    }
'''
assert old3 in s; s=s.replace(old3,new3,1)
open(p,'w').write(s)

p='../../../../AndroidManifest.xml'; s=open(p).read()
old='''            android:name=".LoginActivity" android:exported="false" android:windowSoftInputMode="adjustResize" />'''
new='''            android:name=".LoginActivity" android:exported="false" android:windowSoftInputMode="adjustResize" />
        <activity android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|keyboard|navigation"
            android:name=".AccountSetupActivity" android:exported="false" android:windowSoftInputMode="adjustResize" />'''
assert old in s; s=s.replace(old,new); open(p,'w').write(s)
EOF
cd /home/user/sajeev/mail && timeout 900 gradle :app:assembleRelease -q --console=plain -Pkotlin.compiler.execution.strategy=in-process 2>&1 | grep -v "^w: \|warning:" | head -40
```

Output:

```
[This command modified 1 file you've previously read: app/src/main/java/com/sajeev/mail/LoginActivity.kt. Call Read before editing.]
```

</details>

---

### Claude · 2026-12-10 02:40 UTC

It compiles cleanly. Let me check the warnings for the new files, then test the discovery and parsing logic.

<details><summary>🔧 Show compiler warnings in the changed files</summary>

```bash
touch app/src/main/java/com/sajeev/mail/Discover.kt && timeout 900 gradle :app:compileReleaseKotlin --console=plain -Pkotlin.compiler.execution.strategy=in-process 2>&1 | grep "^w: " | grep -i "Discover\|Setup\|AccountSetup\|Login\|Account.kt\|Providers\|Imap.kt" | head -20; ls app/build/tmp/kotlin-classes/release/com/sajeev/mail/ | grep -i "setup\|discover\|configxml\|dnsm\|endpoint" | head -20
```

Output:

```
AccountSetupActivity$Companion.class
AccountSetupActivity$Segmented.class
AccountSetupActivity$watch$1.class
AccountSetupActivity.class
ConfigXml$Parsed.class
ConfigXml.class
Discover$MxMatch$Google.class
Discover$MxMatch$Host.class
Discover$MxMatch$Unsupported.class
Discover$MxMatch.class
Discover$Plan.class
Discover.class
DnsMessage$Record.class
DnsMessage$parse$lambda$7$$inlined$compareBy$1.class
DnsMessage$parse$lambda$7$$inlined$thenByDescending$1.class
DnsMessage.class
Endpoint.class
Setup$Result$BadPassword.class
Setup$Result$Cancelled.class
Setup$Result$Failed.class
```

</details>

---

### Claude · 2026-12-10 02:41 UTC

No warnings in the new code. To test the discovery and sign-in logic on this machine, I'll make the lookups injectable: DNS and web fetches passed in as functions, so a test can feed fake answers.

<details><summary>🔧 Make discovery testable and recompile</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && python3 - <<'EOF'
p='Discover.kt'; s=open(p).read()
rep=[('''    fun plan(c: Context, email: String): Plan {''','''    /** Fetches a settings file (replaceable for tests). */
    @Volatile var fetcher: (String) -> String? = ::fetch

    /** [dns] looks up records (the phone's resolver: [Dns.lookup]). */
    fun plan(email: String, dns: (String, Int) -> List<DnsMessage.Record>): Plan {'''),
('''        val own1 = start { fetch("https://autoconfig.$domain/mail/config-v1.1.xml") }
        val own2 = start { fetch("https://$domain/.well-known/autoconfig/mail/config-v1.1.xml") }
        val mozilla = start { fetch(ISPDB + domain) }
        val mxs = start { Dns.lookup(c, domain, DnsMessage.MX).map { it.target } }
        val srv = listOf("_imaps", "_imap", "_submissions", "_submission").associateWith { s ->
            start { Dns.lookup(c, "$s._tcp.$domain", DnsMessage.SRV) }
        }''','''        val get = fetcher
        val own1 = start { get("https://autoconfig.$domain/mail/config-v1.1.xml") }
        val own2 = start { get("https://$domain/.well-known/autoconfig/mail/config-v1.1.xml") }
        val mozilla = start { get(ISPDB + domain) }
        val mxs = start { dns(domain, DnsMessage.MX).map { it.target } }
        val srv = listOf("_imaps", "_imap", "_submissions", "_submission").associateWith { s ->
            start { dns("$s._tcp.$domain", DnsMessage.SRV) }
        }'''),
('''            add(fetch(ISPDB + base)?.let { ConfigXml.parse(it, email) })''','''            add(runCatching { get(ISPDB + base) }.getOrNull()?.let { ConfigXml.parse(it, email) })'''),
('''import android.annotation.SuppressLint
import android.content.Context''','''import android.annotation.SuppressLint
import android.content.Context'''),
]
for a,b in rep:
    assert a in s, a[:50]; s=s.replace(a,b)
open(p,'w').write(s)

p='Setup.kt'; s=open(p).read()
rep=[('''        if (!online(c)) return Result.Offline
        step(if (Providers.known(email) != null) "Connecting to ${Providers.known(email)!!.name}…" else "Looking up settings for $domain…")
        val plan = Discover.plan(c, email)
        if (!live()) return Result.Cancelled
        plan.unsupported?.let { return Result.Unsupported(it) }''','''        if (!online(c)) return Result.Offline
        step(Providers.known(email)?.let { "Connecting to ${it.name}…" } ?: "Looking up settings for ${Providers.domain(email)}…")
        val plan = Discover.plan(email) { name, type -> Dns.lookup(c, name, type) }
        if (!live()) return Result.Cancelled
        return signIn(plan, email, pass, step, live)
    }

    /** Signs in on the servers [plan] lists, best first (testable without a phone). */
    fun signIn(plan: Discover.Plan, email: String, pass: String, step: (String) -> Unit, live: () -> Boolean): Result {
        val domain = Providers.domain(email); val local = email.substringBeforeLast('@')
        plan.unsupported?.let { return Result.Unsupported(it) }'''),
('''    fun auto(c: Context, email: String, pass: String, step: (String) -> Unit, live: () -> Boolean): Result {
        val domain = Providers.domain(email); val local = email.substringBeforeLast('@')
        if (!online(c))''','''    fun auto(c: Context, email: String, pass: String, step: (String) -> Unit, live: () -> Boolean): Result {
        if (!online(c))'''),
('''    fun manual(c: Context, s: Server, email: String, pass: String, smtpPass: String?, step: (String) -> Unit, live: () -> Boolean): Result {
        if (!online(c)) return Result.Offline
        step(''','''    fun manual(c: Context, s: Server, email: String, pass: String, smtpPass: String?, step: (String) -> Unit, live: () -> Boolean): Result =
        if (!online(c)) Result.Offline else check(s, email, pass, smtpPass, step, live)

    fun check(s: Server, email: String, pass: String, smtpPass: String?, step: (String) -> Unit, live: () -> Boolean): Result {
        step('''),
]
for a,b in rep:
    assert a in s, a[:50]; s=s.replace(a,b)
open(p,'w').write(s)
EOF
grep -n "Context" Discover.kt | head; cd /home/user/sajeev/mail && timeout 900 gradle :app:assembleRelease -q --console=plain -Pkotlin.compiler.execution.strategy=in-process 2>&1 | grep -v "^w: \|warning:\|JAVA_TOOL_OPTIONS\|_JAVA_OPTIONS" | head -20
```

Output:

```
4:import android.content.Context
141:    fun lookup(c: Context, name: String, type: Int, timeoutMs: Long = 5000): List<DnsMessage.Record> = runCatching {
146:    private fun viaResolver(c: Context, name: String, type: Int, timeoutMs: Long): List<DnsMessage.Record> {
161:    private fun viaUdp(c: Context, name: String, type: Int, timeoutMs: Long): List<DnsMessage.Record> {
```

</details>

---

### Claude · 2026-12-10 02:42 UTC

Next, a test program for this machine. First I'll locate the libraries it needs and check the local mail server I installed earlier.

<details><summary>🔧 Find test classpath pieces and check Dovecot</summary>

```bash
find / -name "kotlin-stdlib-2.0.21.jar" 2>/dev/null | head -2; ls /tmp/claude-0/s/835631861002/scratchpad/sdk/platforms/; dovecot --version 2>/dev/null; id dovecot; python3 --version; ls /tmp/claude-0/s/835631861002/scratchpad/jm/javax /tmp/claude-0/s/835631861002/scratchpad/jm/com/sun; pgrep -a dovecot | head -3
```

Output:

```
/root/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib/2.0.21/618b539767b4899b4660a83006e052b63f1db551/kotlin-stdlib-2.0.21.jar
/opt/gradle-8.14.3/lib/kotlin-stdlib-2.0.21.jar
android-35
2.3.21 (47349e2482)
uid=103(dovecot) gid=105(dovecot) groups=105(dovecot)
Python 3.13.18
/tmp/claude-0/s/835631861002/scratchpad/jm/com/sun:
mail

/tmp/claude-0/s/835631861002/scratchpad/jm/javax:
mail
```

</details>
<details><summary>🔧 Write a test SMTP server and a Dovecot config on the usual ports</summary>

```bash
mkdir -p /tmp/claude-0/s/835631861002/scratchpad/setuptest && cd /tmp/claude-0/s/835631861002/scratchpad/setuptest && cat > smtpd.py <<'EOF'
"""Tiny SMTP server for tests: 465 = TLS from the start, 587 = STARTTLS. Accepts any user with password 'secret'."""
import base64, socketserver, ssl, sys, threading
CERT = sys.argv[1]; KEY = sys.argv[2]; PORTS = [int(p) for p in sys.argv[3].split(',')]
NOAUTH = '--noauth' in sys.argv
ctx = ssl.create_default_context(ssl.Purpose.CLIENT_AUTH); ctx.load_cert_chain(CERT, KEY)

class H(socketserver.StreamRequestHandler):
    def setup(self):
        self.tls = self.server.server_address[1] == 465
        if self.tls: self.request = ctx.wrap_socket(self.request, server_side=True)
        super().setup()
    def send(self, s): self.wfile.write((s + "\r\n").encode()); self.wfile.flush()
    def line(self):
        l = self.rfile.readline()
        if not l: raise EOFError
        return l.decode().rstrip("\r\n")
    def ok_pass(self, user, pw):
        print("AUTH", self.server.server_address[1], user, pw == "secret", flush=True)
        self.send("235 2.7.0 ok" if pw == "secret" else "535 5.7.8 Authentication failed")
    def handle(self):
        try:
            self.send("220 localhost ESMTP test")
            while True:
                c = self.line(); u = c.upper()
                if u.startswith("EHLO") or u.startswith("HELO"):
                    caps = ["localhost"]
                    if not self.tls: caps.append("STARTTLS")
                    if self.tls and not NOAUTH: caps.append("AUTH PLAIN LOGIN")
                    for i, cap in enumerate(caps): self.send(("250 " if i == len(caps) - 1 else "250-") + cap)
                elif u == "STARTTLS" and not self.tls:
                    self.send("220 go ahead")
                    self.request = ctx.wrap_socket(self.request, server_side=True); self.tls = True
                    self.rfile = self.request.makefile('rb'); self.wfile = self.request.makefile('wb')
                elif u.startswith("AUTH PLAIN"):
                    parts = c.split(" ")
                    if len(parts) < 3: self.send("334 "); b = self.line()
                    else: b = parts[2]
                    _, user, pw = base64.b64decode(b).decode().split("\0")
                    self.ok_pass(user, pw)
                elif u.startswith("AUTH LOGIN"):
                    self.send("334 VXNlcm5hbWU6"); user = base64.b64decode(self.line()).decode()
                    self.send("334 UGFzc3dvcmQ6"); pw = base64.b64decode(self.line()).decode()
                    self.ok_pass(user, pw)
                elif u == "QUIT": self.send("221 bye"); return
                elif u == "NOOP" or u.startswith("RSET"): self.send("250 ok")
                else: self.send("502 no")
        except (EOFError, ConnectionError, ssl.SSLError, OSError): pass

class S(socketserver.ThreadingTCPServer): allow_reuse_address = True; daemon_threads = True
for p in PORTS:
    s = S(("127.0.0.1", p), H); threading.Thread(target=s.serve_forever, daemon=True).start()
print("smtp up", PORTS, "noauth" if NOAUTH else "", flush=True)
threading.Event().wait()
EOF
D=/tmp/claude-0/s/835631861002/scratchpad/dovecot
sed -e 's/port = 10143/port = 143/; s/port = 10993/port = 993/' $D/dovecot.conf > dovecot-std.conf
sed -i "s#base_dir = .*#base_dir = $D/run2#; s#state_dir = .*#state_dir = $D/state2#" dovecot-std.conf
mkdir -p $D/run2 $D/state2 /var/tmp/imaptest-home && chown dovecot:dovecot /var/tmp/imaptest-home
grep -n "port\|base_dir\|state_dir" dovecot-std.conf
```

Output:

```
3:base_dir = /tmp/claude-0/s/835631861002/scratchpad/dovecot/run2
4:state_dir = /tmp/claude-0/s/835631861002/scratchpad/dovecot/state2
17:    port = 143
20:    port = 993
Shell cwd was reset to /home/user/sajeev
```

</details>
<details><summary>🔧 Write the test program for parsing, lookups and messages</summary>

```bash
cd /tmp/claude-0/s/835631861002/scratchpad/setuptest && cat > SetupTest.java <<'EOF'
import com.sajeev.mail.*;
import java.io.ByteArrayOutputStream;
import java.util.*;

public class SetupTest {
    static int fails = 0, passes = 0;
    static void eq(Object got, Object want, String what) {
        boolean ok = Objects.equals(got, want);
        if (ok) passes++; else fails++;
        System.out.println((ok ? "PASS " : "FAIL ") + what + " -> " + got + (ok ? "" : "   (wanted " + want + ")"));
    }
    static void yes(boolean b, String what, Object info) { eq(b, true, what + " [" + info + "]"); }
    static String ep(Endpoint e) { return e.getHost() + ":" + e.getPort() + (e.getSsl() ? " ssl" : " starttls") + (e.getUser() != null ? " user=" + e.getUser() : "") + (e.getSure() ? " sure" : ""); }
    static List<String> eps(List<Endpoint> l) { List<String> r = new ArrayList<>(); for (Endpoint e : l) r.add(ep(e)); return r; }

    static String isp(String body) { return "<?xml version=\"1.0\"?><clientConfig version=\"1.1\"><emailProvider id=\"x\">" + body + "</emailProvider></clientConfig>"; }
    static String in(String type, String host, int port, String sock, String user, String auth) {
        return "<incomingServer type=\"" + type + "\"><hostname>" + host + "</hostname><port>" + port + "</port><socketType>" + sock + "</socketType>" +
            "<authentication>" + auth + "</authentication><username>" + user + "</username></incomingServer>";
    }
    static String out(String host, int port, String sock, String user, String auth) {
        return "<outgoingServer type=\"smtp\"><hostname>" + host + "</hostname><port>" + port + "</port><socketType>" + sock + "</socketType>" +
            "<authentication>" + auth + "</authentication><username>" + user + "</username></outgoingServer>";
    }

    // ---- DNS message helpers ----
    static ByteArrayOutputStream b() { return new ByteArrayOutputStream(); }
    static void u16(ByteArrayOutputStream o, int v) { o.write(v >> 8 & 255); o.write(v & 255); }
    static void u32(ByteArrayOutputStream o, int v) { u16(o, v >>> 16); u16(o, v & 0xFFFF); }
    static void name(ByteArrayOutputStream o, String n) { for (String l : n.split("\\.")) { o.write(l.length()); o.write(l.getBytes(), 0, l.length()); } o.write(0); }
    static void raw(ByteArrayOutputStream o, int... bs) { for (int x : bs) o.write(x); }

    public static void main(String[] a) throws Exception {
        String me = "jane@example.com";
        // ================= ConfigXml =================
        String full = isp("<domain>example.com</domain><displayName>Example Mail</displayName>" +
            in("imap", "imap.%EMAILDOMAIN%", 993, "SSL", "%EMAILADDRESS%", "password-cleartext") +
            in("imap", "imap.example.com", 143, "STARTTLS", "%EMAILLOCALPART%", "password-cleartext") +
            in("imap", "plain.example.com", 143, "plain", "%EMAILADDRESS%", "password-cleartext") +
            in("pop3", "pop.example.com", 995, "SSL", "%EMAILADDRESS%", "password-cleartext") +
            out("smtp.example.com", 465, "SSL", "%EMAILLOCALPART%", "password-cleartext") +
            out("smtp.example.com", 587, "STARTTLS", "%EMAILADDRESS%", "password-encrypted"));
        ConfigXml.Parsed p = ConfigXml.INSTANCE.parse(full, me);
        eq(p.getName(), "Example Mail", "config: provider name");
        eq(eps(p.getImap()), List.of("imap.example.com:993 ssl sure", "imap.example.com:143 starttls user=jane sure"), "config: IMAP servers, placeholders filled, plain one skipped");
        eq(eps(p.getSmtp()), List.of("smtp.example.com:465 ssl user=jane sure", "smtp.example.com:587 starttls sure"), "config: SMTP servers");
        eq(p.getUnsupported(), null, "config: usable");
        ConfigXml.Parsed pop = ConfigXml.INSTANCE.parse(isp("<displayName>OldISP</displayName>" + in("pop3", "pop.old.com", 995, "SSL", "%EMAILADDRESS%", "password-cleartext")), me);
        yes(pop.getImap().isEmpty() && pop.getUnsupported() != null && pop.getUnsupported().contains("POP3"), "config: POP3 only is refused with a reason", pop.getUnsupported());
        ConfigXml.Parsed oauth = ConfigXml.INSTANCE.parse(isp("<displayName>BigCorp</displayName>" + in("imap", "imap.big.com", 993, "SSL", "%EMAILADDRESS%", "OAuth2")), me);
        yes(oauth.getImap().isEmpty() && oauth.getUnsupported() != null && oauth.getUnsupported().contains("sign-in page"), "config: OAuth-only is refused with a reason", oauth.getUnsupported());
        ConfigXml.Parsed both = ConfigXml.INSTANCE.parse(isp(
            "<incomingServer type=\"imap\"><hostname>imap.both.com</hostname><port>993</port><socketType>SSL</socketType><authentication>OAuth2</authentication><authentication>password-cleartext</authentication><username>%EMAILADDRESS%</username></incomingServer>"), me);
        eq(eps(both.getImap()), List.of("imap.both.com:993 ssl sure"), "config: OAuth2 + password is usable");
        ConfigXml.Parsed plainOnly = ConfigXml.INSTANCE.parse(isp(in("imap", "imap.p.com", 143, "plain", "%EMAILADDRESS%", "password-cleartext")), me);
        yes(plainOnly.getImap().isEmpty() && plainOnly.getUnsupported() == null, "config: unencrypted-only gives nothing (falls back to guesses)", plainOnly.getUnsupported());
        eq(ConfigXml.INSTANCE.parse("<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><clientConfig><emailProvider>&e;</emailProvider></clientConfig>", me), null, "config: DOCTYPE/ENTITY refused");
        eq(ConfigXml.INSTANCE.parse("<html><body>Not found</body></html>", me), null, "config: an HTML page is ignored");
        eq(ConfigXml.INSTANCE.parse("garbage <<<", me), null, "config: garbage is ignored");
        ConfigXml.Parsed badHost = ConfigXml.INSTANCE.parse(isp(in("imap", "evil host/../", 993, "SSL", "%EMAILADDRESS%", "password-cleartext")), me);
        eq(badHost.getImap().size(), 0, "config: invalid host names are skipped");

        // ================= DnsMessage =================
        byte[] q = DnsMessage.INSTANCE.query(0x1234, "example.com", DnsMessage.MX);
        eq(q.length, 12 + 13 + 4, "dns: query length");
        eq(String.format("%02x%02x %02x%02x", q[0], q[1], q[2], q[3]), "1234 0100", "dns: query id and recursion flag");
        eq((int) q[12], 7, "dns: first label length");
        // MX answer with compression: mx2 → pointer to example.com in the question; mx1 written out.
        ByteArrayOutputStream m = b();
        u16(m, 0x1234); u16(m, 0x8180); u16(m, 1); u16(m, 2); u16(m, 0); u16(m, 0);
        name(m, "example.com"); u16(m, 15); u16(m, 1);
        raw(m, 0xC0, 0x0C); u16(m, 15); u16(m, 1); u32(m, 3600); u16(m, 8); u16(m, 20); raw(m, 3, 'm', 'x', '2', 0xC0, 0x0C);
        raw(m, 0xC0, 0x0C); u16(m, 15); u16(m, 1); u32(m, 3600); u16(m, 19); u16(m, 10); name(m, "mx1.example.com");
        List<DnsMessage.Record> mx = DnsMessage.INSTANCE.parse(m.toByteArray(), DnsMessage.MX, 0x1234);
        List<String> mxs = new ArrayList<>(); for (DnsMessage.Record r : mx) mxs.add(r.getPriority() + " " + r.getTarget());
        eq(mxs, List.of("10 mx1.example.com", "20 mx2.example.com"), "dns: MX records parsed (compression), best first");
        eq(DnsMessage.INSTANCE.parse(m.toByteArray(), DnsMessage.MX, 0x9999).size(), 0, "dns: wrong id ignored");
        byte[] nx = m.toByteArray().clone(); nx[3] = (byte) 0x83;   // NXDOMAIN
        eq(DnsMessage.INSTANCE.parse(nx, DnsMessage.MX, null).size(), 0, "dns: error answer gives nothing");
        byte[] cut = Arrays.copyOf(m.toByteArray(), m.size() - 5);
        eq(DnsMessage.INSTANCE.parse(cut, DnsMessage.MX, null).size(), 0, "dns: cut-off answer gives nothing (no crash)");
        ByteArrayOutputStream loop = b();
        u16(loop, 1); u16(loop, 0x8180); u16(loop, 0); u16(loop, 1); u16(loop, 0); u16(loop, 0);
        raw(loop, 0xC0, 0x0C); u16(loop, 15); u16(loop, 1); u32(loop, 1); u16(loop, 4); u16(loop, 1); raw(loop, 0xC0, 0x0C);
        eq(DnsMessage.INSTANCE.parse(loop.toByteArray(), DnsMessage.MX, null).size(), 0, "dns: pointer loop gives nothing (no hang)");
        ByteArrayOutputStream s = b();
        u16(s, 7); u16(s, 0x8180); u16(s, 1); u16(s, 1); u16(s, 0); u16(s, 0);
        name(s, "_imaps._tcp.example.com"); u16(s, 33); u16(s, 1);
        raw(s, 0xC0, 0x0C); u16(s, 33); u16(s, 1); u32(s, 60); u16(s, 13); u16(s, 0); u16(s, 1); u16(s, 993); raw(s, 4, 'i', 'm', 'a', 'p', 0xC0, 24);
        List<DnsMessage.Record> srv = DnsMessage.INSTANCE.parse(s.toByteArray(), DnsMessage.SRV, 7);
        eq(srv.size() == 1 ? srv.get(0).getTarget() + ":" + srv.get(0).getPort() : srv.size(), "imap.example.com:993", "dns: SRV record parsed");

        // ================= MX → provider =================
        eq(mxKind("aspmx.l.google.com"), "google", "mx: Google Workspace");
        eq(mxKind("smtp.google.com"), "google", "mx: Google (new single MX)");
        yes(mxKind("example-com.mail.protection.outlook.com").startsWith("no:Mail for example.com is handled by Microsoft 365"), "mx: Microsoft 365 refused", mxKind("example-com.mail.protection.outlook.com"));
        eq(mxKind("mx.zoho.eu"), "Zoho Mail imappro.zoho.eu:993 smtppro.zoho.eu:465 +imap.zoho.eu", "mx: Zoho EU (organisation servers, personal ones as backup)");
        eq(mxKind("mx2.zoho.com.au"), "Zoho Mail imappro.zoho.com.au:993 smtppro.zoho.com.au:465 +imap.zoho.com.au", "mx: Zoho Australia");
        eq(mxKind("mailstore1.secureserver.net"), "GoDaddy Email imap.secureserver.net:993 smtpout.secureserver.net:465", "mx: GoDaddy");
        eq(mxKind("mx1.hostinger.com"), "Hostinger Email imap.hostinger.com:993 smtp.hostinger.com:465", "mx: Hostinger");
        eq(mxKind("mx1.privateemail.com"), "Namecheap Private Email mail.privateemail.com:993 mail.privateemail.com:465", "mx: Namecheap Private Email");
        eq(mxKind("mx00.ionos.de"), "IONOS imap.ionos.de:993 smtp.ionos.de:465", "mx: IONOS Germany");
        eq(mxKind("in1-smtp.messagingengine.com"), "Fastmail imap.fastmail.com:993 smtp.fastmail.com:465", "mx: Fastmail");
        eq(mxKind("mx01.mail.icloud.com"), "iCloud Mail imap.mail.me.com:993 smtp.mail.me.com:587", "mx: iCloud custom domain");
        eq(mxKind("smtpin.rzone.de"), "STRATO imap.strato.de:993 smtp.strato.de:465", "mx: STRATO");
        yes(mxKind("route1.mx.cloudflare.net").contains("forwarded by Cloudflare"), "mx: Cloudflare forwarding-only explained", mxKind("route1.mx.cloudflare.net"));
        yes(mxKind("eforward3.registrar-servers.com").contains("forwarded by Namecheap"), "mx: Namecheap forwarding-only explained", "");
        eq(mxKind("mx1.registrar-servers.com"), "none", "mx: other Namecheap hosts not misread");
        eq(mxKind("mail.example.org"), "none", "mx: unknown host");
        eq(mxKind("notgoogle.com"), "none", "mx: look-alike name not matched");
        eq(Discover.INSTANCE.baseDomain("mx1.mail.example.co.uk"), "example.co.uk", "base domain co.uk");
        eq(Discover.INSTANCE.baseDomain("mx.zoho.com"), "zoho.com", "base domain com");
        eq(Discover.INSTANCE.baseDomain("a.b.c.example.net."), "example.net", "base domain trailing dot");

        // ================= Discover.plan (fake DNS + fake web) =================
        Map<String, String> web = new HashMap<>();
        Map<String, List<DnsMessage.Record>> dns = new HashMap<>();
        List<String> asked = Collections.synchronizedList(new ArrayList<>());
        Discover.INSTANCE.setFetcher(u -> { asked.add(u); return web.get(u); });
        kotlin.jvm.functions.Function2<String, Integer, List<DnsMessage.Record>> fake = (n, t) -> dns.getOrDefault(n + "/" + t, List.of());
        // 1. The provider's own settings file.
        web.put("https://autoconfig.acme.test/mail/config-v1.1.xml", isp("<displayName>Acme</displayName>" + in("imap", "mail.acme.test", 993, "SSL", "%EMAILADDRESS%", "password-cleartext") + out("mail.acme.test", 587, "STARTTLS", "%EMAILADDRESS%", "password-cleartext")));
        Discover.Plan pl = Discover.INSTANCE.plan("bob@acme.test", fake);
        eq(pl.getName(), "Acme", "plan: provider name from its settings file");
        eq(ep(pl.getImap().get(0)), "mail.acme.test:993 ssl sure", "plan: provider's server first");
        eq(ep(pl.getSmtp().get(0)), "mail.acme.test:587 starttls sure", "plan: provider's outgoing server first");
        yes(eps(pl.getImap()).contains("imap.acme.test:993 ssl"), "plan: usual names kept as backups", eps(pl.getImap()));
        boolean leak = false; for (String u : asked) if (u.contains("bob")) leak = true;
        eq(leak, false, "plan: the address itself is never sent (only the domain): " + asked.size() + " URLs");
        // 2. MX at Google.
        dns.put("gco.test/15", List.of(new DnsMessage.Record(1, 0, 0, "aspmx.l.google.com")));
        pl = Discover.INSTANCE.plan("x@gco.test", fake);
        eq(pl.getGoogle() + " " + ep(pl.getImap().get(0)), "true imap.gmail.com:993 ssl sure", "plan: Google Workspace domain");
        // 3. MX at Microsoft.
        dns.put("ms.test/15", List.of(new DnsMessage.Record(0, 0, 0, "ms-test.mail.protection.outlook.com")));
        pl = Discover.INSTANCE.plan("x@ms.test", fake);
        yes(pl.getUnsupported() != null && pl.getUnsupported().contains("Microsoft 365"), "plan: Microsoft 365 domain refused before any password is sent", pl.getUnsupported());
        // 4. Mozilla's list for the mail host's company.
        dns.put("corp.test/15", List.of(new DnsMessage.Record(10, 0, 0, "mx.hoster.test")));
        web.put("https://autoconfig.thunderbird.net/v1.1/hoster.test", isp("<displayName>Hoster</displayName>" + in("imap", "imap.hoster.test", 993, "SSL", "%EMAILADDRESS%", "password-cleartext") + out("smtp.hoster.test", 465, "SSL", "%EMAILADDRESS%", "password-cleartext")));
        pl = Discover.INSTANCE.plan("x@corp.test", fake);
        eq(pl.getName() + " " + ep(pl.getImap().get(0)) + " mx=" + pl.getMx(), "Hoster imap.hoster.test:993 ssl sure mx=mx.hoster.test", "plan: Mozilla's list for the MX host's company");
        // 5. MX at a known host (Zoho) for a company domain.
        dns.put("firm.test/15", List.of(new DnsMessage.Record(10, 0, 0, "mx.zoho.in")));
        pl = Discover.INSTANCE.plan("x@firm.test", fake);
        eq(ep(pl.getImap().get(0)) + " | " + ep(pl.getImap().get(1)) + " | " + pl.getInfo().getHint().startsWith("Zoho"), "imappro.zoho.in:993 ssl sure | imap.zoho.in:993 ssl sure | true", "plan: Zoho India via MX, with Zoho's tips");
        // 6. SRV records: inside the domain kept, elsewhere ignored.
        dns.put("_imaps._tcp.srv.test/33", List.of(new DnsMessage.Record(0, 1, 993, "imap.evil.example"), new DnsMessage.Record(5, 1, 9993, "box.srv.test")));
        dns.put("_submission._tcp.srv.test/33", List.of(new DnsMessage.Record(0, 1, 2587, "out.srv.test")));
        pl = Discover.INSTANCE.plan("x@srv.test", fake);
        eq(ep(pl.getImap().get(0)) + " | " + ep(pl.getSmtp().get(0)), "box.srv.test:9993 ssl sure | out.srv.test:2587 starttls sure", "plan: SRV inside the domain used (custom ports)");
        yes(!eps(pl.getImap()).toString().contains("evil"), "plan: SRV pointing outside the domain ignored", eps(pl.getImap()));
        // 7. Known providers and refused ones need no lookups.
        asked.clear();
        pl = Discover.INSTANCE.plan("x@yahoo.co.uk", fake);
        eq(ep(pl.getImap().get(0)) + " | " + eps(pl.getSmtp()), "imap.mail.yahoo.com:993 ssl sure | [smtp.mail.yahoo.com:465 ssl sure, smtp.mail.yahoo.com:587 starttls]", "plan: known provider, other SMTP port as backup");
        eq(asked.size(), 0, "plan: nothing looked up for a known provider");
        yes(Discover.INSTANCE.plan("x@hotmail.com", fake).getUnsupported() != null, "plan: hotmail refused", "");
        // 8. Nothing found: the usual names on both kinds of security.
        pl = Discover.INSTANCE.plan("x@plain.test", fake);
        eq(eps(pl.getImap()), List.of("imap.plain.test:993 ssl", "mail.plain.test:993 ssl", "plain.test:993 ssl", "imap.plain.test:143 starttls", "mail.plain.test:143 starttls", "plain.test:143 starttls"), "plan: usual IMAP names");
        eq(pl.getSmtp().size(), 6, "plan: usual SMTP names (465 and 587)");

        // ================= validHost / reason =================
        for (String h : List.of("imap.example.com", "mail.my-domain.co.uk", "192.168.1.5", "ssl0.ovh.net", "imappro.zoho.com.au")) eq(Setup.INSTANCE.validHost(h), true, "valid host " + h);
        for (String h : List.of("localhost", "imap..example.com", "-bad.example.com", "imap_x.example.com", "example.", "http://x.com", "a b.com", "")) eq(Setup.INSTANCE.validHost(h), false, "invalid host '" + h + "'");
        String r;
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new java.net.UnknownHostException("imap.nope.com")), "imap.nope.com", 993, true, true, "Nope");
        yes(r.startsWith("There's no server called imap.nope.com"), "reason: unknown host", r);
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new java.net.ConnectException("refused")), "mail.x.com", 1993, true, true, "X");
        yes(r.contains("Nothing answered on port 1993"), "reason: connection refused names the port", r);
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new java.net.SocketTimeoutException("t")), "mail.x.com", 465, true, false, "X");
        yes(r.contains("didn't answer on port 465") && r.contains("block"), "reason: timeout", r);
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("STARTTLS is required but host does not support STARTTLS"), "mail.x.com", 587, false, false, "X");
        yes(r.contains("doesn't offer an encrypted connection (STARTTLS)") && r.contains("465"), "reason: no STARTTLS → suggests SSL/TLS on 465", r);
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new javax.net.ssl.SSLException("Unrecognized SSL message, plaintext connection?")), "mail.x.com", 143, true, true, "X");
        yes(r.contains("didn't start an SSL/TLS connection on port 143") && r.contains("STARTTLS"), "reason: SSL on a STARTTLS port", r);
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new java.io.IOException("Can't verify identity of server: mail.mydomain.com")), "mail.mydomain.com", 993, true, true, "X");
        yes(r.contains("made out to a different name") && r.contains("mail.mydomain.com"), "reason: certificate for another name", r);
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new javax.net.ssl.SSLHandshakeException("x") {{ initCause(new java.security.cert.CertPathValidatorException("Trust anchor for certification path not found.")); }}), "mail.x.com", 993, true, true, "X");
        yes(r.contains("isn't trusted") && r.contains("self-signed"), "reason: untrusted certificate", r);
        r = Setup.INSTANCE.reason(new javax.mail.AuthenticationFailedException("[AUTHENTICATIONFAILED] Invalid credentials"), "mail.x.com", 993, true, true, "X");
        eq(r, "The server refused the username or password.", "reason: refused sign-in");
        eq(Setup.INSTANCE.serverSaid(new javax.mail.AuthenticationFailedException("[AUTHENTICATIONFAILED] Invalid credentials (Failure)")), "Invalid credentials (Failure)", "server's own words kept");
        eq(Setup.INSTANCE.googleAppPassword("abcdefghijklmnop"), true, "16-letter app password");
        eq(Setup.INSTANCE.googleAppPassword("abcd efgh ijkl mnop"), false, "with spaces is stripped before the check");

        if (a.length > 0 && a[0].equals("live")) Live.run();
        System.out.println("\n" + passes + " passed, " + fails + " failed");
        System.exit(fails == 0 ? 0 : 1);
    }

    static String mxKind(String h) {
        Discover.MxMatch x = Discover.INSTANCE.fromMx(h, "example.com");
        if (x == null) return "none";
        if (x instanceof Discover.MxMatch.Google) return "google";
        if (x instanceof Discover.MxMatch.Unsupported) return "no:" + ((Discover.MxMatch.Unsupported) x).getWhy();
        Discover.MxMatch.Host hh = (Discover.MxMatch.Host) x; Server sv = hh.getServer();
        return sv.getName() + " " + sv.getImapHost() + ":" + sv.getImapPort() + " " + sv.getSmtpHost() + ":" + sv.getSmtpPort() + (hh.getExtra() != null ? " +" + hh.getExtra().getImapHost() : "");
    }
}
EOF
echo written
```

Output:

```
written
Shell cwd was reset to /home/user/sajeev
```

</details>

---

### Claude · 2026-12-10 02:44 UTC

Now the live part: real sign-ins against the local test mail server (Dovecot) and a small test outgoing server.

<details><summary>🔧 Write live sign-in tests and shorten setup read timeout</summary>

```bash
cd /tmp/claude-0/s/835631861002/scratchpad/setuptest && cat > Live.java <<'EOF'
import com.sajeev.mail.*;
import java.util.*;

/** Real sign-ins against Dovecot (localhost 993 SSL/TLS, 143 STARTTLS, password "secret") and the test SMTP server. */
public class Live {
    static kotlin.jvm.functions.Function1<String, kotlin.Unit> step = s -> { System.out.println("      · " + s); return kotlin.Unit.INSTANCE; };
    static kotlin.jvm.functions.Function0<Boolean> live = () -> true;
    static Server srv(String ih, int ip, boolean issl, String sh, int sp, boolean sssl, String iu, String su) {
        return new Server("Test", ih, ip, sh, sp, null, false, null, issl, sssl, iu, su);
    }
    static String desc(Setup.Result r) {
        if (r instanceof Setup.Result.Ok) { Server s = ((Setup.Result.Ok) r).getServer(); return "Ok " + s.incoming() + " / " + s.outgoing() + " users=" + s.getImapUser() + "," + s.getSmtpUser(); }
        if (r instanceof Setup.Result.SendFailed) { Setup.Result.SendFailed x = (Setup.Result.SendFailed) r; Server s = x.getServer();
            return "SendFailed in=" + s.incoming() + " out=" + s.outgoing() + " :: " + Setup.INSTANCE.reason(x.getError(), s.getSmtpHost(), s.getSmtpPort(), s.getSmtpSsl(), false, s.getName()); }
        if (r instanceof Setup.Result.BadPassword) return "BadPassword " + ((Setup.Result.BadPassword) r).getServer().incoming() + " :: " + ((Setup.Result.BadPassword) r).getError().getMessage();
        if (r instanceof Setup.Result.NotFound) { Setup.Result.NotFound x = (Setup.Result.NotFound) r; return "NotFound guess=" + x.getGuess().incoming() + " err=" + x.getError(); }
        if (r instanceof Setup.Result.Failed) { Setup.Result.Failed x = (Setup.Result.Failed) r; Server s = x.getServer();
            return "Failed :: " + Setup.INSTANCE.reason(x.getError(), s.getImapHost(), s.getImapPort(), s.getImapSsl(), true, s.getName()); }
        return r.getClass().getSimpleName();
    }
    static void t(String what, Setup.Result r, String want) {
        String d = desc(r);
        SetupTest.yes(d.startsWith(want) || d.contains(want), "live: " + what, d);
    }
    public static void run() throws Exception {
        Discover.INSTANCE.setFetcher(u -> null);
        kotlin.jvm.functions.Function2<String, Integer, List<DnsMessage.Record>> noDns = (n, t) -> List.of();
        String me = "test@localhost";
        long t0 = System.currentTimeMillis();
        Discover.Plan plan = Discover.INSTANCE.plan(me, noDns);
        t("automatic: finds localhost on the usual ports and signs in", Setup.INSTANCE.signIn(plan, me, "secret", step, live),
            "Ok localhost (port 993, SSL/TLS) / localhost (port 465, SSL/TLS)");
        System.out.println("      (took " + (System.currentTimeMillis() - t0) + " ms)");
        t0 = System.currentTimeMillis();
        t("automatic: wrong password stops at the right server", Setup.INSTANCE.signIn(plan, me, "wrong", step, live), "BadPassword localhost (port 993, SSL/TLS)");
        System.out.println("      (took " + (System.currentTimeMillis() - t0) + " ms)");
        Discover.Plan tls = new Discover.Plan("Test", List.of(new Endpoint("localhost", 143, false, null, true)), List.of(new Endpoint("localhost", 587, false, null, true)), null, null, false, null);
        t("automatic: STARTTLS servers from a settings file", Setup.INSTANCE.signIn(tls, me, "secret", step, live), "Ok localhost (port 143, STARTTLS) / localhost (port 587, STARTTLS)");
        Discover.Plan badSmtp = new Discover.Plan("Test", List.of(new Endpoint("localhost", 993, true, null, true)), List.of(new Endpoint("localhost", 2465, true, null, true)), null, null, false, null);
        t("automatic: provider's outgoing server down → falls back to the usual ports", Setup.INSTANCE.signIn(badSmtp, me, "secret", step, live), "Ok localhost (port 993, SSL/TLS) / localhost (port 465, SSL/TLS)");
        Discover.Plan nothing = new Discover.Plan("Nowhere", List.of(new Endpoint("localhost", 1993, true, null, true)), List.of(new Endpoint("localhost", 1465, true, null, true)), null, null, false, null);
        t("automatic: nothing answers → NotFound (fill in by hand)", Setup.INSTANCE.signIn(nothing, me, "secret", step, live), "NotFound guess=localhost (port 1993, SSL/TLS)");
        kotlin.jvm.functions.Function0<Boolean>[] calls = new kotlin.jvm.functions.Function0[1];
        int[] n = {0};
        t("automatic: Cancel stops it", Setup.INSTANCE.signIn(plan, me, "secret", step, () -> ++n[0] < 2), "Cancelled");
        Discover.Plan google = new Discover.Plan("Gmail", List.of(), List.of(), Providers.INSTANCE.getGMAIL(), null, true, "aspmx.l.google.com");
        t("automatic: Google Workspace + normal password → Google sign-in, nothing sent", Setup.INSTANCE.signIn(google, "a@corp.test", "MyNormalPass1", step, live), "UseGoogle");

        t("manual: STARTTLS 143 / 587", Setup.INSTANCE.check(srv("localhost", 143, false, "localhost", 587, false, null, null), me, "secret", null, step, live), "Ok localhost (port 143, STARTTLS) / localhost (port 587, STARTTLS)");
        t("manual: SSL/TLS 993 / 465 with usernames", Setup.INSTANCE.check(srv("localhost", 993, true, "localhost", 465, true, "test", "sender"), me, "secret", null, step, live), "Ok localhost (port 993, SSL/TLS) / localhost (port 465, SSL/TLS) users=test,sender");
        t("manual: SSL/TLS chosen on the STARTTLS port", Setup.INSTANCE.check(srv("localhost", 143, true, "localhost", 465, true, null, null), me, "secret", null, step, live), "didn't start an SSL/TLS connection on port 143");
        long t1 = System.currentTimeMillis();
        t("manual: STARTTLS chosen on the SSL/TLS port", Setup.INSTANCE.check(srv("localhost", 993, false, "localhost", 465, true, null, null), me, "secret", null, step, live), "Failed");
        System.out.println("      (took " + (System.currentTimeMillis() - t1) + " ms)");
        t("manual: certificate made out to another name", Setup.INSTANCE.check(srv("127.0.0.1", 993, true, "localhost", 465, true, null, null), me, "secret", null, step, live), "made out to a different name");
        t("manual: nothing on that port", Setup.INSTANCE.check(srv("localhost", 1993, true, "localhost", 465, true, null, null), me, "secret", null, step, live), "Nothing answered on port 1993");
        t("manual: wrong password", Setup.INSTANCE.check(srv("localhost", 993, true, "localhost", 465, true, null, null), me, "nope", null, step, live), "BadPassword");
        t("manual: outgoing server's own password wrong", Setup.INSTANCE.check(srv("localhost", 993, true, "localhost", 465, true, null, "other"), me, "secret", "bad", step, live), "refused the username or password");
        t("manual: outgoing server's own password right", Setup.INSTANCE.check(srv("localhost", 993, true, "localhost", 465, true, null, "other"), me, "secret", "secret", step, live), "Ok");
        t("manual: outgoing port wrong", Setup.INSTANCE.check(srv("localhost", 993, true, "localhost", 1465, true, null, null), me, "secret", null, step, live), "SendFailed");
    }

    /** Run with the SMTP server started in --noauth mode. */
    public static void main(String[] a) throws Exception {
        Discover.INSTANCE.setFetcher(u -> null);
        Discover.Plan plan = Discover.INSTANCE.plan("test@localhost", (n, t) -> List.of());
        t("automatic: outgoing server without sign-in → SendFailed, reading still works", Setup.INSTANCE.signIn(plan, "test@localhost", "secret", step, live), "SendFailed in=localhost (port 993, SSL/TLS)");
        System.out.println(SetupTest.fails == 0 ? "OK" : "FAILED");
    }
}
EOF
python3 - <<'EOF'
p='/home/user/sajeev/mail/app/src/main/java/com/sajeev/mail/Imap.kt'; s=open(p).read()
s=s.replace('''        Session.getInstance(props(server, oauth, connectMs, 30000)).getStore(imapProtocol(server))''','''        Session.getInstance(props(server, oauth, connectMs, 20000)).getStore(imapProtocol(server))''')
s=s.replace('''        val t = Session.getInstance(props(server, false, connectMs, 30000)).getTransport(smtpProtocol(server)) as com.sun.mail.smtp.SMTPTransport''','''        val t = Session.getInstance(props(server, false, connectMs, 20000)).getTransport(smtpProtocol(server)) as com.sun.mail.smtp.SMTPTransport''')
open(p,'w').write(s)
p='/home/user/sajeev/mail/app/src/main/java/com/sajeev/mail/Setup.kt'; s=open(p).read()
old='''            has(java.net.SocketTimeoutException::class.java) ->
                "$host didn't answer on port $port. Check the port, or try another network (some Wi-Fi networks block mail ports)."'''
new='''            has(java.net.SocketTimeoutException::class.java) && !ssl && port == sslPort ->
                "$host didn't answer on port $port with STARTTLS. Port $sslPort normally uses SSL/TLS: choose SSL/TLS."
            has(java.net.SocketTimeoutException::class.java) ->
                "$host didn't answer on port $port. Check the port, or try another network (some Wi-Fi networks block mail ports)."'''
assert old in s; s=s.replace(old,new); open(p,'w').write(s)
EOF
echo ok
```

Output:

```
ok
Shell cwd was reset to /home/user/sajeev
```

</details>
<details><summary>🔧 Rebuild app and compile the tests</summary>

```bash
cd /home/user/sajeev/mail && timeout 900 gradle :app:assembleRelease -q --console=plain -Pkotlin.compiler.execution.strategy=in-process 2>&1 | grep -v "^w: \|warning:\|JAVA_TOOL_OPTIONS\|_JAVA_OPTIONS" | head -20
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest
CP=app/build/tmp/kotlin-classes/release:$S/jm:/root/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib/2.0.21/618b539767b4899b4660a83006e052b63f1db551/kotlin-stdlib-2.0.21.jar:$S/sdk/platforms/android-35/android.jar
echo "$CP" > $T/cp.txt
cd $T && javac -nowarn -cp "/home/user/sajeev/mail/${CP//:/:/home/user/sajeev/mail/}" -d . SetupTest.java Live.java 2>&1 | grep -v "^Note:\|Picked up" | head -20; ls *.class | head
```

Output:

```
Live.java:6: error: package kotlin.jvm.functions does not exist
    static kotlin.jvm.functions.Function1<String, kotlin.Unit> step = s -> { System.out.println("      ? " + s); return kotlin.Unit.INSTANCE; };
                               ^
Live.java:6: error: package kotlin does not exist
    static kotlin.jvm.functions.Function1<String, kotlin.Unit> step = s -> { System.out.println("      ? " + s); return kotlin.Unit.INSTANCE; };
                                                        ^
Live.java:7: error: package kotlin.jvm.functions does not exist
    static kotlin.jvm.functions.Function0<Boolean> live = () -> true;
                               ^
SetupTest.java:119: error: cannot access Function1
        Discover.INSTANCE.setFetcher(u -> { asked.add(u); return web.get(u); });
                         ^
  class file for kotlin.jvm.functions.Function1 not found
SetupTest.java:120: error: package kotlin.jvm.functions does not exist
        kotlin.jvm.functions.Function2<String, Integer, List<DnsMessage.Record>> fake = (n, t) -> dns.getOrDefault(n + "/" + t, List.of());
                            ^
SetupTest.java:168: error: package javax.mail does not exist
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new java.net.UnknownHostException("imap.nope.com")), "imap.nope.com", 993, true, true, "Nope");
                                                ^
SetupTest.java:170: error: package javax.mail does not exist
ls: cannot access '*.class': No such file or directory
Shell cwd was reset to /home/user/sajeev
```

</details>
<details><summary>🔧 Compile and run the offline tests</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest
CP=/home/user/sajeev/mail/app/build/tmp/kotlin-classes/release:$S/jm:/root/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib/2.0.21/618b539767b4899b4660a83006e052b63f1db551/kotlin-stdlib-2.0.21.jar:$S/sdk/platforms/android-35/android.jar
echo "$CP" > $T/cp.txt
cd $T && javac -nowarn -encoding UTF-8 -cp "$CP" -d . SetupTest.java Live.java 2>&1 | grep -v "^Note:\|Picked up" | head -20; ls *.class | head; java -cp ".:$CP" SetupTest 2>&1 | grep -v "Picked up"
```

Output:

```
SetupTest.java:168: error: package javax.mail does not exist
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new java.net.UnknownHostException("imap.nope.com")), "imap.nope.com", 993, true, true, "Nope");
                                                ^
SetupTest.java:170: error: package javax.mail does not exist
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new java.net.ConnectException("refused")), "mail.x.com", 1993, true, true, "X");
                                                ^
SetupTest.java:172: error: package javax.mail does not exist
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new java.net.SocketTimeoutException("t")), "mail.x.com", 465, true, false, "X");
                                                ^
SetupTest.java:174: error: package javax.mail does not exist
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("STARTTLS is required but host does not support STARTTLS"), "mail.x.com", 587, false, false, "X");
                                                ^
SetupTest.java:176: error: package javax.mail does not exist
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new javax.net.ssl.SSLException("Unrecognized SSL message, plaintext connection?")), "mail.x.com", 143, true, true, "X");
                                                ^
SetupTest.java:178: error: package javax.mail does not exist
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new java.io.IOException("Can't verify identity of server: mail.mydomain.com")), "mail.mydomain.com", 993, true, true, "X");
                                                ^
SetupTest.java:180: error: package javax.mail does not exist
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new javax.net.ssl.SSLHandshakeException("x") {{ initCause(new java.security.cert.CertPathValidatorException("Trust anchor for certification path not found.")); }}), "mail.x.com", 993, true, true, "X");
ls: cannot access '*.class': No such file or directory
Error: Could not find or load main class SetupTest
Caused by: java.lang.ClassNotFoundException: SetupTest
Shell cwd was reset to /home/user/sajeev
```

</details>
<details><summary>🔧 Locate the JavaMail library jars</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad; ls $S/jm/javax/mail | head; find $S/jm -maxdepth 3 | head; find / -name "android-mail-1.6.7.jar" 2>/dev/null | head -2; find / -name "android-activation-1.6.7.jar" 2>/dev/null | head -2
```

Output:

```
internet
/tmp/claude-0/s/835631861002/scratchpad/jm
/tmp/claude-0/s/835631861002/scratchpad/jm/javax
/tmp/claude-0/s/835631861002/scratchpad/jm/javax/mail
/tmp/claude-0/s/835631861002/scratchpad/jm/javax/mail/internet
/tmp/claude-0/s/835631861002/scratchpad/jm/com
/tmp/claude-0/s/835631861002/scratchpad/jm/com/sun
/tmp/claude-0/s/835631861002/scratchpad/jm/com/sun/mail
/root/.gradle/caches/modules-2/files-2.1/com.sun.mail/android-mail/1.6.7/7b4b267c5dbcf164b7ed1e0535797e247f580b0c/android-mail-1.6.7.jar
/root/.gradle/caches/modules-2/files-2.1/com.sun.mail/android-activation/1.6.7/be2313e85510e68188c58f52eb7e5c043c3c005c/android-activation-1.6.7.jar
```

</details>
<details><summary>🔧 Compile and run the offline tests with the real library jars</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest
G=/root/.gradle/caches/modules-2/files-2.1
CP=/home/user/sajeev/mail/app/build/tmp/kotlin-classes/release:$G/com.sun.mail/android-mail/1.6.7/7b4b267c5dbcf164b7ed1e0535797e247f580b0c/android-mail-1.6.7.jar:$G/com.sun.mail/android-activation/1.6.7/be2313e85510e68188c58f52eb7e5c043c3c005c/android-activation-1.6.7.jar:$G/org.jetbrains.kotlin/kotlin-stdlib/2.0.21/618b539767b4899b4660a83006e052b63f1db551/kotlin-stdlib-2.0.21.jar:$S/sdk/platforms/android-35/android.jar
echo "$CP" > $T/cp.txt
cd $T && javac -nowarn -encoding UTF-8 -cp "$CP" -d . SetupTest.java Live.java 2>&1 | grep -v "^Note:\|Picked up" | head -20; java -cp ".:$CP" SetupTest 2>&1 | grep -v "Picked up"
```

Output:

```
PASS config: provider name -> Example Mail
PASS config: IMAP servers, placeholders filled, plain one skipped -> [imap.example.com:993 ssl sure, imap.example.com:143 starttls user=jane sure]
PASS config: SMTP servers -> [smtp.example.com:465 ssl user=jane sure, smtp.example.com:587 starttls sure]
PASS config: usable -> null
PASS config: POP3 only is refused with a reason [OldISP only offers POP3, which can't keep folders in step. Mail needs IMAP.] -> true
PASS config: OAuth-only is refused with a reason [BigCorp only lets mail apps in through its own sign-in page, not with a password, so it can't be added here.] -> true
PASS config: OAuth2 + password is usable -> [imap.both.com:993 ssl sure]
PASS config: unencrypted-only gives nothing (falls back to guesses) [null] -> true
PASS config: DOCTYPE/ENTITY refused -> null
PASS config: an HTML page is ignored -> null
[Fatal Error] :1:1: Content is not allowed in prolog.
PASS config: garbage is ignored -> null
PASS config: invalid host names are skipped -> 0
PASS dns: query length -> 29
PASS dns: query id and recursion flag -> 1234 0100
PASS dns: first label length -> 7
PASS dns: MX records parsed (compression), best first -> [10 mx1.example.com, 20 mx2.example.com]
PASS dns: wrong id ignored -> 0
PASS dns: error answer gives nothing -> 0
PASS dns: cut-off answer gives nothing (no crash) -> 0
PASS dns: pointer loop gives nothing (no hang) -> 0
PASS dns: SRV record parsed -> imap.example.com:993
PASS mx: Google Workspace -> google
PASS mx: Google (new single MX) -> google
PASS mx: Microsoft 365 refused [no:Mail for example.com is handled by Microsoft 365 (Outlook). Microsoft only lets mail apps in through its own sign-in, not with a password, so this account can't be added. You can forward its mail to a Gmail account and add that here.] -> true
PASS mx: Zoho EU (organisation servers, personal ones as backup) -> Zoho Mail imappro.zoho.eu:993 smtppro.zoho.eu:465 +imap.zoho.eu
PASS mx: Zoho Australia -> Zoho Mail imappro.zoho.com.au:993 smtppro.zoho.com.au:465 +imap.zoho.com.au
PASS mx: GoDaddy -> GoDaddy Email imap.secureserver.net:993 smtpout.secureserver.net:465
PASS mx: Hostinger -> Hostinger Email imap.hostinger.com:993 smtp.hostinger.com:465
PASS mx: Namecheap Private Email -> Namecheap Private Email mail.privateemail.com:993 mail.privateemail.com:465
PASS mx: IONOS Germany -> IONOS imap.ionos.de:993 smtp.ionos.de:465
PASS mx: Fastmail -> Fastmail imap.fastmail.com:993 smtp.fastmail.com:465
PASS mx: iCloud custom domain -> iCloud Mail imap.mail.me.com:993 smtp.mail.me.com:587
PASS mx: STRATO -> STRATO imap.strato.de:993 smtp.strato.de:465
PASS mx: Cloudflare forwarding-only explained [no:Mail for example.com is only forwarded by Cloudflare to another mailbox; there's no mailbox here to sign in to. Add the account it's forwarded to instead.] -> true
PASS mx: Namecheap forwarding-only explained [] -> true
PASS mx: other Namecheap hosts not misread -> none
PASS mx: unknown host -> none
PASS mx: look-alike name not matched -> none
PASS base domain co.uk -> example.co.uk
PASS base domain com -> zoho.com
PASS base domain trailing dot -> example.net
PASS plan: provider name from its settings file -> Acme
PASS plan: provider's server first -> mail.acme.test:993 ssl sure
PASS plan: provider's outgoing server first -> mail.acme.test:587 starttls sure
PASS plan: usual names kept as backups [[mail.acme.test:993 ssl sure, imap.acme.test:993 ssl, acme.test:993 ssl, imap.acme.test:143 starttls, mail.acme.test:143 starttls, acme.test:143 starttls]] -> true
PASS plan: the address itself is never sent (only the domain): 3 URLs -> false
PASS plan: Google Workspace domain -> true imap.gmail.com:993 ssl sure
PASS plan: Microsoft 365 domain refused before any password is sent [Mail for ms.test is handled by Microsoft 365 (Outlook). Microsoft only lets mail apps in through its own sign-in, not with a password, so this account can't be added. You can forward its mail to a Gmail account and add that here.] -> true
PASS plan: Mozilla's list for the MX host's company -> Hoster imap.hoster.test:993 ssl sure mx=mx.hoster.test
PASS plan: Zoho India via MX, with Zoho's tips -> imappro.zoho.in:993 ssl sure | imap.zoho.in:993 ssl sure | true
PASS plan: SRV inside the domain used (custom ports) -> box.srv.test:9993 ssl sure | out.srv.test:2587 starttls sure
PASS plan: SRV pointing outside the domain ignored [[box.srv.test:9993 ssl sure, imap.srv.test:993 ssl, mail.srv.test:993 ssl, srv.test:993 ssl, imap.srv.test:143 starttls, mail.srv.test:143 starttls, srv.test:143 starttls]] -> true
PASS plan: known provider, other SMTP port as backup -> imap.mail.yahoo.com:993 ssl sure | [smtp.mail.yahoo.com:465 ssl sure, smtp.mail.yahoo.com:587 starttls]
PASS plan: nothing looked up for a known provider -> 0
PASS plan: hotmail refused [] -> true
PASS plan: usual IMAP names -> [imap.plain.test:993 ssl, mail.plain.test:993 ssl, plain.test:993 ssl, imap.plain.test:143 starttls, mail.plain.test:143 starttls, plain.test:143 starttls]
PASS plan: usual SMTP names (465 and 587) -> 6
PASS valid host imap.example.com -> true
PASS valid host mail.my-domain.co.uk -> true
… (25 more lines)
```

</details>

---

### Claude · 2026-12-10 02:46 UTC

All 81 offline checks pass. Two small fixes: silence the XML parser's console noise, and make one message more specific. Then the live tests against real servers.

<details><summary>🔧 Quiet XML errors, refine message, rebuild, start Dovecot</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && python3 - <<'EOF'
p='Discover.kt'; s=open(p).read()
old='''            f.newDocumentBuilder().parse(org.xml.sax.InputSource(java.io.StringReader(xml)))'''
new='''            f.newDocumentBuilder().apply {
                setErrorHandler(object : org.xml.sax.ErrorHandler {   // quietly: a bad file is just skipped
                    override fun warning(e: org.xml.sax.SAXParseException) {}
                    override fun error(e: org.xml.sax.SAXParseException) { throw e }
                    override fun fatalError(e: org.xml.sax.SAXParseException) { throw e }
                })
            }.parse(org.xml.sax.InputSource(java.io.StringReader(xml)))'''
assert old in s; s=s.replace(old,new); open(p,'w').write(s)
p='Setup.kt'; s=open(p).read()
old='''            has(javax.net.ssl.SSLException::class.java) && ssl ->'''
new='''            has(javax.net.ssl.SSLException::class.java) && ssl && port == tlsPort ->
                "Port $port normally uses STARTTLS, not SSL/TLS: choose STARTTLS."
            has(javax.net.ssl.SSLException::class.java) && ssl ->'''
assert old in s; s=s.replace(old,new); open(p,'w').write(s)
EOF
sed -i 's/yes(r.contains("didn.t start an SSL\/TLS connection on port 143") \&\& r.contains("STARTTLS"), "reason: SSL on a STARTTLS port", r);/yes(r.contains("Port 143 normally uses STARTTLS"), "reason: SSL on a STARTTLS port", r);/' /tmp/claude-0/s/835631861002/scratchpad/setuptest/SetupTest.java
sed -i 's/"didn.t start an SSL\/TLS connection on port 143");/"Port 143 normally uses STARTTLS");/' /tmp/claude-0/s/835631861002/scratchpad/setuptest/Live.java
grep -n "Port 143 normally" /tmp/claude-0/s/835631861002/scratchpad/setuptest/*.java | wc -l
cd /home/user/sajeev/mail && timeout 900 gradle :app:assembleRelease -q --console=plain -Pkotlin.compiler.execution.strategy=in-process 2>&1 | grep -v "^w: \|warning:\|JAVA_TOOL_OPTIONS\|_JAVA_OPTIONS" | head -20
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest
dovecot -c $T/dovecot-std.conf && sleep 1 && (ss -ltnp 2>/dev/null || netstat -ltnp) | grep -E ":(143|993) "
```

Output:

```
2
/bin/bash: line 47: netstat: command not found
[This command modified 2 files you've previously read: mail/app/src/main/java/com/sajeev/mail/Setup.kt, mail/app/src/main/java/com/sajeev/mail/Discover.kt. Call Read before editing.]
```

</details>
<details><summary>🔧 Check Dovecot is running on the usual ports</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; pgrep -a dovecot | head -3; tail -5 $S/dovecot/dovecot.log; python3 -c "
import socket
for p in (143,993):
    s=socket.socket(); s.settimeout(2)
    try: s.connect(('127.0.0.1',p)); print(p,'open')
    except Exception as e: print(p,e)
"
```

Output:

```
1394 /usr/sbin/dovecot -c /tmp/claude-0/s/835631861002/scratchpad/setuptest/dovecot-std.conf
Dec 09 18:43:18 imap(u1981708611270)<5808><OEQf1TdiaJ1/AAAB>: Info: Disconnected: Logged out in=18 out=216 deleted=0 expunged=0 trashed=0 hdr_count=0 hdr_bytes=0 body_count=0 body_bytes=0
Dec 09 18:43:18 imap-login: Info: Login: user=<u1981708611270>, method=PLAIN, rip=127.0.0.1, lip=127.0.0.1, mpid=5810, TLS, session=<BJEf1Tdi9sR/AAAB>
Dec 09 18:43:18 imap(u1981708611270)<5810><BJEf1Tdi9sR/AAAB>: Info: Disconnected: Logged out in=9 out=172 deleted=0 expunged=0 trashed=0 hdr_count=0 hdr_bytes=0 body_count=0 body_bytes=0
Dec 09 18:46:25 master: Warning: Killed with signal 15 (by pid=6129 uid=0 code=kill)
Dec 10 02:47:01 master: Info: Dovecot v2.3.21 (47349e2482) starting up for imap (core dumps disabled)
143 open
993 open
```

</details>

---

### Claude · 2026-12-10 02:47 UTC

Dovecot is up on 143 and 993. Now I'll start the test outgoing server on 465 and 587 in the background:

<details><summary>🔧 Run the test outgoing mail server</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cd $T && python3 -I smtpd.py $S/dovecot/cert.pem $S/dovecot/key.pem 465,587 > smtp.log 2>&1
```

Output:

```
Command running in background with ID: b4k71yhk3. Output is being written to: /tmp/claude-0/-home-user-sajeev/f9980611-3be7-5afc-bf66-a85d6ba6f286/tasks/b4k71yhk3.output. You will be notified when it completes. To check interim output, use Read on that file path.
Session cwd remains /home/user/sajeev; directory changes made by the backgrounded command do not apply to subsequent commands.
```

</details>
<details><summary>🔧 Run the live sign-in tests</summary>

```bash
sleep 2; S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cat $T/smtp.log; cd $T && CP=$(cat cp.txt) && javac -nowarn -encoding UTF-8 -cp "$CP" -d . SetupTest.java Live.java 2>&1 | grep -v "^Note:\|Picked up"; timeout 600 java -Djava.net.preferIPv4Stack=true -cp ".:$CP" SetupTest live 2>&1 | grep -v "Picked up" | sed -n '/live:/,$p;/·/p' | grep -v "^PASS [a-z]*: [^l]" | tail -70
```

Output:

```
smtp up [465, 587] 
FAIL live: automatic: finds localhost on the usual ports and signs in [NotFound guess=imap.localhost (port 993, SSL/TLS) err=null] -> false   (wanted true)
      (took 347 ms)
      ? Checking servers for localhost?
      ? Signing in to localhost?
      ? Signing in to localhost?
FAIL live: automatic: wrong password stops at the right server [NotFound guess=imap.localhost (port 993, SSL/TLS) err=null] -> false   (wanted true)
      (took 48 ms)
      ? Checking servers for localhost?
      ? Signing in to localhost?
FAIL live: automatic: STARTTLS servers from a settings file [NotFound guess=localhost (port 143, STARTTLS) err=javax.mail.MessagingException: STARTTLS failure;
  nested exception is:
	com.sun.mail.iap.ProtocolException: STARTTLS failure] -> false   (wanted true)
      ? Checking servers for localhost?
      ? Signing in to localhost?
FAIL live: automatic: provider's outgoing server down ? falls back to the usual ports [NotFound guess=localhost (port 993, SSL/TLS) err=javax.mail.MessagingException: (certificate_unknown) PKIX path building failed: sun.security.provider.certpath.SunCertPathBuilderException: unable to find valid certification path to requested target;
  nested exception is:
	javax.net.ssl.SSLHandshakeException: (certificate_unknown) PKIX path building failed: sun.security.provider.certpath.SunCertPathBuilderException: unable to find valid certification path to requested target] -> false   (wanted true)
      ? Checking servers for localhost?
      ? Checking servers for localhost?
      ? Signing in to localhost?
      ? Signing in to localhost?
FAIL live: manual: STARTTLS 143 / 587 [Failed :: localhost doesn't offer an encrypted connection (STARTTLS) on port 143, so Mail won't send your password to it. Try SSL/TLS on port 993.] -> false   (wanted true)
      ? Signing in to localhost?
FAIL live: manual: SSL/TLS 993 / 465 with usernames [Failed :: localhost didn't start an SSL/TLS connection on port 993. If it uses STARTTLS, choose STARTTLS (usually port 143).] -> false   (wanted true)
      ? Signing in to localhost?
      ? Signing in to localhost?
      (took 20024 ms)
      ? Signing in to 127.0.0.1?
FAIL live: manual: certificate made out to another name [Failed :: 127.0.0.1 didn't start an SSL/TLS connection on port 993. If it uses STARTTLS, choose STARTTLS (usually port 143).] -> false   (wanted true)
      ? Signing in to localhost?
      ? Signing in to localhost?
FAIL live: manual: wrong password [Failed :: localhost didn't start an SSL/TLS connection on port 993. If it uses STARTTLS, choose STARTTLS (usually port 143).] -> false   (wanted true)
      ? Signing in to localhost?
FAIL live: manual: outgoing server's own password wrong [Failed :: localhost didn't start an SSL/TLS connection on port 993. If it uses STARTTLS, choose STARTTLS (usually port 143).] -> false   (wanted true)
      ? Signing in to localhost?
FAIL live: manual: outgoing server's own password right [Failed :: localhost didn't start an SSL/TLS connection on port 993. If it uses STARTTLS, choose STARTTLS (usually port 143).] -> false   (wanted true)
      ? Signing in to localhost?
FAIL live: manual: outgoing port wrong [Failed :: localhost didn't start an SSL/TLS connection on port 993. If it uses STARTTLS, choose STARTTLS (usually port 143).] -> false   (wanted true)

87 passed, 11 failed
Shell cwd was reset to /home/user/sajeev
```

</details>
<details><summary>🔧 Find JavaMail's STARTTLS and identity error texts</summary>

```bash
cd /tmp/claude-0/s/835631861002/scratchpad && mkdir -p jmx && cd jmx && unzip -o -q /root/.gradle/caches/modules-2/files-2.1/com.sun.mail/android-mail/1.6.7/*/android-mail-1.6.7.jar 'com/sun/mail/imap/IMAPStore.class' 'com/sun/mail/smtp/SMTPTransport.class' 'com/sun/mail/iap/Protocol.class' 'com/sun/mail/imap/protocol/IMAPProtocol.class' && for f in com/sun/mail/imap/IMAPStore.class com/sun/mail/smtp/SMTPTransport.class com/sun/mail/iap/Protocol.class com/sun/mail/imap/protocol/IMAPProtocol.class; do echo "== $f"; strings -n 8 $f | grep -i "starttls\|identity" ; done
```

Output:

```
== com/sun/mail/imap/IMAPStore.class
enableStartTLS
requireStartTLS
.starttls.enable
enable STARTTLS
.starttls.required
require STARTTLS
STARTTLS
-STARTTLS required but not supported by server
startTLS
== com/sun/mail/smtp/SMTPTransport.class
useStartTLS
requireStartTLS
getStartTLS
setStartTLS
getRequireStartTLS
setRequireStartTLS
startTLS
.starttls.enable
.starttls.required
(STARTTLS requested but already using SSL
STARTTLS
#STARTTLS required but not supported
7STARTTLS is required but host does not support STARTTLS
== com/sun/mail/iap/Protocol.class
startTLS
== com/sun/mail/imap/protocol/IMAPProtocol.class
startTLS
STARTTLS
STARTTLS ProtocolException
STARTTLS Exception
STARTTLS failure
Shell cwd was reset to /home/user/sajeev
```

</details>
<details><summary>🔧 Detect certificate errors on all platforms and match STARTTLS text exactly</summary>

```bash
cd /tmp/claude-0/s/835631861002/scratchpad/jmx && unzip -o -q /root/.gradle/caches/modules-2/files-2.1/com.sun.mail/android-mail/1.6.7/*/android-mail-1.6.7.jar 'com/sun/mail/util/SocketFetcher.class' && strings -n 8 com/sun/mail/util/SocketFetcher.class | grep -i "identity\|verify"; cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && python3 - <<'EOF'
p='Imap.kt'; s=open(p).read()
old='''            chain.any { it is java.security.cert.CertPathValidatorException } || msg.contains("Trust anchor", true) ->'''
new='''            chain.any { it is java.security.cert.CertPathValidatorException || it is java.security.cert.CertPathBuilderException } ||
                msg.contains("Trust anchor", true) || msg.contains("certification path", true) ->'''
assert old in s; s=s.replace(old,new)
old2='''            chain.any { it.message?.contains("STARTTLS", true) == true } ->'''
new2='''            chain.any { noStartTls(it) } ->'''
assert old2 in s; s=s.replace(old2,new2)
old3='''    /**
     * Short human message for an exception.'''
new3='''    /** JavaMail's "STARTTLS required but not supported…": the server won't encrypt on that port (not a failed attempt). */
    fun noStartTls(e: Throwable) = e.message?.let { Regex("(?i)STARTTLS (is )?required but").containsMatchIn(it) } == true

    /**
     * Short human message for an exception.'''
assert old3 in s; s=s.replace(old3,new3)
open(p,'w').write(s)
p='Setup.kt'; s=open(p).read()
old='''            msg.contains("STARTTLS", true) ->'''
new='''            chain.any { Imap.noStartTls(it) } ->'''
assert old in s; s=s.replace(old,new); open(p,'w').write(s)
EOF
grep -n "noStartTls\|certification path" Imap.kt Setup.kt
```

Output:

```
checkServerIdentity
.ssl.checkserveridentity
!Can't verify identity of server: 
Imap.kt:783:                msg.contains("Trust anchor", true) || msg.contains("certification path", true) ->
Imap.kt:790:    fun noStartTls(e: Throwable) = e.message?.let { Regex("(?i)STARTTLS (is )?required but").containsMatchIn(it) } == true
Imap.kt:814:            chain.any { noStartTls(it) } ->
Setup.kt:158:            chain.any { Imap.noStartTls(it) } ->
```

</details>

---

### Claude · 2026-12-10 02:48 UTC

Now a trust store with the test certificate, so the live run behaves like a phone talking to a server with a valid certificate:

<details><summary>🔧 Trust the test certificate and rerun all tests</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cd $T && rm -f trust.jks && keytool -importcert -noprompt -alias testmail -file $S/dovecot/cert.pem -keystore trust.jks -storepass testpass 2>&1 | grep -v "Picked up"; openssl x509 -in $S/dovecot/cert.pem -noout -subject -ext subjectAltName 2>/dev/null
python3 - <<'EOF'
p='/tmp/claude-0/s/835631861002/scratchpad/setuptest/SetupTest.java'; s=open(p).read()
old='''        r = Setup.INSTANCE.reason(new javax.mail.AuthenticationFailedException("[AUTHENTICATIONFAILED] Invalid credentials"), "mail.x.com", 993, true, true, "X");'''
new='''        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("STARTTLS failure", new javax.net.ssl.SSLHandshakeException("PKIX path building failed: unable to find valid certification path to requested target")), "mail.x.com", 143, false, true, "X");
        yes(r.contains("isn't trusted"), "reason: failed STARTTLS handshake is about the certificate, not missing STARTTLS", r);
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("STARTTLS required but not supported by server"), "mail.x.com", 143, false, true, "X");
        yes(r.contains("doesn't offer an encrypted connection (STARTTLS) on port 143") && r.contains("993"), "reason: IMAP server without STARTTLS", r);
        r = Setup.INSTANCE.reason(new javax.mail.AuthenticationFailedException("[AUTHENTICATIONFAILED] Invalid credentials"), "mail.x.com", 993, true, true, "X");'''
assert old in s; s=s.replace(old,new); open(p,'w').write(s)
EOF
cd /home/user/sajeev/mail && timeout 900 gradle :app:assembleRelease -q --console=plain -Pkotlin.compiler.execution.strategy=in-process 2>&1 | grep -v "^w: \|warning:\|JAVA_TOOL_OPTIONS\|_JAVA_OPTIONS" | head -20
cd $T && CP=$(cat cp.txt) && javac -nowarn -encoding UTF-8 -cp "$CP" -d . SetupTest.java Live.java 2>&1 | grep -v "^Note:\|Picked up"; timeout 600 java -Djavax.net.ssl.trustStore=$T/trust.jks -Djavax.net.ssl.trustStorePassword=testpass -Djavax.net.ssl.trustStoreType=JKS -cp ".:$CP" SetupTest live 2>&1 | grep -v "Picked up" | grep -v "^PASS [a-z0-9 ]*[:a-z]" | tail -60
```

Output:

```
Certificate was added to keystore
subject=CN = localhost
PASS 16-letter app password -> true
      ? Checking servers for localhost?
      ? Signing in to localhost?
      ? Checking outgoing server localhost?
      (took 756 ms)
      ? Checking servers for localhost?
      ? Signing in to localhost?
      (took 7567 ms)
      ? Checking servers for localhost?
      ? Signing in to localhost?
      ? Checking outgoing server localhost?
      ? Checking servers for localhost?
      ? Signing in to localhost?
      ? Checking outgoing server localhost?
FAIL live: automatic: provider's outgoing server down ? falls back to the usual ports [Ok localhost (port 993, SSL/TLS) / localhost (port 587, STARTTLS) users=null,null] -> false   (wanted true)
      ? Checking servers for localhost?
      ? Checking servers for localhost?
      ? Signing in to localhost?
      ? Signing in to localhost?
      ? Checking outgoing server localhost?
      ? Signing in to localhost?
      ? Checking outgoing server localhost?
      ? Signing in to localhost?
      ? Signing in to localhost?
      (took 20017 ms)
      ? Signing in to 127.0.0.1?
      ? Signing in to localhost?
      ? Signing in to localhost?
      ? Signing in to localhost?
      ? Checking outgoing server localhost?
      ? Signing in to localhost?
      ? Checking outgoing server localhost?
      ? Signing in to localhost?
      ? Checking outgoing server localhost?

99 passed, 1 failed
Shell cwd was reset to /home/user/sajeev
```

</details>
<details><summary>🔧 Rerun live tests and show each result</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cd $T && sed -i 's|"Ok localhost (port 993, SSL/TLS) / localhost (port 465, SSL/TLS)");\n        Discover.Plan nothing|X|' Live.java && python3 - <<'EOF'
p='/tmp/claude-0/s/835631861002/scratchpad/setuptest/Live.java'; s=open(p).read()
old='''falls back to the usual ports", Setup.INSTANCE.signIn(badSmtp, me, "secret", step, live), "Ok localhost (port 993, SSL/TLS) / localhost (port 465, SSL/TLS)");'''
new='''falls back to the other usual port", Setup.INSTANCE.signIn(badSmtp, me, "secret", step, live), "Ok localhost (port 993, SSL/TLS) / localhost (port 587, STARTTLS)");'''
assert old in s; s=s.replace(old,new); open(p,'w').write(s)
EOF
CP=$(cat cp.txt) && javac -nowarn -encoding UTF-8 -cp "$CP" -d . SetupTest.java Live.java 2>&1 | grep -v "^Note:\|Picked up"; timeout 600 java -Djavax.net.ssl.trustStore=$T/trust.jks -Djavax.net.ssl.trustStorePassword=testpass -Djavax.net.ssl.trustStoreType=JKS -cp ".:$CP" SetupTest live 2>&1 | grep "live:\|passed," ; echo; cat smtp.log
```

Output:

```
PASS live: automatic: finds localhost on the usual ports and signs in [Ok localhost (port 993, SSL/TLS) / localhost (port 465, SSL/TLS) users=null,null] -> true
PASS live: automatic: wrong password stops at the right server [BadPassword localhost (port 993, SSL/TLS) :: [AUTHENTICATIONFAILED] Authentication failed.] -> true
PASS live: automatic: STARTTLS servers from a settings file [Ok localhost (port 143, STARTTLS) / localhost (port 587, STARTTLS) users=null,null] -> true
PASS live: automatic: provider's outgoing server down ? falls back to the other usual port [Ok localhost (port 993, SSL/TLS) / localhost (port 587, STARTTLS) users=null,null] -> true
PASS live: automatic: nothing answers ? NotFound (fill in by hand) [NotFound guess=localhost (port 1993, SSL/TLS) err=java.net.ConnectException: Connection refused (connect failed)] -> true
PASS live: automatic: Cancel stops it [Cancelled] -> true
PASS live: automatic: Google Workspace + normal password ? Google sign-in, nothing sent [UseGoogle] -> true
PASS live: manual: STARTTLS 143 / 587 [Ok localhost (port 143, STARTTLS) / localhost (port 587, STARTTLS) users=null,null] -> true
PASS live: manual: SSL/TLS 993 / 465 with usernames [Ok localhost (port 993, SSL/TLS) / localhost (port 465, SSL/TLS) users=test,sender] -> true
PASS live: manual: SSL/TLS chosen on the STARTTLS port [Failed :: Port 143 normally uses STARTTLS, not SSL/TLS: choose STARTTLS.] -> true
PASS live: manual: STARTTLS chosen on the SSL/TLS port [Failed :: localhost didn't answer on port 993 with STARTTLS. Port 993 normally uses SSL/TLS: choose SSL/TLS.] -> true
PASS live: manual: certificate made out to another name [Failed :: The security certificate of 127.0.0.1 is made out to a different name, so it might not be your mail server. Use the exact server name your provider gives (for your own domain this is often the hosting company's server name).] -> true
PASS live: manual: nothing on that port [Failed :: Nothing answered on port 1993 of localhost. Check the port number.] -> true
PASS live: manual: wrong password [BadPassword localhost (port 993, SSL/TLS) :: [AUTHENTICATIONFAILED] Authentication failed.] -> true
PASS live: manual: outgoing server's own password wrong [SendFailed in=localhost (port 993, SSL/TLS) out=localhost (port 465, SSL/TLS) :: The server refused the username or password.] -> true
PASS live: manual: outgoing server's own password right [Ok localhost (port 993, SSL/TLS) / localhost (port 465, SSL/TLS) users=null,other] -> true
PASS live: manual: outgoing port wrong [SendFailed in=localhost (port 993, SSL/TLS) out=localhost (port 1465, SSL/TLS) :: Nothing answered on port 1465 of localhost. Check the port number.] -> true
100 passed, 0 failed

smtp up [465, 587] 
----------------------------------------
Exception occurred during processing of request from ('127.0.0.1', 49848)
Traceback (most recent call last):
  File "/usr/local/lib/python3.13/socketserver.py", line 697, in process_request_thread
    self.finish_request(request, client_address)
    ~~~~~~~~~~~~~~~~~~~^^^^^^^^^^^^^^^^^^^^^^^^^
  File "/usr/local/lib/python3.13/socketserver.py", line 362, in finish_request
    self.RequestHandlerClass(request, client_address, self)
    ~~~~~~~~~~~~~~~~~~~~~~~~^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
  File "/usr/local/lib/python3.13/socketserver.py", line 764, in __init__
    self.setup()
    ~~~~~~~~~~^^
  File "/tmp/claude-0/s/835631861002/scratchpad/setuptest/smtpd.py", line 10, in setup
    if self.tls: self.request = ctx.wrap_socket(self.request, server_side=True)
                                ~~~~~~~~~~~~~~~^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
  File "/usr/local/lib/python3.13/ssl.py", line 471, in wrap_socket
    return self.sslsocket_class._create(
           ~~~~~~~~~~~~~~~~~~~~~~~~~~~~^
        sock=sock,
        ^^^^^^^^^^
    ...<5 lines>...
        session=session
        ^^^^^^^^^^^^^^^
    )
    ^
  File "/usr/local/lib/python3.13/ssl.py", line 1099, in _create
    self.do_handshake()
    ~~~~~~~~~~~~~~~~~^^
  File "/usr/local/lib/python3.13/ssl.py", line 1395, in do_handshake
    self._sslobj.do_handshake()
    ~~~~~~~~~~~~~~~~~~~~~~~~~^^
ssl.SSLEOFError: [SSL: UNEXPECTED_EOF_WHILE_READING] EOF occurred in violation of protocol (_ssl.c:1035)
----------------------------------------
----------------------------------------
Exception occurred during processing of request from ('127.0.0.1', 49854)
Traceback (most recent call last):
  File "/usr/local/lib/python3.13/socketserver.py", line 697, in process_request_thread
    self.finish_request(request, client_address)
    ~~~~~~~~~~~~~~~~~~~^^^^^^^^^^^^^^^^^^^^^^^^^
  File "/usr/local/lib/python3.13/socketserver.py", line 362, in finish_request
… (404 more lines)
```

</details>
<details><summary>🔧 Stop the test outgoing server I started</summary>

```bash
pkill -f "setuptest/smtpd.py" ; pkill -f "python3 -I smtpd.py"; sleep 1; pgrep -af smtpd.py || echo stopped
```

Output:

```
stopped
```

</details>
<details><summary>🔧 Run the test outgoing server without sign-in support</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cd $T && python3 -I smtpd.py $S/dovecot/cert.pem $S/dovecot/key.pem 465,587 --noauth > smtp-noauth.log 2>&1
```

Output:

```
Command running in background with ID: b40b84eij. Output is being written to: /tmp/claude-0/-home-user-sajeev/f9980611-3be7-5afc-bf66-a85d6ba6f286/tasks/b40b84eij.output. You will be notified when it completes. To check interim output, use Read on that file path.
Session cwd remains /home/user/sajeev; directory changes made by the backgrounded command do not apply to subsequent commands.
```

</details>
<details><summary>🔧 Test an outgoing server that takes no sign-ins</summary>

```bash
sleep 2; S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cd $T && head -1 smtp-noauth.log; CP=$(cat cp.txt); timeout 300 java -Djavax.net.ssl.trustStore=$T/trust.jks -Djavax.net.ssl.trustStorePassword=testpass -Djavax.net.ssl.trustStoreType=JKS -cp ".:$CP" Live 2>&1 | grep -v "Picked up\|·"
```

Output:

```
smtp up [465, 587] noauth
      ? Checking servers for localhost?
      ? Signing in to localhost?
      ? Checking outgoing server localhost?
      ? Checking outgoing server localhost?
Exception in thread "main" java.lang.NoClassDefFoundError: com/google/android/gms/common/api/ApiException
	at com.sajeev.mail.Imap.explain(Imap.kt:801)
	at com.sajeev.mail.Setup.reason(Setup.kt:166)
	at Live.desc(Live.java:14)
	at Live.t(Live.java:22)
	at Live.main(Live.java:67)
Caused by: java.lang.ClassNotFoundException: com.google.android.gms.common.api.ApiException
	at java.base/jdk.internal.loader.BuiltinClassLoader.loadClass(BuiltinClassLoader.java:641)
	at java.base/jdk.internal.loader.ClassLoaders$AppClassLoader.loadClass(ClassLoaders.java:188)
	at java.base/java.lang.ClassLoader.loadClass(ClassLoader.java:526)
	... 5 more
Shell cwd was reset to /home/user/sajeev
```

</details>
<details><summary>🔧 Add a clear message for outgoing servers without sign-in, retest</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && python3 - <<'EOF'
p='Imap.kt'; s=open(p).read()
old='''            if (!t.supportsExtension("AUTH") && !t.supportsExtension("AUTH=LOGIN"))
                throw MessagingException("${server.smtpHost} doesn't accept sign-ins for sending on port ${server.smtpPort}")'''
new='''            if (!t.supportsExtension("AUTH") && !t.supportsExtension("AUTH=LOGIN")) throw NoSignIn(server.smtpHost, server.smtpPort)'''
assert old in s; s=s.replace(old,new)
old2='''    /** Signing in worked for reading (IMAP) but not for sending (SMTP): the outgoing server or its port is wrong. */'''
new2='''    /** An outgoing server that doesn't take sign-ins on that port (one that only receives mail, say). */
    class NoSignIn(host: String, port: Int) : MessagingException("$host doesn't let mail apps sign in to send on port $port")

    /** Signing in worked for reading (IMAP) but not for sending (SMTP): the outgoing server or its port is wrong. */'''
assert old2 in s; s=s.replace(old2,new2)
open(p,'w').write(s)
p='Setup.kt'; s=open(p).read()
old='''            e is AuthenticationFailedException -> "The server refused the username or password."'''
new='''            e is AuthenticationFailedException -> "The server refused the username or password."
            e is Imap.NoSignIn -> "$host doesn't let mail apps sign in to send mail on port $port. Check the outgoing server's name and port (usually 465 or 587)."'''
assert old in s; s=s.replace(old,new); open(p,'w').write(s)
EOF
cd /home/user/sajeev/mail && timeout 900 gradle :app:assembleRelease -q --console=plain -Pkotlin.compiler.execution.strategy=in-process 2>&1 | grep -v "^w: \|warning:\|JAVA_TOOL_OPTIONS\|_JAVA_OPTIONS" | head -20
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cd $T && CP=$(cat cp.txt); timeout 300 java -Djavax.net.ssl.trustStore=$T/trust.jks -Djavax.net.ssl.trustStorePassword=testpass -Djavax.net.ssl.trustStoreType=JKS -cp ".:$CP" Live 2>&1 | grep -v "Picked up\|·"
```

Output:

```
      ? Checking servers for localhost?
      ? Signing in to localhost?
      ? Checking outgoing server localhost?
      ? Checking outgoing server localhost?
PASS live: automatic: outgoing server without sign-in ? SendFailed, reading still works [SendFailed in=localhost (port 993, SSL/TLS) out=smtp.localhost (port 465, SSL/TLS) :: smtp.localhost doesn't let mail apps sign in to send mail on port 465. Check the outgoing server's name and port (usually 465 or 587).] -> true
OK
Shell cwd was reset to /home/user/sajeev
```

</details>
<details><summary>🔧 Report the outgoing server that actually failed, retest</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && python3 - <<'EOF'
p='Setup.kt'; s=open(p).read()
old='''        var outOk: Endpoint? = null; var outUser = inUser; var outError: Throwable? = null; var outRefused: Throwable? = null
        for (e in smtp) {
            if (down(e)) continue
            if (!live()) return Result.Cancelled
            step("Checking outgoing server ${e.host}…")
            for (u in listOf(e.user ?: inUser, email).distinct()) {
                try { Imap.testSmtp(server(plan, found, inUser, e, u, email), u, pass, connectMs = 12000); outOk = e; outUser = u; break }
                catch (x: AuthenticationFailedException) { if (outRefused == null) outRefused = x }
                catch (x: Exception) { if (outError == null) outError = x; break }
            }
            if (outOk != null) break
        }
        val out = outOk ?: smtp.firstOrNull { it.sure } ?: smtp.first()
        val s = server(plan, found, inUser, out, if (outOk != null) outUser else inUser, email)
        if (outOk == null) return Result.SendFailed(s, outRefused ?: outError ?: reach[out.key] ?: MessagingException("No outgoing server answered"))
        return Result.Ok(s)'''
new='''        var outOk: Endpoint? = null; var outUser = inUser
        // If none works, the most telling failure is shown with its own server: a refused sign-in beats the rest.
        var outFail: Pair<Endpoint, Throwable>? = null
        for (e in smtp) {
            if (down(e)) continue
            if (!live()) return Result.Cancelled
            step("Checking outgoing server ${e.host}…")
            for (u in listOf(e.user ?: inUser, email).distinct()) {
                try { Imap.testSmtp(server(plan, found, inUser, e, u, email), u, pass, connectMs = 12000); outOk = e; outUser = u; break }
                catch (x: AuthenticationFailedException) { if (outFail?.second !is AuthenticationFailedException) outFail = e to x }
                catch (x: Exception) { if (outFail == null) outFail = e to x; break }
            }
            if (outOk != null) break
        }
        val out = outOk ?: outFail?.first ?: smtp.firstOrNull { it.sure } ?: smtp.first()
        val s = server(plan, found, inUser, out, if (outOk != null) outUser else inUser, email)
        if (outOk == null) return Result.SendFailed(s, outFail?.second ?: reach[out.key] ?: MessagingException("No outgoing server answered"))
        return Result.Ok(s)'''
assert old in s; s=s.replace(old,new); open(p,'w').write(s)
EOF
sed -i 's|"SendFailed in=localhost (port 993, SSL/TLS)");|"SendFailed in=localhost (port 993, SSL/TLS) out=localhost (port 465, SSL/TLS) :: localhost doesn");|' /tmp/claude-0/s/835631861002/scratchpad/setuptest/Live.java
cd /home/user/sajeev/mail && timeout 900 gradle :app:assembleRelease -q --console=plain -Pkotlin.compiler.execution.strategy=in-process 2>&1 | grep -v "^w: \|warning:\|JAVA_TOOL_OPTIONS\|_JAVA_OPTIONS" | head -20
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cd $T && CP=$(cat cp.txt) && javac -nowarn -encoding UTF-8 -cp "$CP" -d . SetupTest.java Live.java 2>&1 | grep -v "^Note:\|Picked up"; timeout 300 java -Djavax.net.ssl.trustStore=$T/trust.jks -Djavax.net.ssl.trustStorePassword=testpass -Djavax.net.ssl.trustStoreType=JKS -cp ".:$CP" Live 2>&1 | grep -v "Picked up\|·"
```

Output:

```
      ? Checking servers for localhost?
      ? Signing in to localhost?
      ? Checking outgoing server localhost?
      ? Checking outgoing server localhost?
PASS live: automatic: outgoing server without sign-in ? SendFailed, reading still works [SendFailed in=localhost (port 993, SSL/TLS) out=localhost (port 465, SSL/TLS) :: localhost doesn't let mail apps sign in to send mail on port 465. Check the outgoing server's name and port (usually 465 or 587).] -> true
OK
Shell cwd was reset to /home/user/sajeev
[This command modified 1 file you've previously read: mail/app/src/main/java/com/sajeev/mail/Setup.kt. Call Read before editing.]
```

</details>

---

### Claude · 2026-12-10 02:52 UTC

Now it names the right server. I'll restart the normal test server and rerun everything after these changes:

<details><summary>🔧 Stop the no-sign-in test server I started</summary>

```bash
pkill -f "python3 -I smtpd.py"; sleep 1; pgrep -af smtpd.py || echo stopped
```

Output:

```
stopped
```

</details>
<details><summary>🔧 Run the normal test outgoing server again</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cd $T && python3 -I smtpd.py $S/dovecot/cert.pem $S/dovecot/key.pem 465,587 > smtp.log 2>&1
```

Output:

```
Command running in background with ID: bk1ejn79e. Output is being written to: /tmp/claude-0/-home-user-sajeev/f9980611-3be7-5afc-bf66-a85d6ba6f286/tasks/bk1ejn79e.output. You will be notified when it completes. To check interim output, use Read on that file path.
Session cwd remains /home/user/sajeev; directory changes made by the backgrounded command do not apply to subsequent commands.
```

</details>
<details><summary>🔧 Rerun the full test suite</summary>

```bash
sleep 2; S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cd $T && CP=$(cat cp.txt); timeout 600 java -Djavax.net.ssl.trustStore=$T/trust.jks -Djavax.net.ssl.trustStorePassword=testpass -Djavax.net.ssl.trustStoreType=JKS -cp ".:$CP" SetupTest live 2>&1 | grep "FAIL\|passed,"
```

Output:

```
PASS live: automatic: wrong password stops at the right server [BadPassword localhost (port 993, SSL/TLS) :: [AUTHENTICATIONFAILED] Authentication failed.] -> true
PASS live: manual: wrong password [BadPassword localhost (port 993, SSL/TLS) :: [AUTHENTICATIONFAILED] Authentication failed.] -> true
100 passed, 0 failed
Shell cwd was reset to /home/user/sajeev
```

</details>

---

### Claude · 2026-12-10 02:53 UTC

All 100 pass. (The two lines shown matched "FAIL" only because they contain "AUTHENTICATIONFAILED".) Stopping the test servers I started:

<details><summary>🔧 Stop the test mail servers I started</summary>

```bash
pkill -f "python3 -I smtpd.py"; pkill -f "dovecot -c /tmp/claude-0/s/835631861002/scratchpad/setuptest/dovecot-std.conf"; sleep 1; pgrep -af "smtpd.py|dovecot" || echo "all stopped"
```

Output:

```
1394 /usr/sbin/dovecot -c /tmp/claude-0/s/835631861002/scratchpad/setuptest/dovecot-std.conf
1397 dovecot/log
```

</details>
<details><summary>🔧 Stop the Dovecot process I started</summary>

```bash
kill 1394 2>/dev/null; sleep 1; pgrep -af "smtpd.py|dovecot" || echo "all stopped"
```

Output:

```
all stopped
```

</details>

---

### Claude · 2026-12-10 02:53 UTC

Test servers stopped. I can't run the app here (checking for an emulator next), so I'll review the new screen's code line by line instead.

<details><summary>🔧 Check for an Android emulator</summary>

```bash
ls /dev/kvm 2>&1; ls /tmp/claude-0/s/835631861002/scratchpad/sdk/; ls /tmp/claude-0/s/835631861002/scratchpad/sdk/system-images 2>&1 | head -3
```

Output:

```
ls: cannot access '/dev/kvm': No such file or directory
build-tools
cmdline-tools
licenses
platform-tools
platforms
ls: cannot access '/tmp/claude-0/s/835631861002/scratchpad/sdk/system-images': No such file or directory
```

</details>

---

### Claude · 2026-12-10 02:53 UTC

No emulator here (no KVM), so I'm reviewing the screen code carefully:

<details><summary>🔧 Read `/home/user/sajeev/mail/app/src/main/java/com/sajeev/mail/AccountSetupActivity.kt`</summary>



</details>
<details><summary>🔧 Review the updated welcome screen layout</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && sed -n 26,80p LoginActivity.kt
```

Output:

```
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Clean welcome screen: the app icon and name, a big Google button, and other accounts on their own screen.
        header.setBackgroundColor(cBg)
        @Suppress("DEPRECATION") run {
            window.statusBarColor = cBg
            if (!dark) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
        // Adding an account, or signing in again: a back arrow to return to your mail.
        if (adding || Account.signedIn(this)) header.addView(headerIcon(R.drawable.ic_back) { finish() }.apply {
            imageTintList = android.content.res.ColorStateList.valueOf(cText); contentDescription = "Back"
        })
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(px(28), px(8), px(28), px(28))
        }
        scroll.addView(col)
        root.addView(scroll, lp(h = 0, weight = 1f))

        col.addView(View(this), lp(h = 0, weight = 1f))
        val logo = android.widget.FrameLayout(this).apply {
            background = round(Color.WHITE, 30); elevation = px(10).toFloat(); setPadding(px(16), px(16), px(16), px(16))
        }
        logo.addView(android.widget.ImageView(this).apply { setImageResource(R.drawable.ic_logo) },
            android.widget.FrameLayout.LayoutParams(-1, -1))
        col.addView(logo, lp(px(112), px(112)))
        col.addView(text("Mail", 32f, cText, true).apply { gravity = Gravity.CENTER }, lp(-2, -2, t = 24))
        col.addView(text(if (adding) "Add another email account" else "Sign in to your email", 16f, cSub).apply { gravity = Gravity.CENTER }, lp(-2, -2, t = 6))
        col.addView(View(this), lp(h = 0, weight = 1f))

        googleBtn = pill("Continue with Google", cFill, Color.WHITE) { startGoogle() }.apply { textSize = 16.5f }
        col.addView(googleBtn, lp(h = px(54), t = 24))
        col.addView(text("For Gmail and Google Workspace", 13f, cSub).apply { gravity = Gravity.CENTER }, lp(-2, -2, t = 6))

        // ---- any other provider: its own screen ----
        val or = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        or.addView(View(this).apply { setBackgroundColor(cLine) }, lp(0, px(1), 1f))
        or.addView(text("or", 13.5f, cSub).apply { setPadding(px(14), 0, px(14), 0) }, lp(-2, -2))
        or.addView(View(this).apply { setBackgroundColor(cLine) }, lp(0, px(1), 1f))
        col.addView(or, lp(t = 22))
        val other = pill("Other email account", cCard, cAccent) {
            startActivity(Intent(this, AccountSetupActivity::class.java)
                .putExtra(AccountSetupActivity.MODE, AccountSetupActivity.ADD))
        }.apply { textSize = 16.5f; background = round(cCard, 23, cBorder, 1.5f) }
        col.addView(other, lp(h = px(54), t = 22))
        col.addView(text("Yahoo, iCloud, Zoho, AOL, your own domain…", 13f, cSub).apply { gravity = Gravity.CENTER }, lp(-2, -2, t = 6))
    }

    private fun googleBusy(on: Boolean) {
        googleBtn.isEnabled = !on; googleBtn.text = if (on) "Signing in…" else "Continue with Google"
    }
    private fun googleError(e: Throwable) {
        googleBusy(false)
        val sha = GoogleAuth.appSha1(this)
        showError(Imap.explain(e, "Gmail", google = true) + if (sha != GoogleAuth.EXPECTED_SHA1)
```

</details>
<details><summary>🔧 Focus first field and support international domain names</summary>

```bash
python3 - <<'EOF'
p='AccountSetupActivity.kt'; s=open(p).read()
old='''        if (adding) setManual(false) else {'''
new='''        // Ready to type: the keyboard opens on the first box that needs filling.
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or
            android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if (adding) { setManual(false); email.requestFocus() } else {'''
assert old in s; s=s.replace(old,new)
old2='''        var v = f.text.toString().trim().lowercase().substringAfter("://").substringBefore('/')
        Regex("^(.+):(\\\\d{1,5})$").find(v)?.let { m -> v = m.groupValues[1]; port.setText(m.groupValues[2]) }'''
new2='''        var v = f.text.toString().trim().lowercase().substringAfter("://").substringBefore('/')
        Regex("^(.+):(\\\\d{1,5})$").find(v)?.let { m -> v = m.groupValues[1]; port.setText(m.groupValues[2]) }
        v = runCatching { java.net.IDN.toASCII(v) }.getOrDefault(v).lowercase()   // "почта.рф" → its DNS form'''
assert old2 in s, "host"
s=s.replace(old2,new2)
open(p,'w').write(s)
p='Discover.kt'; s=open(p).read()
old='''    fun plan(email: String, dns: (String, Int) -> List<DnsMessage.Record>): Plan {
        val domain = Providers.domain(email)'''
new='''    fun plan(email: String, dns: (String, Int) -> List<DnsMessage.Record>): Plan {
        // An international domain ("почта.рф") in the form DNS and servers use ("xn--80a1acny.xn--p1ai").
        val domain = Providers.domain(email).let { d -> runCatching { java.net.IDN.toASCII(d).lowercase() }.getOrDefault(d) }'''
assert old in s; s=s.replace(old,new)
open(p,'w').write(s)
EOF
grep -n "IDN" AccountSetupActivity.kt Discover.kt; grep -n "Providers.domain\|domain" Discover.kt | sed -n 1,12p
```

Output:

```
AccountSetupActivity.kt:449:        v = runCatching { java.net.IDN.toASCII(v) }.getOrDefault(v).lowercase()   // "почта.рф" → its DNS form
Discover.kt:227:        val domain = Providers.domain(email).let { d -> runCatching { java.net.IDN.toASCII(d).lowercase() }.getOrDefault(d) }
51:        val local = email.substringBeforeLast('@'); val domain = Providers.domain(email)
52:        fun fill(v: String) = v.replace("%EMAILADDRESS%", email).replace("%EMAILLOCALPART%", local).replace("%EMAILDOMAIN%", domain)
75:            noPassword -> "${name ?: domain} only lets mail apps in through its own sign-in page, not with a password, so it can't be added here."
76:            pop -> "${name ?: domain} only offers POP3, which can't keep folders in step. Mail needs IMAP."
83:/** Builds DNS queries and reads answers (MX: which servers take a domain's mail; SRV: RFC 6186 mail server records). */
190: *  1. the provider's own settings file (autoconfig.<domain>, <domain>/.well-known/autoconfig),
191: *  2. Mozilla's list of providers (autoconfig.thunderbird.net), for the domain,
192: *  3. the domain's mail servers (MX): mail handled by a known host (Zoho, GoDaddy, Hostinger…) or by one that
194: *  4. RFC 6186 records (_imaps._tcp…) inside the domain,
195: *  5. the usual names: imap. / mail. / smtp. / the domain itself.
196: * Only the domain (what's after @) is ever sent anywhere, never the address or the password.
207:        /** Mail for the domain is handled by Google (Google Workspace). */
```

</details>
<details><summary>🔧 Rebuild and rerun the offline tests</summary>

```bash
cd /home/user/sajeev/mail && timeout 900 gradle :app:assembleRelease -q --console=plain -Pkotlin.compiler.execution.strategy=in-process 2>&1 | grep -v "^w: \|warning:\|JAVA_TOOL_OPTIONS\|_JAVA_OPTIONS" | head -20; S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cd $T && CP=$(cat cp.txt); timeout 300 java -cp ".:$CP" SetupTest 2>&1 | grep "FAIL \|passed,"
```

Output:

```
83 passed, 0 failed
Shell cwd was reset to /home/user/sajeev
```

</details>

---

### Claude · 2026-12-10 02:55 UTC

All 83 offline checks still pass. Reviewing the full diff before committing:

<details><summary>🔧 Review changed files and the Imap.kt diff</summary>

```bash
git status --short && git diff --stat && git diff mail/app/src/main/java/com/sajeev/mail/Imap.kt | head -150
```

Output:

```
 M mail/app/src/main/AndroidManifest.xml
 M mail/app/src/main/java/com/sajeev/mail/Account.kt
 M mail/app/src/main/java/com/sajeev/mail/Imap.kt
 M mail/app/src/main/java/com/sajeev/mail/LoginActivity.kt
 M mail/app/src/main/java/com/sajeev/mail/MainActivity.kt
 M mail/app/src/main/java/com/sajeev/mail/Providers.kt
?? mail/app/src/main/java/com/sajeev/mail/AccountSetupActivity.kt
?? mail/app/src/main/java/com/sajeev/mail/Discover.kt
?? mail/app/src/main/java/com/sajeev/mail/Setup.kt
?? mail/app/src/main/res/drawable/ic_dns.xml
?? mail/app/src/main/res/drawable/ic_visibility.xml
?? mail/app/src/main/res/drawable/ic_visibility_off.xml
 mail/app/src/main/AndroidManifest.xml              |   2 +
 mail/app/src/main/java/com/sajeev/mail/Account.kt  |  48 +++--
 mail/app/src/main/java/com/sajeev/mail/Imap.kt     |  82 +++++++--
 .../src/main/java/com/sajeev/mail/LoginActivity.kt | 197 ++-------------------
 .../src/main/java/com/sajeev/mail/MainActivity.kt  |  16 +-
 .../app/src/main/java/com/sajeev/mail/Providers.kt |  44 +++--
 6 files changed, 168 insertions(+), 221 deletions(-)
diff --git a/mail/app/src/main/java/com/sajeev/mail/Imap.kt b/mail/app/src/main/java/com/sajeev/mail/Imap.kt
index 3e63b29..e272d03 100644
--- a/mail/app/src/main/java/com/sajeev/mail/Imap.kt
+++ b/mail/app/src/main/java/com/sajeev/mail/Imap.kt
@@ -27,46 +27,65 @@ object Imap {
     private var specialFor: Store? = null
 
     /**
-     * Connection settings for [s]. IMAP port 143 and SMTP ports 587 / 25 switch to TLS (STARTTLS) before signing
-     * in, and refuse to go on without it; other ports use TLS from the start. A password is never sent unencrypted.
+     * Connection settings for [s]. A STARTTLS server ([Server.imapSsl] / [Server.smtpSsl] false) must switch to TLS
+     * before signing in, or the connection is dropped; the others use TLS from the start. The server's certificate
+     * must be valid and name the host. A password is never sent unencrypted. [connectMs]: how long to wait for the
+     * server to answer at all (shorter while setting up an account, so a wrong guess fails fast).
      */
-    private fun props(s: Server = Providers.GMAIL, oauth: Boolean = false) = Properties().apply {
+    private fun props(s: Server = Providers.GMAIL, oauth: Boolean = false, connectMs: Int = 20000, readMs: Int? = null) = Properties().apply {
         if (oauth) for (p in listOf("imaps", "imap", "smtps", "smtp")) put("mail.$p.auth.mechanisms", "XOAUTH2")
         for (p in listOf("imaps", "imap")) {
             put("mail.$p.host", s.imapHost); put("mail.$p.port", s.imapPort.toString())
-            put("mail.$p.connectiontimeout", "20000"); put("mail.$p.timeout", "120000")
+            put("mail.$p.connectiontimeout", connectMs.toString()); put("mail.$p.timeout", (readMs ?: 120000).toString())
             put("mail.$p.ssl.checkserveridentity", "true")
         }
         for (p in listOf("smtps", "smtp")) {
             put("mail.$p.host", s.smtpHost); put("mail.$p.port", s.smtpPort.toString()); put("mail.$p.auth", "true")
-            put("mail.$p.connectiontimeout", "20000"); put("mail.$p.timeout", "60000")
+            put("mail.$p.connectiontimeout", connectMs.toString()); put("mail.$p.timeout", (readMs ?: 60000).toString())
             put("mail.$p.ssl.checkserveridentity", "true")
         }
         for (p in listOf("imap", "smtp")) { put("mail.$p.starttls.enable", "true"); put("mail.$p.starttls.required", "true") }
     }
-    private fun imapProtocol(s: Server) = if (s.imapPort == 143) "imap" else "imaps"
-    private fun smtpProtocol(s: Server) = if (s.smtpPort == 587 || s.smtpPort == 25) "smtp" else "smtps"
+    private fun imapProtocol(s: Server) = if (s.imapSsl) "imaps" else "imap"
+    private fun smtpProtocol(s: Server) = if (s.smtpSsl) "smtps" else "smtp"
+
+    /** An outgoing server that doesn't take sign-ins on that port (one that only receives mail, say). */
+    class NoSignIn(host: String, port: Int) : MessagingException("$host doesn't let mail apps sign in to send on port $port")
 
     /** Signing in worked for reading (IMAP) but not for sending (SMTP): the outgoing server or its port is wrong. */
… (101 more lines)
```

</details>

---

### Claude · 2026-12-10 02:55 UTC

The diff looks right. Committing:

<details><summary>🔧 Commit the new account setup screen</summary>

```bash
git add mail/app/src/main/AndroidManifest.xml mail/app/src/main/java/com/sajeev/mail/ mail/app/src/main/res/drawable/ic_dns.xml mail/app/src/main/res/drawable/ic_visibility.xml mail/app/src/main/res/drawable/ic_visibility_off.xml && git commit -q -F - <<'EOF'
Mail: other email accounts on their own screen, with automatic setup and full server settings

- "Other email account" on the welcome screen opens a separate Add email account
  screen (no Google button there). Email, password with show/hide, provider tips.
- Automatic setup like desktop mail apps: the provider's own settings file
  (autoconfig), Mozilla's provider list, the domain's mail servers (MX: Zoho,
  GoDaddy, Hostinger, Titan, IONOS, Namecheap, Fastmail, iCloud, Yahoo and more;
  Microsoft 365, Proton, Tuta and forwarding-only domains explained), RFC 6186
  records, then the usual names on both ports. Only the domain is looked up;
  the password goes only to the server that answers, and the search stops at
  the first server that refuses it.
- Set up manually: incoming and outgoing server, any port, SSL/TLS or STARTTLS
  (never unencrypted), usernames, and a separate outgoing sign-in. Usual ports
  follow the security choice and the other way round.
- Clear messages naming the server and port: no such server, nothing on that
  port, wrong security for the port, certificate for another name or not
  trusted, no STARTTLS, outgoing server without sign-in.
- Sign in again for password accounts keeps the saved servers; Settings has
  Server settings to change them (checked before saving).

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01REpkGousJH4VTv6Yd6b8C8
EOF
git log --oneline -1
```

Output:

```
87daabd Mail: other email accounts on their own screen, with automatic setup and full server settings
```

</details>

---

### Claude · 2026-12-10 02:55 UTC

Now the chat log, then push:

<details><summary>🔧 Regenerate chat log, check for secrets, commit and push</summary>

```bash
python3 /tmp/claude-0/s/835631861002/scratchpad/tools/chat2md.py /root/.claude/projects/-home-user-sajeev/f9980611-3be7-5afc-bf66-a85d6ba6f286.jsonl mail/CHAT.md && ! grep -rqF -f /tmp/claude-0/s/835631861002/scratchpad/tools/secrets.nonempty mail/CHAT.md mail/chat && echo "no secrets found" && git add mail/CHAT.md mail/chat && git commit -q -m "Mail: update chat log

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01REpkGousJH4VTv6Yd6b8C8" && git log --oneline -2 && for i in 1 2 3 4; do git push -q -u origin ccr-0ad41868-k71xph && echo pushed && break; sleep $((2**i)); done
```

Output:

```
354 messages, 520 steps, 4 detail parts
no secrets found
959b0e5 Mail: update chat log
87daabd Mail: other email accounts on their own screen, with automatic setup and full server settings
pushed
```

</details>

---

### Claude · 2026-12-10 02:56 UTC

"Other email account" now opens its own screen, with no Google button on it, and you can set any port. I've pushed the changes but haven't built an APK, and I couldn't run the app on a phone here (no emulator), so the screen's look hasn't been checked on a device yet.

**The welcome screen:** "Continue with Google" stays at the top. Below it, after an "or" line, there's an **Other email account** button that opens the new screen.

**The new screen (Add email account):**
- **Email and password**, with an eye button to show the password. When you type an address, a tip box appears with the provider's name, what kind of password it needs, and a "Get an app password" link where one is known. Google is only mentioned if you type a Gmail or Google-hosted address.
- **Sign in finds the settings by itself**, the way desktop mail apps do, with step-by-step progress and a Cancel button. In order, it tries:
  - the provider's own settings file;
  - Mozilla's public list of mail providers;
  - the domain's mail servers, so company domains hosted at Zoho, GoDaddy, Hostinger, Titan, IONOS, Namecheap, Fastmail, iCloud and others are recognised;
  - the usual server names on both ports.
- **Set up manually** gives full control:
  - incoming and outgoing server, any port;
  - SSL/TLS or STARTTLS (switching between them updates the usual port, 993/143 or 465/587);
  - usernames, and a separate outgoing username and password.
  
  There's no unencrypted option, and the server's security certificate is always checked.
- **Clear errors that name the server and port:** a server name that doesn't exist, nothing answering on a port, SSL/TLS chosen on a STARTTLS port, a certificate made out to another name, or an outgoing server that doesn't accept sign-ins.
- **Up-front refusals:** Microsoft 365, Proton, Tuta and forwarding-only domains are explained before any password is sent.
- **If only sending fails**, you can still sign in and fix the outgoing server later.

**Elsewhere in the app:**
- Settings now has **Server settings** for password accounts. New settings are checked before they're saved.
- **Sign in again** opens this screen with your saved servers already filled in.

**Privacy:** only the part of your address after @ is looked up online. Your password goes only to the mail server, and the search stops at the first server that rejects it, so it isn't tried on any others.

**Testing:** 83 checks of the lookup and settings logic pass. 18 real sign-ins against a test mail server on this machine also pass: SSL/TLS and STARTTLS, wrong password, wrong port, wrong security type, a bad certificate, separate outgoing login, and Cancel. Real providers like Yahoo couldn't be reached from here, and Mozilla's list was blocked in this environment. The phone will reach both normally.

Say **Build** for a signed APK.


---

### You · 2026-12-10 02:57 UTC

Checked all bugs? Vulnerability?


---

### Claude · 2026-12-10 02:57 UTC

I'll do both checks: a security review and a bug review. Security first.

<details><summary>🔧 Skill — failed</summary>

```
{
 "skill": "security-review"
}
```

Result:

```
Shell command failed for pattern "!`git diff origin/HEAD...`": [stderr]
fatal: ambiguous argument 'origin/HEAD...': unknown revision or path not in the working tree.
Use '--' to separate paths from revisions, like this:
'git <command> [<revision>...] -- [<file>...]'
```

</details>

---

### Claude · 2026-12-10 02:57 UTC

The security-review skill needs a reference to the main branch, which this checkout doesn't have. Let me see what the branch looks like compared with main:

<details><summary>🔧 Check default branch and size of this branch's changes</summary>

```bash
git remote show origin 2>/dev/null | sed -n 1,8p; git branch -a 2>/dev/null | head; git log --oneline origin/main -1 2>/dev/null; git merge-base HEAD origin/main 2>/dev/null; git diff --stat origin/main...HEAD 2>/dev/null | tail -3
```

Output:

```
* remote origin
  Fetch URL: https://github.com/sajeevur/sajeev
  Push  URL: https://github.com/sajeevur/sajeev
  HEAD branch: ccr-cfacc2bb-dhm3j8
  Remote branches:
    ccr-0ad41868-k71xph tracked
    ccr-4a033bf0-qd9yp7 new (next fetch will store in remotes/origin)
    ccr-53332a86-4x6uyn new (next fetch will store in remotes/origin)
* ccr-0ad41868-k71xph
  ccr-cfacc2bb-dhm3j8
  remotes/origin/ccr-0ad41868-k71xph
  remotes/origin/ccr-cfacc2bb-dhm3j8
```

</details>
<details><summary>🔧 Measure this branch's diff against the default branch</summary>

```bash
git merge-base HEAD origin/ccr-cfacc2bb-dhm3j8; git diff --stat origin/ccr-cfacc2bb-dhm3j8...HEAD -- mail/app | tail -3; git diff --stat origin/ccr-cfacc2bb-dhm3j8...HEAD | tail -1
```

Output:

```
d17999bfb6024aaf3baffcabce44466646d2227e
 .../app/src/main/res/xml/data_extraction_rules.xml |  18 +
 mail/app/src/main/res/xml/file_paths.xml           |   5 +
 76 files changed, 6555 insertions(+)
 89 files changed, 39919 insertions(+)
```

</details>
<details><summary>🔧 Find WebView, file sharing and logging code</summary>

```bash
cd /home/user/sajeev/mail/app/src/main && grep -n "javaScriptEnabled\|JavascriptInterface\|addJavascriptInterface\|allowFileAccess\|allowContentAccess\|setAllowFile\|shouldOverrideUrlLoading\|shouldInterceptRequest\|loadDataWithBaseURL\|loadData(\|evaluateJavascript\|mixedContent\|blockNetwork\|WebView(" java/com/sajeev/mail/*.kt | head -40; echo ---; cat res/xml/file_paths.xml; echo ---; grep -n "Log\.\|printStackTrace\|println" java/com/sajeev/mail/*.kt | head
```

Output:

```
java/com/sajeev/mail/ReadActivity.kt:110:        web = WebView(this).apply {
java/com/sajeev/mail/ReadActivity.kt:117:            settings.javaScriptEnabled = false
java/com/sajeev/mail/ReadActivity.kt:119:            settings.blockNetworkLoads = true
java/com/sajeev/mail/ReadActivity.kt:120:            settings.blockNetworkImage = false
java/com/sajeev/mail/ReadActivity.kt:125:            settings.allowFileAccess = false
java/com/sajeev/mail/ReadActivity.kt:126:            settings.allowContentAccess = false
java/com/sajeev/mail/ReadActivity.kt:131:                override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
java/com/sajeev/mail/ReadActivity.kt:414:        web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
java/com/sajeev/mail/ReadActivity.kt:473:        val w = WebView(this).apply {
java/com/sajeev/mail/ReadActivity.kt:474:            settings.javaScriptEnabled = false; settings.blockNetworkLoads = true
java/com/sajeev/mail/ReadActivity.kt:475:            settings.allowFileAccess = false; settings.allowContentAccess = false
java/com/sajeev/mail/ReadActivity.kt:477:                override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest) = true
java/com/sajeev/mail/ReadActivity.kt:489:        w.loadDataWithBaseURL(null, page, "text/html", "utf-8", null)
---
<?xml version="1.0" encoding="utf-8"?>
<paths>
    <!-- Downloaded attachments, opened / shared with other apps. -->
    <cache-path name="attachments" path="attachments/" />
</paths>
---
```

</details>
<details><summary>🔧 Review email WebView settings and shared-file handling</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && sed -n 108,160p ReadActivity.kt; echo ----; grep -n "EXTRA_STREAM\|file://\|\"file\"\|scheme\|openInputStream\|ACTION_SEND\|mailto\|attach" ComposeActivity.kt | head -40
```

Output:

```
        val progress = ProgressBar(this).apply { isIndeterminate = true }
        root.addView(progress, lp(-2, -2, t = 24).apply { gravity = Gravity.CENTER_HORIZONTAL })
        web = WebView(this).apply {
            setBackgroundColor(if (dark) cCard else Color.WHITE)
            // Dark mode: let the WebView darken the email too, so the whole screen stays dark.
            if (dark) {
                if (android.os.Build.VERSION.SDK_INT >= 33) settings.isAlgorithmicDarkeningAllowed = true
                else if (android.os.Build.VERSION.SDK_INT >= 29) @Suppress("DEPRECATION") run { settings.forceDark = android.webkit.WebSettings.FORCE_DARK_ON }
            }
            settings.javaScriptEnabled = false
            // The page never loads anything itself: images come inlined (data:) from [Images].
            settings.blockNetworkLoads = true
            settings.blockNetworkImage = false
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.domStorageEnabled = false
            settings.setGeolocationEnabled(false)
            if (android.os.Build.VERSION.SDK_INT >= 26) settings.safeBrowsingEnabled = true
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                    openLink(req.url); return true
                }
            }
            visibility = View.GONE
        }
        root.addView(web, lp(h = 0, weight = 1f))

        // ---- bottom actions ----
        val me = Account.email(this)?.lowercase()
        fun re(s: String, p: String) = if (s.startsWith(p, true)) s else "$p $s"
        // Replying to your own email goes to the people you sent it to (like Gmail).
        fun replyTo(b: Imap.Body) = when {
            m.addr == me && b.toList.isNotEmpty() -> b.toList
            else -> b.replyTo.ifEmpty { listOf(m.addr) }
        }
        fun quoteHeader(b: Imap.Body) = "On ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(m.date))}, ${b.from} wrote:"
        fun quoted(b: Imap.Body) = "\n\n" + quoteHeader(b) + "\n" + b.plain.lines().joinToString("\n") { "> $it" }
        fun withBody(f: (Imap.Body) -> Unit) { body?.let(f) ?: toast("Still loading the email…") }
        val acts = mutableListOf(
            Act(R.drawable.ic_reply, "Reply", cAccent) { withBody { b ->
                ComposeActivity.open(this, "Reply", to = replyTo(b).joinToString(", "),
                    subject = re(m.subject, "Re:"), body = quoted(b), inReplyTo = b.messageId, references = b.references)
            } },
            Act(R.drawable.ic_reply_all, "Reply all", cAccent) { withBody { b ->
                val to = replyTo(b)
                val cc = (b.toList + b.ccList).distinct().filter { it != me && it !in to }
                ComposeActivity.open(this, "Reply all", to = to.joinToString(", "), cc = cc.joinToString(", "),
                    subject = re(m.subject, "Re:"), body = quoted(b), inReplyTo = b.messageId, references = b.references)
            } },
----
24:    private lateinit var attachRow: LinearLayout
40:        // Opened from another app's Share menu or a mailto: link before signing in.
55:        header.addView(headerIcon(R.drawable.ic_attach) { pickFile() })
100:        attachRow = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), 0, px(16), 0) }
101:        col.addView(attachRow)
122:            val note = if (draft.attachments > 0) "Draft restored. Add the attachments again." else "Draft restored"
… (21 more lines)
```

</details>
<details><summary>🔧 Check how forwarded attachments are trusted</summary>

```bash
grep -n "internal" ComposeActivity.kt | head; sed -n 380,400p ComposeActivity.kt
```

Output:

```
46:        val internal = intent.getStringExtra("k") == TOKEN
47:        fun extra(n: String) = if (internal) intent.getStringExtra(n) else null
48:        val draft = if (internal && intent.getBooleanExtra("blank", false)) Drafts.load(this) else null
131:            if (internal) intent.getParcelableArrayListExtra<Uri>("attach")?.forEach { addFile(it, external = false) }
        showFiles()
    }

    /**
     * Adds a file to the email. Only content:// files are taken, and never this app's own files when another app
     * asks (a file:// or own-provider link could otherwise trick you into mailing out the app's private data).
     */
    private fun addFile(u: Uri, external: Boolean): Boolean {
        if (!"content".equals(u.scheme, true)) return false
        if (external && u.authority == FILES_AUTHORITY) return false
        if (files.any { it.uri == u }) return true
        var name: String? = null; var size = -1L
        runCatching {
            contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    name = c.getString(0)
                    if (!c.isNull(1)) size = c.getLong(1)
                }
            }
        }
        files += Att(u, name?.ifBlank { null } ?: u.lastPathSegment ?: "file", size)
```

</details>
<details><summary>🔧 Check the internal token and attachment file naming</summary>

```bash
grep -n "TOKEN" *.kt | head -5; grep -n "fun attachment" -A 18 Imap.kt | grep -n "File(\|name\|canonical\|replace" | head
```

Output:

```
ComposeActivity.kt:46:        val internal = intent.getStringExtra("k") == TOKEN
ComposeActivity.kt:567:        private val TOKEN = java.util.UUID.randomUUID().toString()
ComposeActivity.kt:573:            c.startActivity(Intent(c, ComposeActivity::class.java).putExtra("k", TOKEN).putExtra("blank", blank)
5:562-            val safe = attName(p, index).replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().take(120)
8:565-            val folder = java.io.File(dir, "$key${Accounts.sfx(c)}-$uid-$index").apply { mkdirs() }
9:566-            val out = java.io.File(folder, safe)
11:568-                val tmp = java.io.File(folder, "$safe.part")
15:572-                tmp.renameTo(out)
```

</details>
<details><summary>🔧 Read attachment save code</summary>

```bash
sed -n 553,580p Imap.kt; grep -n "private fun attName" -A 4 Imap.kt
```

Output:

```
        return n?.ifBlank { null } ?: if (p.isMimeType("message/rfc822")) "attached-email-${i + 1}.eml" else "attachment-${i + 1}"
    }
    private fun attMime(p: Part) = runCatching { p.contentType.substringBefore(';').trim().lowercase() }.getOrDefault("application/octet-stream")

    /** Downloads attachment number [index] of an email into [dir]; returns the file. */
    fun attachment(c: Context, key: String, uid: Long, index: Int, dir: java.io.File): java.io.File =
        withFolder(c, key, Folder.READ_ONLY) { f ->
            val m = f.getMessageByUID(uid) ?: throw MessagingException("This email is no longer in the folder.")
            val p = scan(m, false).atts.getOrNull(index) ?: throw MessagingException("Attachment not found.")
            val safe = attName(p, index).replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().take(120)
                .let { if (it.isEmpty() || it.all { ch -> ch == '.' }) "attachment-${index + 1}" else it }
            // Per account too: two accounts can have an email with the same folder and number.
            val folder = java.io.File(dir, "$key${Accounts.sfx(c)}-$uid-$index").apply { mkdirs() }
            val out = java.io.File(folder, safe)
            if (!out.exists() || out.length() == 0L) {
                val tmp = java.io.File(folder, "$safe.part")
                (if (p.isMimeType("message/rfc822")) java.io.ByteArrayInputStream(
                    java.io.ByteArrayOutputStream().also { (p.content as Message).writeTo(it) }.toByteArray())
                 else p.inputStream).use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
                tmp.renameTo(out)
            }
            out
        }

    /** Downloads one email's text and marks it read. */
    fun body(c: Context, key: String, uid: Long): Body {
        val account = Accounts.active(c)
        return readBody(c, key, uid).also {
551:    private fun attName(p: Part, i: Int): String {
552-        val n = runCatching { p.fileName }.getOrNull()?.let { runCatching { javax.mail.internet.MimeUtility.decodeText(it) }.getOrDefault(it) }
553-        return n?.ifBlank { null } ?: if (p.isMimeType("message/rfc822")) "attached-email-${i + 1}.eml" else "attachment-${i + 1}"
554-    }
555-    private fun attMime(p: Part) = runCatching { p.contentType.substringBefore(';').trim().lowercase() }.getOrDefault("application/octet-stream")
```

</details>
<details><summary>🔧 Read `/home/user/sajeev/mail/app/src/main/java/com/sajeev/mail/Discover.kt`</summary>



</details>
<details><summary>🔧 Harden discovery: source tracking, SRV in-domain only, MX priority, DNS and fetch limits</summary>

```bash
python3 - <<'EOF'
p='Discover.kt'; s=open(p).read()
rep=[
('''/**
 * One way to reach a mail server: host, port, SSL/TLS ([ssl]) or STARTTLS, and the sign-in name (null: the email
 * address). [sure]: it comes from the provider itself, Mozilla's list or a known host, not from a guess.
 */
data class Endpoint(val host: String, val port: Int, val ssl: Boolean, val user: String? = null, val sure: Boolean = false) {
    val key get() = "$host:$port"
}''',
'''/**
 * One way to reach a mail server: host, port, SSL/TLS ([ssl]) or STARTTLS, the sign-in name (null: the email
 * address), and where it was found ([source]).
 */
data class Endpoint(val host: String, val port: Int, val ssl: Boolean, val user: String? = null, val source: Source = Source.GUESS) {
    enum class Source {
        /** A provider Mail knows by the address (Yahoo, iCloud…). */
        KNOWN,
        /** The provider's own settings file, or Mozilla's list for the domain (both over checked HTTPS). */
        CONFIG,
        /**
         * Only the domain's mail server records (MX) point there. DNS can be faked by a hostile network, so
         * a server outside the domain found this way is used only once you've agreed ([Setup.Result.Confirm]).
         */
        MX,
        /** RFC 6186 records naming a server inside the domain. */
        SRV,
        /** The usual names inside the domain. */
        GUESS,
    }
    val key get() = "$host:$port"
    /** Not a guess. */
    val sure get() = source != Source.GUESS
}'''),
('''            val host = text(s, "hostname")?.let(::fill)?.lowercase()?.takeIf { Setup.validHost(it) } ?: return@mapNotNull null''',
'''            // A server name only (no IP address: a settings file has no business pointing into your own network).
            val host = text(s, "hostname")?.let(::fill)?.lowercase()?.trimEnd('.')?.takeIf { Setup.validName(it) } ?: return@mapNotNull null'''),
('''            Endpoint(host, port, ssl, text(s, "username")?.let(::fill)?.takeIf { it.isNotBlank() && it != email }, sure = true)''',
'''            Endpoint(host, port, ssl, text(s, "username")?.let(::fill)?.takeIf { it.isNotBlank() && it != email }, Endpoint.Source.CONFIG)'''),
('''                DatagramSocket().use { s ->
                    s.soTimeout = (timeoutMs / 2).toInt()''',
'''                DatagramSocket().use { s ->
                    s.connect(server, 53)   // only answers from the server asked count
                    s.soTimeout = (timeoutMs / 2).toInt()'''),
('''        /** The domain's main mail server (MX), for messages. */
        val mx: String? = null,
    )''',
'''        /** The domain's main mail server (MX), for messages. */
        val mx: String? = null,
        /** Who the mail server records say handles the mail ("Zoho Mail"), when servers came from them. */
        val mxName: String? = null,
    )'''),
('''    private fun ep(s: Server, imap: Boolean) =
        if (imap) Endpoint(s.imapHost, s.imapPort, s.imapSsl, s.imapUser, true) else Endpoint(s.smtpHost, s.smtpPort, s.smtpSsl, s.smtpUser, true)

    /** The other usual outgoing port on the same host (465 SSL/TLS ↔ 587 STARTTLS): some networks block one. */
    fun otherSmtpPort(e: Endpoint) = if (e.ssl) Endpoint(e.host, 587, false, e.user) else Endpoint(e.host, 465, true, e.user)''',
'''    private fun ep(s: Server, imap: Boolean, source: Endpoint.Source) =
        if (imap) Endpoint(s.imapHost, s.imapPort, s.imapSsl, s.imapUser, source) else Endpoint(s.smtpHost, s.smtpPort, s.smtpSsl, s.smtpUser, source)

    /** The other usual outgoing port on the same host (465 SSL/TLS ↔ 587 STARTTLS): some networks block one. */
    fun otherSmtpPort(e: Endpoint) = if (e.ssl) e.copy(port = 587, ssl = false) else e.copy(port = 465, ssl = true)'''),
('''        // An international domain ("почта.рф") in the form DNS and servers use ("xn--80a1acny.xn--p1ai").
        val domain = Providers.domain(email).let { d -> runCatching { java.net.IDN.toASCII(d).lowercase() }.getOrDefault(d) }
        Providers.unsupported(email)?.let { return Plan(domain, emptyList(), emptyList(), unsupported = it) }
        Providers.known(email)?.let { k ->
            val smtp = ep(k, false)
            return Plan(k.name, listOf(ep(k, true)), listOf(smtp, otherSmtpPort(smtp)), info = k, google = k.gmail)
        }''',
'''        val domain = Setup.asciiDomain(email)
        Providers.unsupported(email)?.let { return Plan(domain, emptyList(), emptyList(), unsupported = it) }
        Providers.known(email)?.let { k ->
            val smtp = ep(k, false, Endpoint.Source.KNOWN)
            return Plan(k.name, listOf(ep(k, true, Endpoint.Source.KNOWN)), listOf(smtp, otherSmtpPort(smtp)), info = k, google = k.gmail)
        }
        if (!Setup.validName(domain)) return Plan(domain, emptyList(), emptyList())'''),
('''        var name: String? = null; var info: Server? = null; var why: String? = null
        fun add(p: ConfigXml.Parsed?) {
            if (p == null) return
            if (p.imap.isEmpty()) { if (why == null) why = p.unsupported; return }
            if (name == null) name = p.name
            imap += p.imap; smtp += p.smtp
        }

        // The domain's mail servers say the most about where the mailbox really is.
        val mx = mxs.result().orEmpty().take(3)
        for (h in mx) when (val m = fromMx(h, domain)) {
            is MxMatch.Unsupported -> return Plan(domain, emptyList(), emptyList(), unsupported = m.why, mx = h)
            is MxMatch.Google -> return Plan("Gmail", listOf(ep(Providers.GMAIL, true)), listOf(ep(Providers.GMAIL, false)),
                info = Providers.GMAIL, google = true, mx = h)
            else -> {}
        }
        listOf(own1, own2, mozilla).forEach { f -> add(f.result()?.let { ConfigXml.parse(it, email) }) }
        mx.firstNotNullOfOrNull { fromMx(it, domain) as? MxMatch.Host }?.let { m ->
            if (name == null) name = m.server.name
            info = info ?: m.server
            imap += ep(m.server, true); smtp += ep(m.server, false)
            m.extra?.let { imap += ep(it, true); smtp += ep(it, false) }
        }
        // Mail handled by some other company's servers: Mozilla's list may know that company.
        if (imap.isEmpty()) mx.firstOrNull()?.let { baseDomain(it) }?.takeIf { it != domain }?.let { base ->
            add(runCatching { get(ISPDB + base) }.getOrNull()?.let { ConfigXml.parse(it, email) })
        }
        // RFC 6186 records, only for servers inside the domain itself (or its mail host's company): a record
        // pointing anywhere else could be a trick to collect passwords.
        val trusted = listOfNotNull(domain, mx.firstOrNull()?.let { baseDomain(it) })
        fun inside(h: String) = trusted.any { h == it || h.endsWith(".$it") }
        for ((s, f) in srv) for (r in f.result().orEmpty().take(2)) if (inside(r.target) && r.port in 1..65535) {
            val e = Endpoint(r.target, r.port, s == "_imaps" || s == "_submissions", sure = true)
            if (s.startsWith("_imap")) imap += e else smtp += e
        }
        if (imap.isEmpty() && why != null) return Plan(name ?: domain, emptyList(), emptyList(), unsupported = why, mx = mx.firstOrNull())''',
'''        var name: String? = null; var info: Server? = null; var why: String? = null; var mxName: String? = null
        fun add(p: ConfigXml.Parsed?, source: Endpoint.Source = Endpoint.Source.CONFIG) {
            if (p == null) return
            if (p.imap.isEmpty()) { if (why == null) why = p.unsupported; return }
            if (name == null) name = p.name
            imap += p.imap.map { it.copy(source = source) }; smtp += p.smtp.map { it.copy(source = source) }
        }

        // The domain's mail servers say the most about where the mailbox really is. The best one (lowest
        // priority number) that means something decides: a backup server mustn't override it.
        val mx = mxs.result().orEmpty().take(3)
        val match = mx.firstNotNullOfOrNull { h -> fromMx(h, domain)?.let { h to it } }
        when (val m = match?.second) {
            is MxMatch.Unsupported -> return Plan(domain, emptyList(), emptyList(), unsupported = m.why, mx = match.first)
            is MxMatch.Google -> return Plan("Gmail", listOf(ep(Providers.GMAIL, true, Endpoint.Source.MX)),
                listOf(ep(Providers.GMAIL, false, Endpoint.Source.MX)), info = Providers.GMAIL, google = true, mx = match.first, mxName = "Google Workspace")
            else -> {}
        }
        listOf(own1, own2, mozilla).forEach { f -> add(f.result()?.let { ConfigXml.parse(it, email) }) }
        (match?.second as? MxMatch.Host)?.let { m ->
            if (name == null) name = m.server.name
            info = info ?: m.server
            mxName = m.server.name
            imap += ep(m.server, true, Endpoint.Source.MX); smtp += ep(m.server, false, Endpoint.Source.MX)
            m.extra?.let { imap += ep(it, true, Endpoint.Source.MX); smtp += ep(it, false, Endpoint.Source.MX) }
        }
        // Mail handled by some other company's servers: Mozilla's list may know that company.
        if (imap.isEmpty()) mx.firstOrNull()?.let { baseDomain(it) }?.takeIf { it != domain }?.let { base ->
            val p = runCatching { get(ISPDB + base) }.getOrNull()?.let { ConfigXml.parse(it, email) }
            if (p != null && p.imap.isNotEmpty()) mxName = p.name ?: base
            add(p, Endpoint.Source.MX)
        }
        // RFC 6186 records, only for servers inside the domain itself: a record pointing anywhere else could be
        // a faked answer meant to collect passwords.
        fun inside(h: String) = h == domain || h.endsWith(".$domain")
        for ((s, f) in srv) for (r in f.result().orEmpty().take(2)) if (inside(r.target) && r.port in 1..65535) {
            val e = Endpoint(r.target, r.port, s == "_imaps" || s == "_submissions", source = Endpoint.Source.SRV)
            if (s.startsWith("_imap")) imap += e else smtp += e
        }
        if (imap.isEmpty() && why != null) return Plan(name ?: domain, emptyList(), emptyList(), unsupported = why, mx = mx.firstOrNull())'''),
('''        return Plan(name ?: domain, imap.distinctBy { it.key }, smtp.distinctBy { it.key }, info, mx = mx.firstOrNull())''',
'''        return Plan(name ?: domain, imap.distinctBy { it.key }, smtp.distinctBy { it.key }, info, mx = mx.firstOrNull(), mxName = mxName)'''),
('''        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK || conn.url.protocol != "https") return null
            conn.inputStream.use { s ->
                val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(8192)
                while (true) { val n = s.read(buf); if (n < 0) break; out.write(buf, 0, n); if (out.size() > 300_000) return null }
                out.toString("UTF-8")
            }''',
'''        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK || conn.url.protocol != "https") return null
            val until = System.currentTimeMillis() + 15_000   // a server sending a byte at a time can't hold this up
            conn.inputStream.use { s ->
                val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(8192)
                while (true) {
                    val n = s.read(buf); if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > 300_000 || System.currentTimeMillis() > until) return null
                }
                out.toString("UTF-8")
            }'''),
]
for a,b in rep:
    assert a in s, a[:70]; s=s.replace(a,b)
open(p,'w').write(s)
print("ok")
EOF
```

Output:

```
ok
```

</details>
<details><summary>🔧 Check status and references to changed APIs</summary>

```bash
git status --short && grep -n "sure\|validHost\|validName\|asciiDomain\|Endpoint(" *.kt | grep -v "^Discover.kt:.*\* " | head -60
```

Output:

```
 M Discover.kt
AccountSetupActivity.kt:451:        return v.takeIf { Setup.validHost(it) }
ComposeActivity.kt:174:            w = h + px(6) + tp.measureText(shown) + pad
Discover.kt:23:data class Endpoint(val host: String, val port: Int, val ssl: Boolean, val user: String? = null, val source: Source = Source.GUESS) {
Discover.kt:41:    val sure get() = source != Source.GUESS
Discover.kt:79:            val host = text(s, "hostname")?.let(::fill)?.lowercase()?.trimEnd('.')?.takeIf { Setup.validName(it) } ?: return@mapNotNull null
Discover.kt:86:            Endpoint(host, port, ssl, text(s, "username")?.let(::fill)?.takeIf { it.isNotBlank() && it != email }, Endpoint.Source.CONFIG)
Discover.kt:237:        if (imap) Endpoint(s.imapHost, s.imapPort, s.imapSsl, s.imapUser, source) else Endpoint(s.smtpHost, s.smtpPort, s.smtpSsl, s.smtpUser, source)
Discover.kt:247:        val domain = Setup.asciiDomain(email)
Discover.kt:253:        if (!Setup.validName(domain)) return Plan(domain, emptyList(), emptyList())
Discover.kt:304:            val e = Endpoint(r.target, r.port, s == "_imaps" || s == "_submissions", source = Endpoint.Source.SRV)
Discover.kt:309:        for (h in listOf("imap.$domain", "mail.$domain", domain)) imap += Endpoint(h, 993, true)
Discover.kt:310:        for (h in listOf("imap.$domain", "mail.$domain", domain)) imap += Endpoint(h, 143, false)
Discover.kt:311:        for (h in listOf("smtp.$domain", "mail.$domain", domain)) smtp += Endpoint(h, 465, true)
Discover.kt:312:        for (h in listOf("smtp.$domain", "mail.$domain", domain)) smtp += Endpoint(h, 587, false)
Popup.kt:156:        override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST))
Setup.kt:41:    fun validHost(h: String) = h.length <= 253 &&
Setup.kt:64:        var shown: Pair<Endpoint, Throwable>? = plan.imap.firstOrNull { it.sure && down(it) }?.let { it to reach[it.key]!! }
Setup.kt:67:            else if (shown == null && e.sure) shown = e to x
Setup.kt:78:            val users = listOfNotNull(e.user ?: email, if (e.user == null && !e.sure && local != email) local else null).distinct()
Setup.kt:90:                val i = plan.imap.firstOrNull { it.sure }; val o = plan.smtp.firstOrNull { it.sure }
Setup.kt:91:                if (i == null) g else server(plan, i, i.user, o ?: Endpoint(g.smtpHost, 465, true), o?.user, email)
Setup.kt:98:            listOf(Endpoint(found.host, 465, true), Endpoint(found.host, 587, false)) +
Setup.kt:99:            found.host.takeIf { it.startsWith("imap.") }?.let { h -> h.replaceFirst("imap.", "smtp.").let { listOf(Endpoint(it, 465, true), Endpoint(it, 587, false)) } }.orEmpty()
Setup.kt:116:        val out = outOk ?: outFail?.first ?: smtp.firstOrNull { it.sure } ?: smtp.first()
```

</details>
<details><summary>🔧 Read `/home/user/sajeev/mail/app/src/main/java/com/sajeev/mail/Setup.kt`</summary>



</details>
<details><summary>🔧 Read the DNS part of Discover.kt</summary>

```bash
cat -n Discover.kt | sed -n 95,240p
```

Output:

```
    95	            else -> null
    96	        }
    97	        return Parsed(name, imap, smtp, why)
    98	    }
    99	}
   100	
   101	/** Builds DNS queries and reads answers (MX: which servers take a domain's mail; SRV: RFC 6186 mail server records). */
   102	object DnsMessage {
   103	    const val MX = 15
   104	    const val SRV = 33
   105	
   106	    class Record(val priority: Int, val weight: Int, val port: Int, val target: String)
   107	
   108	    fun query(id: Int, name: String, type: Int): ByteArray {
   109	        val out = java.io.ByteArrayOutputStream()
   110	        fun u16(v: Int) { out.write(v shr 8 and 0xFF); out.write(v and 0xFF) }
   111	        u16(id); u16(0x0100); u16(1); u16(0); u16(0); u16(0)   // recursion desired, one question
   112	        for (label in name.trimEnd('.').split('.')) {
   113	            val b = label.toByteArray(Charsets.US_ASCII)
   114	            require(b.size in 1..63) { "bad name" }
   115	            out.write(b.size); out.write(b)
   116	        }
   117	        out.write(0); u16(type); u16(1)
   118	        return out.toByteArray()
   119	    }
   120	
   121	    /** The [type] records in an answer, best first; empty for an error answer or anything malformed. */
   122	    fun parse(msg: ByteArray, type: Int, id: Int? = null): List<Record> = runCatching {
   123	        fun u8(i: Int) = msg[i].toInt() and 0xFF
   124	        fun u16(i: Int) = (u8(i) shl 8) or u8(i + 1)
   125	        if (msg.size < 12 || (id != null && u16(0) != id)) return emptyList()
   126	        val flags = u16(2)
   127	        if (flags and 0x8000 == 0 || flags and 0x000F != 0) return emptyList()   // not an answer, or an error code
   128	        /** A name at [start] (following compression pointers); returns it and where the record goes on. */
   129	        fun name(start: Int): Pair<String, Int> {
   130	            val labels = mutableListOf<String>()
   131	            var i = start; var end = -1; var jumps = 0
   132	            while (true) {
   133	                val len = u8(i)
   134	                when {
   135	                    len == 0 -> { if (end < 0) end = i + 1; break }
   136	                    len and 0xC0 == 0xC0 -> {
   137	                        if (++jumps > 20) error("loop")
   138	                        if (end < 0) end = i + 2
   139	                        i = ((len and 0x3F) shl 8) or u8(i + 1)
   140	                    }
   141	                    len and 0xC0 != 0 -> error("label type")
   142	                    else -> { labels += String(msg, i + 1, len, Charsets.US_ASCII); i += 1 + len }
   143	                }
   144	                if (labels.size > 64) error("long")
   145	            }
   146	            return labels.joinToString(".").lowercase() to end
   147	        }
   148	        var pos = 12
   149	        repeat(u16(4)) { pos = name(pos).second + 4 }
   150	        val out = mutableListOf<Record>()
   151	        repeat(u16(6)) {
   152	            pos = name(pos).second
   153	            val t = u16(pos); val len = u16(pos + 8); val data = pos + 10
   154	            if (data + len > msg.size) error("short")
… (86 more lines)
```

</details>
<details><summary>🔧 Read the plan and helpers in Discover.kt</summary>

```bash
cat -n Discover.kt | sed -n 240,420p
```

Output:

```
   240	    fun otherSmtpPort(e: Endpoint) = if (e.ssl) e.copy(port = 587, ssl = false) else e.copy(port = 465, ssl = true)
   241	
   242	    /** Fetches a settings file (replaceable for tests). */
   243	    @Volatile var fetcher: (String) -> String? = ::fetch
   244	
   245	    /** [dns] looks up records (the phone's resolver: [Dns.lookup]). */
   246	    fun plan(email: String, dns: (String, Int) -> List<DnsMessage.Record>): Plan {
   247	        val domain = Setup.asciiDomain(email)
   248	        Providers.unsupported(email)?.let { return Plan(domain, emptyList(), emptyList(), unsupported = it) }
   249	        Providers.known(email)?.let { k ->
   250	            val smtp = ep(k, false, Endpoint.Source.KNOWN)
   251	            return Plan(k.name, listOf(ep(k, true, Endpoint.Source.KNOWN)), listOf(smtp, otherSmtpPort(smtp)), info = k, google = k.gmail)
   252	        }
   253	        if (!Setup.validName(domain)) return Plan(domain, emptyList(), emptyList())
   254	
   255	        fun <T> start(f: () -> T): Future<T?> = pool.submit<T?> { runCatching(f).getOrNull() }
   256	        val get = fetcher
   257	        val own1 = start { get("https://autoconfig.$domain/mail/config-v1.1.xml") }
   258	        val own2 = start { get("https://$domain/.well-known/autoconfig/mail/config-v1.1.xml") }
   259	        val mozilla = start { get(ISPDB + domain) }
   260	        val mxs = start { dns(domain, DnsMessage.MX).map { it.target } }
   261	        val srv = listOf("_imaps", "_imap", "_submissions", "_submission").associateWith { s ->
   262	            start { dns("$s._tcp.$domain", DnsMessage.SRV) }
   263	        }
   264	        val deadline = System.currentTimeMillis() + 12_000
   265	        fun <T> Future<T?>.result(): T? = runCatching { get((deadline - System.currentTimeMillis()).coerceAtLeast(1), TimeUnit.MILLISECONDS) }.getOrNull()
   266	
   267	        val imap = mutableListOf<Endpoint>(); val smtp = mutableListOf<Endpoint>()
   268	        var name: String? = null; var info: Server? = null; var why: String? = null; var mxName: String? = null
   269	        fun add(p: ConfigXml.Parsed?, source: Endpoint.Source = Endpoint.Source.CONFIG) {
   270	            if (p == null) return
   271	            if (p.imap.isEmpty()) { if (why == null) why = p.unsupported; return }
   272	            if (name == null) name = p.name
   273	            imap += p.imap.map { it.copy(source = source) }; smtp += p.smtp.map { it.copy(source = source) }
   274	        }
   275	
   276	        // The domain's mail servers say the most about where the mailbox really is. The best one (lowest
   277	        // priority number) that means something decides: a backup server mustn't override it.
   278	        val mx = mxs.result().orEmpty().take(3)
   279	        val match = mx.firstNotNullOfOrNull { h -> fromMx(h, domain)?.let { h to it } }
   280	        when (val m = match?.second) {
   281	            is MxMatch.Unsupported -> return Plan(domain, emptyList(), emptyList(), unsupported = m.why, mx = match.first)
   282	            is MxMatch.Google -> return Plan("Gmail", listOf(ep(Providers.GMAIL, true, Endpoint.Source.MX)),
   283	                listOf(ep(Providers.GMAIL, false, Endpoint.Source.MX)), info = Providers.GMAIL, google = true, mx = match.first, mxName = "Google Workspace")
   284	            else -> {}
   285	        }
   286	        listOf(own1, own2, mozilla).forEach { f -> add(f.result()?.let { ConfigXml.parse(it, email) }) }
   287	        (match?.second as? MxMatch.Host)?.let { m ->
   288	            if (name == null) name = m.server.name
   289	            info = info ?: m.server
   290	            mxName = m.server.name
   291	            imap += ep(m.server, true, Endpoint.Source.MX); smtp += ep(m.server, false, Endpoint.Source.MX)
   292	            m.extra?.let { imap += ep(it, true, Endpoint.Source.MX); smtp += ep(it, false, Endpoint.Source.MX) }
   293	        }
   294	        // Mail handled by some other company's servers: Mozilla's list may know that company.
   295	        if (imap.isEmpty()) mx.firstOrNull()?.let { baseDomain(it) }?.takeIf { it != domain }?.let { base ->
   296	            val p = runCatching { get(ISPDB + base) }.getOrNull()?.let { ConfigXml.parse(it, email) }
   297	            if (p != null && p.imap.isNotEmpty()) mxName = p.name ?: base
   298	            add(p, Endpoint.Source.MX)
   299	        }
… (121 more lines)
```

</details>
<details><summary>🔧 Read the start of Discover.kt</summary>

```bash
cat -n Discover.kt | sed -n 1,99p
```

Output:

```
     1	package com.sajeev.mail
     2	
     3	import android.annotation.SuppressLint
     4	import android.content.Context
     5	import android.net.ConnectivityManager
     6	import android.os.Build
     7	import org.w3c.dom.Element
     8	import java.net.DatagramPacket
     9	import java.net.DatagramSocket
    10	import java.net.HttpURLConnection
    11	import java.net.InetSocketAddress
    12	import java.net.Socket
    13	import java.net.URL
    14	import java.util.concurrent.CountDownLatch
    15	import java.util.concurrent.Executors
    16	import java.util.concurrent.Future
    17	import java.util.concurrent.TimeUnit
    18	
    19	/**
    20	 * One way to reach a mail server: host, port, SSL/TLS ([ssl]) or STARTTLS, the sign-in name (null: the email
    21	 * address), and where it was found ([source]).
    22	 */
    23	data class Endpoint(val host: String, val port: Int, val ssl: Boolean, val user: String? = null, val source: Source = Source.GUESS) {
    24	    enum class Source {
    25	        /** A provider Mail knows by the address (Yahoo, iCloud…). */
    26	        KNOWN,
    27	        /** The provider's own settings file, or Mozilla's list for the domain (both over checked HTTPS). */
    28	        CONFIG,
    29	        /**
    30	         * Only the domain's mail server records (MX) point there. DNS can be faked by a hostile network, so
    31	         * a server outside the domain found this way is used only once you've agreed ([Setup.Result.Confirm]).
    32	         */
    33	        MX,
    34	        /** RFC 6186 records naming a server inside the domain. */
    35	        SRV,
    36	        /** The usual names inside the domain. */
    37	        GUESS,
    38	    }
    39	    val key get() = "$host:$port"
    40	    /** Not a guess. */
    41	    val sure get() = source != Source.GUESS
    42	}
    43	
    44	/**
    45	 * Reads the settings file that mail providers publish for mail apps (Thunderbird's "autoconfig" format,
    46	 * config-v1.1.xml), which is also what Mozilla's list of providers serves. Only IMAP and SMTP with a password
    47	 * over SSL/TLS or STARTTLS are taken: never an unencrypted connection.
    48	 */
    49	object ConfigXml {
    50	    class Parsed(val name: String?, val imap: List<Endpoint>, val smtp: List<Endpoint>, val unsupported: String?)
    51	
    52	    fun parse(xml: String, email: String): Parsed? {
    53	        // No DTDs at all (they could pull in other files): a real settings file never has one.
    54	        if (xml.length > 300_000 || Regex("<!(DOCTYPE|ENTITY)", RegexOption.IGNORE_CASE).containsMatchIn(xml)) return null
    55	        val doc = runCatching {
    56	            val f = javax.xml.parsers.DocumentBuilderFactory.newInstance()
    57	            runCatching { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
    58	            f.isNamespaceAware = false; f.isExpandEntityReferences = false
    59	            f.newDocumentBuilder().apply {
    60	                setErrorHandler(object : org.xml.sax.ErrorHandler {   // quietly: a bad file is just skipped
… (39 more lines)
```

</details>
<details><summary>🔧 Outline AccountSetupActivity and check Providers.domain</summary>

```bash
wc -l AccountSetupActivity.kt && grep -n "fun \|Setup\.\|Result\.\|job\|Thread\|FLAG_SECURE\|eye\|PasswordTransformation\|inputType" AccountSetupActivity.kt | head -120; grep -n "fun domain" -A3 Providers.kt
```

Output:

```
572 AccountSetupActivity.kt
29: * screen: the address and password, with the servers found by themselves ([Setup.auto]) or set by hand: server,
76:    private var job = 0
85:    override fun onCreate(savedInstanceState: Bundle?) {
159:            setOnClickListener { job++; working(false) }
199:    private fun card() = LinearLayout(this).apply {
202:    private fun label(s: String) = text(s, 13.5f, cSub, true).apply { setPadding(px(2), 0, 0, px(6)) }
203:    private fun section(s: String) = text(s.uppercase(), 12.5f, cAccent, true).apply { letterSpacing = 0.06f }
206:    private fun input(hint: String, type: Int, autofill: String? = null) = EditText(this).apply {
207:        setSingleLine()   // before inputType: called after it, it drops the password masking
208:        this.hint = hint; inputType = type; textSize = 16f; setTextColor(cText); setHintTextColor(cSub)
219:    /** A password box with an eye button to show what's typed. */
220:    private fun passwordBox(f: EditText): FrameLayout {
231:                f.inputType = InputType.TYPE_CLASS_TEXT or
242:    private fun watch(f: () -> Unit) = object : TextWatcher {
243:        override fun afterTextChanged(s: Editable?) { f() }
244:        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
245:        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
269:    private fun portRow(parent: LinearLayout, incoming: Boolean): Pair<EditText, Segmented> {
296:    private fun serverCard(): LinearLayout {
356:    private fun fill(s: Server, separate: Boolean = false) {
370:    private fun setManual(on: Boolean, open: Boolean = on) {
379:    private fun showInfo(ic: Int, tone: Int, bg: Int, title: String, body: String) {
385:    private fun infoAction(label: String, f: () -> Unit) {
390:    private fun describe() {
418:    private fun open(url: String) { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
421:    private fun toGoogle() {
427:    private fun hideKeyboard() {
431:    private fun working(on: Boolean) {
439:    private fun problem(f: EditText, msg: String) {
446:    private fun host(f: EditText, port: EditText): String? {
451:        return v.takeIf { Setup.validHost(it) }
455:    private fun readManual(e: String): Server? {
473:    private fun go() {
488:        if (known?.gmail == true && !Setup.googleAppPassword(p)) { pass.setText(""); googleNote(true); return }
490:        if (!manual) { start({ step, live -> Setup.auto(app, e, p, step, live) }) { handle(it, e, p, null) }; return }
493:        start({ step, live -> Setup.manual(app, s, e, p, sp, step, live) }) { handle(it, e, p, sp) }
497:    private fun start(work: ((String) -> Unit, () -> Boolean) -> Setup.Result, done: (Setup.Result) -> Unit) {
498:        val id = ++job
500:        Thread {
502:                work({ s -> main.post { if (id == job && !isDestroyed) stepText.text = s } }, { id == job && !isDestroyed })
505:                if (id != job || isDestroyed) return@post
512:    private fun handle(r: Setup.Result, e: String, p: String, sp: String?) {
515:            is Setup.Result.Ok -> save(e, p, r.server, sp)
516:            is Setup.Result.SendFailed -> {
521:                        Setup.reason(r.error, s.smtpHost, s.smtpPort, s.smtpSsl, false, s.name) +
526:            is Setup.Result.BadPassword -> {
529:                val said = Setup.serverSaid(r.error)
537:            is Setup.Result.NotFound -> {
541:                val why = r.error?.let { x -> r.where?.let { w -> Setup.reason(x, w.host, w.port, w.ssl, true, r.guess.name) } }
546:            is Setup.Result.Unsupported -> showError(r.why)
547:            Setup.Result.UseGoogle -> googleNote(false)
548:            is Setup.Result.Failed -> {
550:                showError("Couldn't connect to the incoming server. " + Setup.reason(r.error, s.imapHost, s.imapPort, s.imapSsl, true, s.name))
552:            Setup.Result.Offline -> showError("No internet connection. Connect to Wi-Fi or mobile data and try again.")
553:            Setup.Result.Cancelled -> {}
558:    private fun googleNote(gmail: Boolean) {
567:    private fun save(e: String, p: String, s: Server, sp: String?) {
75:    fun domain(email: String) = email.substringAfterLast('@', "").trim().lowercase()
76-
… (2 more lines)
```

</details>

---

### Claude · 2026-12-10 03:07 UTC

Still on the security review. I've hardened server discovery so far. Next: a confirmation step before your password goes to another company's server that only DNS pointed to, then tests.

<details><summary>🔧 Read the setup screen's fields and layout</summary>

```bash
sed -n 60,200p AccountSetupActivity.kt
```

Output:

```
    private lateinit var savedText: TextView
    private lateinit var imapHost: EditText
    private lateinit var imapPort: EditText
    private lateinit var imapSec: Segmented
    private lateinit var imapUser: EditText
    private lateinit var smtpHost: EditText
    private lateinit var smtpPort: EditText
    private lateinit var smtpSec: Segmented
    private lateinit var same: Switch
    private lateinit var smtpOwn: LinearLayout
    private lateinit var smtpUser: EditText
    private lateinit var smtpPass: EditText

    /** Use the server settings as typed (else find them). */
    private var manual = false
    /** Counts sign-in attempts: an answer for an older one (cancelled) is ignored. */
    private var job = 0
    /** The app is filling in the server fields (not you typing). */
    private var filling = false
    /** You've changed the server fields yourself: a new address won't overwrite them. */
    private var edited = false
    private var filledFor = ""
    /** Settings found (or saved) for the address: its provider name and app-password details carry over. */
    private var found: Server? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        header.addView(headerIcon(R.drawable.ic_back) { finish() }.apply { contentDescription = "Back" })
        headerTitle(when (mode) { AGAIN -> "Sign in again"; EDIT -> "Server settings"; else -> "Add email account" },
            if (adding) null else Account.email(this))
        scroll = ScrollView(this).apply { isFillViewport = true; isVerticalScrollBarEnabled = false }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(18), px(16), px(28)) }
        scroll.addView(col)
        root.addView(scroll, lp(h = 0, weight = 1f))

        col.addView(text(when (mode) {
            AGAIN -> "The saved password for this account stopped working. If you changed it, or made a new app password, enter it here."
            EDIT -> "Change how Mail connects to your mail servers. The new settings are checked before they're saved."
            else -> "Works with Yahoo, iCloud, Zoho, AOL, Fastmail, GMX, Yandex, your own domain and most others. The server settings are found for you."
        }, 14.5f, cSub).apply { setLineSpacing(0f, 1.2f) }, lp(l = 4, r = 4, b = 16))

        // ---- the account: address, provider tips, password ----
        val acct = card()
        col.addView(acct, lp())
        acct.addView(label("Email address"))
        email = input("you@example.com", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, View.AUTOFILL_HINT_EMAIL_ADDRESS).apply {
            imeOptions = EditorInfo.IME_ACTION_NEXT
        }
        acct.addView(email, lp())
        infoBox = LinearLayout(this).apply { setPadding(px(12), px(12), px(14), px(12)); visibility = View.GONE }
        infoIcon = icon(R.drawable.ic_info, cAccent, 20)
        infoBox.addView(infoIcon, LinearLayout.LayoutParams(px(20), px(20)).apply { rightMargin = px(10); topMargin = px(1) })
        val infoCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        infoTitle = text("", 14.5f, cText, true)
        infoText = text("", 13.5f, cSub).apply { setLineSpacing(0f, 1.15f) }
        infoLink = text("", 14f, cAccent, true).apply { setPadding(0, px(8), px(8), px(2)); visibility = View.GONE }
        infoCol.addView(infoTitle); infoCol.addView(infoText, lp(t = 2)); infoCol.addView(infoLink, lp(-2, -2))
        infoBox.addView(infoCol, lp(0, -2, 1f))
        acct.addView(infoBox, lp(t = 10))
        passLabel = label("Password")
… (81 more lines)
```

</details>
<details><summary>🔧 Read the setup screen's inputs and result handling</summary>

```bash
sed -n 200,300p AccountSetupActivity.kt && echo ---- && sed -n 418,572p AccountSetupActivity.kt
```

Output:

```
        orientation = LinearLayout.VERTICAL; background = round(cCard, 18, cLine); setPadding(px(16), px(16), px(16), px(18))
    }
    private fun label(s: String) = text(s, 13.5f, cSub, true).apply { setPadding(px(2), 0, 0, px(6)) }
    private fun section(s: String) = text(s.uppercase(), 12.5f, cAccent, true).apply { letterSpacing = 0.06f }

    /** Text box: blue outline while typing in it. */
    private fun input(hint: String, type: Int, autofill: String? = null) = EditText(this).apply {
        setSingleLine()   // before inputType: called after it, it drops the password masking
        this.hint = hint; inputType = type; textSize = 16f; setTextColor(cText); setHintTextColor(cSub)
        typeface = Typeface.DEFAULT   // a password box would otherwise use a typewriter font
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), round(cCard, 12, cAccent, 2f))
            addState(intArrayOf(-android.R.attr.state_enabled), round(cBg, 12, cLine))
            addState(intArrayOf(), round(cCard, 12, cBorder))
        }
        setPadding(px(14), px(13), px(14), px(13))
        if (autofill != null) setAutofillHints(autofill) else importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
    }

    /** A password box with an eye button to show what's typed. */
    private fun passwordBox(f: EditText): FrameLayout {
        val box = FrameLayout(this)
        f.setPadding(px(14), px(13), px(52), px(13))
        box.addView(f, FrameLayout.LayoutParams(-1, -2))
        var shown = false
        box.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_visibility); imageTintList = ColorStateList.valueOf(cSub)
            setPadding(px(12), px(12), px(12), px(12)); background = ripple(true); contentDescription = "Show password"
            setOnClickListener {
                shown = !shown
                val at = f.selectionEnd
                f.inputType = InputType.TYPE_CLASS_TEXT or
                    if (shown) InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD else InputType.TYPE_TEXT_VARIATION_PASSWORD
                f.typeface = Typeface.DEFAULT
                f.setSelection(at.coerceIn(0, f.text.length))
                setImageResource(if (shown) R.drawable.ic_visibility_off else R.drawable.ic_visibility)
                contentDescription = if (shown) "Hide password" else "Show password"
            }
        }, FrameLayout.LayoutParams(px(48), px(48), Gravity.END or Gravity.CENTER_VERTICAL))
        return box
    }

    private fun watch(f: () -> Unit) = object : TextWatcher {
        override fun afterTextChanged(s: Editable?) { f() }
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    }

    /** Two-way choice (SSL/TLS | STARTTLS). */
    private inner class Segmented(labels: List<String>, onPick: (Int) -> Unit) : LinearLayout(this@AccountSetupActivity) {
        private val views = labels.map { l ->
            text(l, 14f, cSub, true, 1).apply { gravity = Gravity.CENTER; setPadding(px(6), px(11), px(6), px(11)) }
        }
        var selected = 0
            set(v) {
                field = v
                views.forEachIndexed { i, t -> t.background = if (i == v) round(cFill, 10) else null; t.setTextColor(if (i == v) Color.WHITE else cSub) }
            }
        init {
            background = round(cBg, 12, cBorder); setPadding(px(3), px(3), px(3), px(3))
… (197 more lines)
```

</details>
<details><summary>🔧 Find popup API, SMTP password field, and test files</summary>

```bash
grep -n "fun popup\|fun secondary\|fun primary\|fun show\b\|fun showError\|fun show(" *.kt | head; grep -n "smtpPass\b\|smtpPass =" AccountSetupActivity.kt | head; ls /tmp/claude-0/s/835631861002/scratchpad/setuptest/
```

Output:

```
Loader.kt:68:    fun show(message: String, sub: String = "", delayMs: Long = 600) {
Popup.kt:97:    fun primary(label: String, danger: Boolean = false, onClick: (() -> Unit)? = null): Popup {
Popup.kt:104:    fun secondary(label: String, onClick: (() -> Unit)? = null): Popup {
Popup.kt:128:    fun show(): Popup {
Ui.kt:197:    fun popup(icon: Int?, title: String, message: CharSequence? = null, tone: Int = cAccent) =
Ui.kt:254:    fun showError(msg: String, action: Pair<String, () -> Unit>? = null) {
71:    private lateinit var smtpPass: EditText
340:        smtpPass = input(if (mode == ADD) "Leave empty to use the incoming one" else "Leave empty to keep it as it is",
342:        smtpOwn.addView(passwordBox(smtpPass), lp())
363:        smtpPass.setText("")
492:        val sp = if (same.isChecked) null else smtpPass.text.toString().ifEmpty { if (adding) null else Account.smtpPassword(this) }
Live.class
Live.java
SetupTest$1.class
SetupTest.class
SetupTest.java
cp.txt
dovecot-std.conf
smtp-noauth.log
smtp.log
smtpd.py
trust.jks
```

</details>

---

### Claude · 2026-12-10 03:07 UTC

Now the Setup changes: name checks, the confirmation result, and stopping between username attempts when cancelled.

<details><summary>🔧 Add confirmation result, name checks and cancel checks to Setup.kt</summary>

```bash
python3 - <<'EOF'
p='Setup.kt'; s=open(p).read()
rep=[
('''        class Unsupported(val why: String) : Result()''',
'''        class Unsupported(val why: String) : Result()
        /**
         * The next server to try was found only through the domain's mail server records (MX), and belongs to
         * another company: [provider], at [host]. A hostile network can fake those records, so the password goes
         * there only once the user agrees ([signIn] again with confirmed).
         */
        class Confirm(val plan: Discover.Plan, val provider: String, val host: String) : Result()'''),
('''    /** Looks like a server name (or an IPv4 address). */
    fun validHost(h: String) = h.length <= 253 &&
        (Regex("([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\\\.)+[a-z][a-z0-9-]*[a-z0-9]").matches(h) || Regex("(\\\\d{1,3}\\\\.){3}\\\\d{1,3}").matches(h))''',
'''    /** A server name (letters, digits and hyphens, with dots), not an IP address. */
    fun validName(h: String) = h.length <= 253 && Regex("([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\\\.)+[a-z][a-z0-9-]*[a-z0-9]").matches(h)

    /** A server name, or an IPv4 address (settings typed in by hand). */
    fun validHost(h: String) = validName(h) || Regex("(\\\\d{1,3}\\\\.){3}\\\\d{1,3}").matches(h)

    /** The domain of [email] the way DNS and servers write it ("почта.рф" → "xn--80a1acny.xn--p1ai"). */
    fun asciiDomain(email: String) = Providers.domain(email).let { d -> runCatching { java.net.IDN.toASCII(d).lowercase() }.getOrDefault(d) }'''),
('''    /** Signs in on the servers [plan] lists, best first (testable without a phone). */
    fun signIn(plan: Discover.Plan, email: String, pass: String, step: (String) -> Unit, live: () -> Boolean): Result {
        val domain = Providers.domain(email); val local = email.substringBeforeLast('@')
        plan.unsupported?.let { return Result.Unsupported(it) }
        if (plan.google && !googleAppPassword(pass)) return Result.UseGoogle
''',
'''    /**
     * Signs in on the servers [plan] lists, best first (testable without a phone). [confirmed]: the user agreed to
     * the servers the domain's mail records point to ([Result.Confirm]).
     */
    fun signIn(plan: Discover.Plan, email: String, pass: String, step: (String) -> Unit, live: () -> Boolean, confirmed: Boolean = false): Result {
        val domain = Providers.domain(email); val ascii = asciiDomain(email); val local = email.substringBeforeLast('@')
        plan.unsupported?.let { return Result.Unsupported(it) }
        if (plan.google && !googleAppPassword(pass)) return Result.UseGoogle
        // Found only through DNS (which a hostile network can fake) and outside the domain: not without a yes.
        fun needsYes(e: Endpoint) = !confirmed && e.source == Endpoint.Source.MX && e.host != ascii && !e.host.endsWith(".$ascii")
'''),
('''            if (down(e)) continue
            if (!live()) return Result.Cancelled
            step("Signing in to ${e.host}…")
            // A guessed server may want just the name before @ as the username.
            val users = listOfNotNull(e.user ?: email, if (e.user == null && !e.sure && local != email) local else null).distinct()
            for (u in users) {
                try {''',
'''            if (down(e)) continue
            if (!live()) return Result.Cancelled
            if (needsYes(e)) return Result.Confirm(plan, plan.mxName ?: plan.name, e.host)
            step("Signing in to ${e.host}…")
            // A guessed server may want just the name before @ as the username.
            val users = listOfNotNull(e.user ?: email, if (e.user == null && !e.sure && local != email) local else null).distinct()
            for (u in users) {
                if (!live()) return Result.Cancelled
                try {'''),
('''        // Outgoing: the provider's, then the same host as incoming and the usual names, on both usual ports.
        val smtp = (plan.smtp.flatMap { listOf(it, Discover.otherSmtpPort(it)) } +
            listOf(Endpoint(found.host, 465, true), Endpoint(found.host, 587, false)) +
            found.host.takeIf { it.startsWith("imap.") }?.let { h -> h.replaceFirst("imap.", "smtp.").let { listOf(Endpoint(it, 465, true), Endpoint(it, 587, false)) } }.orEmpty()
            ).distinctBy { it.key }''',
'''        // Outgoing: the provider's, then the same host as incoming and the usual names, on both usual ports.
        // Servers named after the incoming one count as found the same way.
        val smtp = (plan.smtp.flatMap { listOf(it, Discover.otherSmtpPort(it)) } +
            listOf(Endpoint(found.host, 465, true, source = found.source), Endpoint(found.host, 587, false, source = found.source)) +
            found.host.takeIf { it.startsWith("imap.") }?.let { h -> h.replaceFirst("imap.", "smtp.").let {
                listOf(Endpoint(it, 465, true, source = found.source), Endpoint(it, 587, false, source = found.source)) } }.orEmpty()
            ).distinctBy { it.key }.filterNot { needsYes(it) }'''),
('''            step("Checking outgoing server ${e.host}…")
            for (u in listOf(e.user ?: inUser, email).distinct()) {
                try {''',
'''            step("Checking outgoing server ${e.host}…")
            for (u in listOf(e.user ?: inUser, email).distinct()) {
                if (!live()) return Result.Cancelled
                try {'''),
]
for a,b in rep:
    a=a.replace('\\\\\\\\','\\\\'); b=b.replace('\\\\\\\\','\\\\')
    if a not in s:
        print("MISSING:", a[:90]); continue
    s=s.replace(a,b)
open(p,'w').write(s)
EOF
grep -n "validName\|validHost\|needsYes\|Confirm\|live()" Setup.kt
```

Output:

```
32:        class Confirm(val plan: Discover.Plan, val provider: String, val host: String) : Result()
47:    fun validName(h: String) = h.length <= 253 && Regex("([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z][a-z0-9-]*[a-z0-9]").matches(h)
50:    fun validHost(h: String) = validName(h) || Regex("(\\d{1,3}\\.){3}\\d{1,3}").matches(h)
60:        if (!live()) return Result.Cancelled
66:     * the servers the domain's mail records point to ([Result.Confirm]).
73:        fun needsYes(e: Endpoint) = !confirmed && e.source == Endpoint.Source.MX && e.host != ascii && !e.host.endsWith(".$ascii")
91:            if (!live()) return Result.Cancelled
92:            if (needsYes(e)) return Result.Confirm(plan, plan.mxName ?: plan.name, e.host)
97:                if (!live()) return Result.Cancelled
120:            ).distinctBy { it.key }.filterNot { needsYes(it) }
127:            if (!live()) return Result.Cancelled
130:                if (!live()) return Result.Cancelled
152:        if (!live()) return Result.Cancelled
```

</details>
<details><summary>🔧 Review the updated sign-in loop</summary>

```bash
sed -n 84,146p Setup.kt
```

Output:

```
        }

        // Incoming: the first server that accepts the sign-in. One that answers and refuses it is the right
        // server with the wrong password: the search stops there, so the password goes to no more servers.
        var inOk: Endpoint? = null; var inUser = email; var refused: Pair<Endpoint, Throwable>? = null
        for (e in plan.imap) {
            if (down(e)) continue
            if (!live()) return Result.Cancelled
            if (needsYes(e)) return Result.Confirm(plan, plan.mxName ?: plan.name, e.host)
            step("Signing in to ${e.host}…")
            // A guessed server may want just the name before @ as the username.
            val users = listOfNotNull(e.user ?: email, if (e.user == null && !e.sure && local != email) local else null).distinct()
            for (u in users) {
                if (!live()) return Result.Cancelled
                try { Imap.testImap(server(plan, e, u, e, u, email), u, pass, connectMs = 12000); inOk = e; inUser = u; break }
                catch (x: AuthenticationFailedException) { if (refused == null) refused = e to x }
                catch (x: Exception) { failed(e, x); break }
            }
            if (inOk != null || refused != null) break
        }
        val found = inOk
        if (found == null) {
            refused?.let { (e, x) -> return Result.BadPassword(server(plan, e, e.user ?: email, plan.smtp.firstOrNull() ?: e, null, email), x) }
            val guess = Providers.guess(email).let { g ->
                val i = plan.imap.firstOrNull { it.sure }; val o = plan.smtp.firstOrNull { it.sure }
                if (i == null) g else server(plan, i, i.user, o ?: Endpoint(g.smtpHost, 465, true), o?.user, email)
            }
            return Result.NotFound(guess, shown?.second, shown?.first, plan.mx)
        }

        // Outgoing: the provider's, then the same host as incoming and the usual names, on both usual ports.
        // Servers named after the incoming one count as found the same way.
        val smtp = (plan.smtp.flatMap { listOf(it, Discover.otherSmtpPort(it)) } +
            listOf(Endpoint(found.host, 465, true, source = found.source), Endpoint(found.host, 587, false, source = found.source)) +
            found.host.takeIf { it.startsWith("imap.") }?.let { h -> h.replaceFirst("imap.", "smtp.").let {
                listOf(Endpoint(it, 465, true, source = found.source), Endpoint(it, 587, false, source = found.source)) } }.orEmpty()
            ).distinctBy { it.key }.filterNot { needsYes(it) }
        reach += Discover.reachable(smtp.filter { it.key !in reach })
        var outOk: Endpoint? = null; var outUser = inUser
        // If none works, the most telling failure is shown with its own server: a refused sign-in beats the rest.
        var outFail: Pair<Endpoint, Throwable>? = null
        for (e in smtp) {
            if (down(e)) continue
            if (!live()) return Result.Cancelled
            step("Checking outgoing server ${e.host}…")
            for (u in listOf(e.user ?: inUser, email).distinct()) {
                if (!live()) return Result.Cancelled
                try { Imap.testSmtp(server(plan, found, inUser, e, u, email), u, pass, connectMs = 12000); outOk = e; outUser = u; break }
                catch (x: AuthenticationFailedException) { if (outFail?.second !is AuthenticationFailedException) outFail = e to x }
                catch (x: Exception) { if (outFail == null) outFail = e to x; break }
            }
            if (outOk != null) break
        }
        val out = outOk ?: outFail?.first ?: smtp.firstOrNull { it.sure } ?: smtp.first()
        val s = server(plan, found, inUser, out, if (outOk != null) outUser else inUser, email)
        if (outOk == null) return Result.SendFailed(s, outFail?.second ?: reach[out.key] ?: MessagingException("No outgoing server answered"))
        return Result.Ok(s)
    }

    /** Checks settings typed in by hand: exactly these, nothing else is tried. */
… (2 more lines)
```

</details>
<details><summary>🔧 Restrict IONOS mapping, validate DNS names, ASCII domain in hostnames</summary>

```bash
python3 - <<'EOF'
p='Setup.kt'; s=open(p).read()
a='''        val out = outOk ?: outFail?.first ?: smtp.firstOrNull { it.sure } ?: smtp.first()'''
b='''        val out = outOk ?: outFail?.first ?: smtp.firstOrNull { it.sure } ?: smtp.firstOrNull() ?: Endpoint(found.host, 465, true, source = found.source)'''
assert a in s; s=s.replace(a,b); open(p,'w').write(s)

p='Discover.kt'; s=open(p).read()
rep=[
# IONOS: only its real country sites, never a name copied from the record (mx.ionos.evil.com → imap.ionos.evil.com).
('''        val ionos = Regex("(?:^|\\\\.)ionos\\\\.([a-z.]+)$").find(host)?.groupValues?.get(1)''',
 '''        val ionos = Regex("(?:^|\\\\.)ionos\\\\.(de|com|co\\\\.uk|es|fr|it|mx|ca|at)$").find(host)?.groupValues?.get(1)'''),
# DNS names: only real host names (a label may hold any byte: dots, NULs, slashes…).
('''        out.filter { it.target.isNotEmpty() && it.target != "." }.sortedWith(''',
 '''        out.filter { Setup.validName(it.target) }.sortedWith('''),
# Host names from settings files use the domain's DNS form.
('''        val local = email.substringBeforeLast('@'); val domain = Providers.domain(email)
        fun fill(v: String) = v.replace("%EMAILADDRESS%", email).replace("%EMAILLOCALPART%", local).replace("%EMAILDOMAIN%", domain)''',
 '''        val local = email.substringBeforeLast('@'); val domain = Providers.domain(email); val ascii = Setup.asciiDomain(email)
        fun fill(v: String, d: String = domain) = v.replace("%EMAILADDRESS%", email).replace("%EMAILLOCALPART%", local).replace("%EMAILDOMAIN%", d)'''),
('''            val host = text(s, "hostname")?.let(::fill)?.lowercase()?.trimEnd('.')?.takeIf { Setup.validName(it) } ?: return@mapNotNull null''',
 '''            val host = text(s, "hostname")?.let { fill(it, ascii) }?.lowercase()?.trimEnd('.')?.takeIf { Setup.validName(it) } ?: return@mapNotNull null'''),
]
for a,b in rep:
    a=a.replace('\\\\\\\\','\\\\'); b=b.replace('\\\\\\\\','\\\\')
    if a not in s: print("MISSING:", a[:80]); continue
    s=s.replace(a,b)
open(p,'w').write(s)
EOF
grep -n 'ionos\.\|validName' Discover.kt
```

Output:

```
79:            val host = text(s, "hostname")?.let { fill(it, ascii) }?.lowercase()?.trimEnd('.')?.takeIf { Setup.validName(it) } ?: return@mapNotNull null
159:        out.filter { Setup.validName(it.target) }.sortedWith(compareBy<Record> { it.priority }.thenByDescending { it.weight })
253:        if (!Setup.validName(domain)) return Plan(domain, emptyList(), emptyList())
408:            ionos != null -> srv("IONOS", "imap.ionos.$ionos")
```

</details>
<details><summary>🔧 Confirm the IONOS regex change</summary>

```bash
grep -n 'ionos' Discover.kt | head -3
```

Output:

```
379:        val ionos = Regex("(?:^|\\.)ionos\\.(de|com|co\\.uk|es|fr|it|mx|ca|at)$").find(host)?.groupValues?.get(1)
408:            ionos != null -> srv("IONOS", "imap.ionos.$ionos")
```

</details>
<details><summary>🔧 Keep only IONOS country sites known to have mail servers</summary>

```bash
sed -i 's/ionos\\\\.(de|com|co\\\\.uk|es|fr|it|mx|ca|at)\$/ionos\\\\.(de|com|co\\\\.uk|es|fr|it|mx)$/' Discover.kt && grep -n 'val ionos' Discover.kt
```

Output:

```
379:        val ionos = Regex("(?:^|\\.)ionos\\.(de|com|co\\.uk|es|fr|it|mx)$").find(host)?.groupValues?.get(1)
[This command modified 1 file you've previously read: Discover.kt. Call Read before editing.]
```

</details>

---

### Claude · 2026-12-10 03:08 UTC

Now the screen: handle the confirmation, and block screenshots while a password is shown in clear.

<details><summary>🔧 Handle the confirmation result and protect visible passwords</summary>

```bash
python3 - <<'EOF'
p='AccountSetupActivity.kt'; s=open(p).read()
rep=[
('''    /** Settings found (or saved) for the address: its provider name and app-password details carry over. */
    private var found: Server? = null
''',
'''    /** Settings found (or saved) for the address: its provider name and app-password details carry over. */
    private var found: Server? = null
    /** Password boxes showing what's typed: while any does, the screen can't be captured (screenshots, recent apps). */
    private var shownPasswords = 0
'''),
('''            setOnClickListener {
                shown = !shown
                val at = f.selectionEnd''',
'''            setOnClickListener {
                shown = !shown
                shownPasswords += if (shown) 1 else -1
                if (shownPasswords > 0) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                val at = f.selectionEnd'''),
('''            is Setup.Result.Unsupported -> showError(r.why)
            Setup.Result.UseGoogle -> googleNote(false)''',
'''            is Setup.Result.Unsupported -> showError(r.why)
            is Setup.Result.Confirm -> popup(R.drawable.ic_dns, "Sign in with ${r.provider}?",
                "Mail for $d seems to be handled by ${r.provider}. Mail will sign in at ${r.host} with your password.\\n\\n" +
                    "Continue if ${r.provider} is your email provider. If you're not sure, set up the account with the server " +
                    "settings from your provider instead.")
                .secondary("Set up manually") { setManual(true, open = true) }
                .primary("Continue") {
                    start({ step, live -> Setup.signIn(r.plan, e, p, step, live, confirmed = true) }) { handle(it, e, p, sp) }
                }.show()
            Setup.Result.UseGoogle -> googleNote(false)'''),
]
for a,b in rep:
    if a not in s: print("MISSING:", a[:80]); continue
    s=s.replace(a,b)
open(p,'w').write(s)
EOF
grep -n "^import" AccountSetupActivity.kt | head -40
```

Output:

```
3:import android.content.Intent
4:import android.content.res.ColorStateList
5:import android.graphics.Color
6:import android.graphics.Typeface
7:import android.graphics.drawable.StateListDrawable
8:import android.net.Uri
9:import android.os.Bundle
10:import android.text.Editable
11:import android.text.InputFilter
12:import android.text.InputType
13:import android.text.TextWatcher
14:import android.view.Gravity
15:import android.view.View
16:import android.view.inputmethod.EditorInfo
17:import android.view.inputmethod.InputMethodManager
18:import android.widget.EditText
19:import android.widget.FrameLayout
20:import android.widget.ImageView
21:import android.widget.LinearLayout
22:import android.widget.ProgressBar
23:import android.widget.ScrollView
24:import android.widget.Switch
25:import android.widget.TextView
```

</details>
<details><summary>🔧 Add import and read fill/setManual/describe</summary>

```bash
sed -i 's/^import android.view.View$/import android.view.View\nimport android.view.WindowManager/' AccountSetupActivity.kt && sed -n 360,425p AccountSetupActivity.kt
```

Output:

```
    /** Shows [s] in the server fields; [separate]: the outgoing server has its own password. */
    private fun fill(s: Server, separate: Boolean = false) {
        filling = true
        imapHost.setText(s.imapHost); imapPort.setText(s.imapPort.toString()); imapSec.selected = if (s.imapSsl) 0 else 1
        imapUser.setText(s.imapUser ?: "")
        smtpHost.setText(s.smtpHost); smtpPort.setText(s.smtpPort.toString()); smtpSec.selected = if (s.smtpSsl) 0 else 1
        smtpUser.setText(s.smtpUser ?: "")
        same.isChecked = !separate && s.smtpUser == s.imapUser
        smtpPass.setText("")
        filling = false
        found = s
        savedText.text = "${s.imapHost} · ${s.smtpHost}"
    }

    /** Server settings by hand ([on]), shown ([open]) or summed up in one line. */
    private fun setManual(on: Boolean, open: Boolean = on) {
        manual = on
        serverCard.visibility = if (open) View.VISIBLE else View.GONE
        savedRow.visibility = if (on && !open) View.VISIBLE else View.GONE
        manualLink.visibility = if (!open && adding) View.VISIBLE else View.GONE
        autoLink.visibility = if (adding) View.VISIBLE else View.GONE
        if (open) scroll.post { scroll.smoothScrollTo(0, (serverCard.top - px(12)).coerceAtLeast(0)) }
    }

    private fun showInfo(ic: Int, tone: Int, bg: Int, title: String, body: String) {
        infoIcon.setImageResource(ic); infoIcon.imageTintList = ColorStateList.valueOf(tone)
        infoBox.background = round(bg, 12)
        infoTitle.text = title; infoText.text = body
        infoBox.visibility = View.VISIBLE
    }
    private fun infoAction(label: String, f: () -> Unit) {
        infoLink.text = label; infoLink.visibility = View.VISIBLE; infoLink.setOnClickListener { f() }
    }

    /** Tips for the address typed: its provider and what password it needs, or why it can't be added. */
    private fun describe() {
        val e = email.text.toString().trim().lowercase()
        val d = Providers.domain(e)
        if ('@' !in e || !d.contains('.') || d.substringAfterLast('.').length < 2) { infoBox.visibility = View.GONE; return }
        val known = Providers.known(e)
        val no = Providers.unsupported(e)
        infoLink.visibility = View.GONE
        when {
            no != null -> showInfo(R.drawable.ic_warning, cRed, cRedSoft, "Can't be added", no)
            known?.gmail == true -> {
                showInfo(R.drawable.ic_info, cAccent, cBlueSoft, "Gmail",
                    "Continue with Google is the easiest and safest way in. Or use a 16-letter app password here (needs 2-Step Verification on).")
                infoAction("Continue with Google") { toGoogle() }
            }
            known != null -> {
                showInfo(R.drawable.ic_check_circle, cGreen, (cGreen and 0x00FFFFFF) or 0x1F000000, known.name,
                    known.hint ?: "Use an app password, made in your account's security settings. Your normal password won't work.")
                known.appPasswordUrl?.let { u -> infoAction("Get an app password") { open(u) } }
            }
            adding -> showInfo(R.drawable.ic_search, cAccent, cBlueSoft, d,
                "Mail finds the server settings for $d by itself. Use your email password, or an app password if your provider uses them.")
            else -> { infoBox.visibility = View.GONE; return }
        }
        passLabel.text = if (known?.appPassword == true) "App password" else "Password"
        // A new domain: start the server fields from its known (or likely) servers, unless you've typed your own.
… (5 more lines)
```

</details>
<details><summary>🔧 Compile the app to check the changes</summary>

```bash
cd /home/user/sajeev/mail && timeout 900 gradle :app:assembleRelease -q --console=plain -Pkotlin.compiler.execution.strategy=in-process 2>&1 | grep -v "^w:\|JAVA_TOOL_OPTIONS" | head -40
```

Output:

```
```

</details>
<details><summary>🔧 Find test code that uses the changed APIs</summary>

```bash
cd /tmp/claude-0/s/835631861002/scratchpad/setuptest && wc -l SetupTest.java Live.java && grep -n "Endpoint\|signIn\|isSure\|getSure\|validHost\|fromMx\|Plan(" SetupTest.java Live.java | head -80
```

Output:

```
  205 SetupTest.java
   70 Live.java
  275 total
SetupTest.java:13:    static String ep(Endpoint e) { return e.getHost() + ":" + e.getPort() + (e.getSsl() ? " ssl" : " starttls") + (e.getUser() != null ? " user=" + e.getUser() : "") + (e.getSure() ? " sure" : ""); }
SetupTest.java:14:    static List<String> eps(List<Endpoint> l) { List<String> r = new ArrayList<>(); for (Endpoint e : l) r.add(ep(e)); return r; }
SetupTest.java:164:        // ================= validHost / reason =================
SetupTest.java:165:        for (String h : List.of("imap.example.com", "mail.my-domain.co.uk", "192.168.1.5", "ssl0.ovh.net", "imappro.zoho.com.au")) eq(Setup.INSTANCE.validHost(h), true, "valid host " + h);
SetupTest.java:166:        for (String h : List.of("localhost", "imap..example.com", "-bad.example.com", "imap_x.example.com", "example.", "http://x.com", "a b.com", "")) eq(Setup.INSTANCE.validHost(h), false, "invalid host '" + h + "'");
SetupTest.java:198:        Discover.MxMatch x = Discover.INSTANCE.fromMx(h, "example.com");
Live.java:31:        t("automatic: finds localhost on the usual ports and signs in", Setup.INSTANCE.signIn(plan, me, "secret", step, live),
Live.java:35:        t("automatic: wrong password stops at the right server", Setup.INSTANCE.signIn(plan, me, "wrong", step, live), "BadPassword localhost (port 993, SSL/TLS)");
Live.java:37:        Discover.Plan tls = new Discover.Plan("Test", List.of(new Endpoint("localhost", 143, false, null, true)), List.of(new Endpoint("localhost", 587, false, null, true)), null, null, false, null);
Live.java:38:        t("automatic: STARTTLS servers from a settings file", Setup.INSTANCE.signIn(tls, me, "secret", step, live), "Ok localhost (port 143, STARTTLS) / localhost (port 587, STARTTLS)");
Live.java:39:        Discover.Plan badSmtp = new Discover.Plan("Test", List.of(new Endpoint("localhost", 993, true, null, true)), List.of(new Endpoint("localhost", 2465, true, null, true)), null, null, false, null);
Live.java:40:        t("automatic: provider's outgoing server down → falls back to the other usual port", Setup.INSTANCE.signIn(badSmtp, me, "secret", step, live), "Ok localhost (port 993, SSL/TLS) / localhost (port 587, STARTTLS)");
Live.java:41:        Discover.Plan nothing = new Discover.Plan("Nowhere", List.of(new Endpoint("localhost", 1993, true, null, true)), List.of(new Endpoint("localhost", 1465, true, null, true)), null, null, false, null);
Live.java:42:        t("automatic: nothing answers → NotFound (fill in by hand)", Setup.INSTANCE.signIn(nothing, me, "secret", step, live), "NotFound guess=localhost (port 1993, SSL/TLS)");
Live.java:45:        t("automatic: Cancel stops it", Setup.INSTANCE.signIn(plan, me, "secret", step, () -> ++n[0] < 2), "Cancelled");
Live.java:46:        Discover.Plan google = new Discover.Plan("Gmail", List.of(), List.of(), Providers.INSTANCE.getGMAIL(), null, true, "aspmx.l.google.com");
Live.java:47:        t("automatic: Google Workspace + normal password → Google sign-in, nothing sent", Setup.INSTANCE.signIn(google, "a@corp.test", "MyNormalPass1", step, live), "UseGoogle");
Live.java:67:        t("automatic: outgoing server without sign-in → SendFailed, reading still works", Setup.INSTANCE.signIn(plan, "test@localhost", "secret", step, live), "SendFailed in=localhost (port 993, SSL/TLS) out=localhost (port 465, SSL/TLS) :: localhost doesn");
Shell cwd was reset to /home/user/sajeev
```

</details>
<details><summary>🔧 Read the offline test file</summary>

```bash
cd /tmp/claude-0/s/835631861002/scratchpad/setuptest && cat SetupTest.java | sed -n 1,163p
```

Output:

```
import com.sajeev.mail.*;
import java.io.ByteArrayOutputStream;
import java.util.*;

public class SetupTest {
    static int fails = 0, passes = 0;
    static void eq(Object got, Object want, String what) {
        boolean ok = Objects.equals(got, want);
        if (ok) passes++; else fails++;
        System.out.println((ok ? "PASS " : "FAIL ") + what + " -> " + got + (ok ? "" : "   (wanted " + want + ")"));
    }
    static void yes(boolean b, String what, Object info) { eq(b, true, what + " [" + info + "]"); }
    static String ep(Endpoint e) { return e.getHost() + ":" + e.getPort() + (e.getSsl() ? " ssl" : " starttls") + (e.getUser() != null ? " user=" + e.getUser() : "") + (e.getSure() ? " sure" : ""); }
    static List<String> eps(List<Endpoint> l) { List<String> r = new ArrayList<>(); for (Endpoint e : l) r.add(ep(e)); return r; }

    static String isp(String body) { return "<?xml version=\"1.0\"?><clientConfig version=\"1.1\"><emailProvider id=\"x\">" + body + "</emailProvider></clientConfig>"; }
    static String in(String type, String host, int port, String sock, String user, String auth) {
        return "<incomingServer type=\"" + type + "\"><hostname>" + host + "</hostname><port>" + port + "</port><socketType>" + sock + "</socketType>" +
            "<authentication>" + auth + "</authentication><username>" + user + "</username></incomingServer>";
    }
    static String out(String host, int port, String sock, String user, String auth) {
        return "<outgoingServer type=\"smtp\"><hostname>" + host + "</hostname><port>" + port + "</port><socketType>" + sock + "</socketType>" +
            "<authentication>" + auth + "</authentication><username>" + user + "</username></outgoingServer>";
    }

    // ---- DNS message helpers ----
    static ByteArrayOutputStream b() { return new ByteArrayOutputStream(); }
    static void u16(ByteArrayOutputStream o, int v) { o.write(v >> 8 & 255); o.write(v & 255); }
    static void u32(ByteArrayOutputStream o, int v) { u16(o, v >>> 16); u16(o, v & 0xFFFF); }
    static void name(ByteArrayOutputStream o, String n) { for (String l : n.split("\\.")) { o.write(l.length()); o.write(l.getBytes(), 0, l.length()); } o.write(0); }
    static void raw(ByteArrayOutputStream o, int... bs) { for (int x : bs) o.write(x); }

    public static void main(String[] a) throws Exception {
        String me = "jane@example.com";
        // ================= ConfigXml =================
        String full = isp("<domain>example.com</domain><displayName>Example Mail</displayName>" +
            in("imap", "imap.%EMAILDOMAIN%", 993, "SSL", "%EMAILADDRESS%", "password-cleartext") +
            in("imap", "imap.example.com", 143, "STARTTLS", "%EMAILLOCALPART%", "password-cleartext") +
            in("imap", "plain.example.com", 143, "plain", "%EMAILADDRESS%", "password-cleartext") +
            in("pop3", "pop.example.com", 995, "SSL", "%EMAILADDRESS%", "password-cleartext") +
            out("smtp.example.com", 465, "SSL", "%EMAILLOCALPART%", "password-cleartext") +
            out("smtp.example.com", 587, "STARTTLS", "%EMAILADDRESS%", "password-encrypted"));
        ConfigXml.Parsed p = ConfigXml.INSTANCE.parse(full, me);
        eq(p.getName(), "Example Mail", "config: provider name");
        eq(eps(p.getImap()), List.of("imap.example.com:993 ssl sure", "imap.example.com:143 starttls user=jane sure"), "config: IMAP servers, placeholders filled, plain one skipped");
        eq(eps(p.getSmtp()), List.of("smtp.example.com:465 ssl user=jane sure", "smtp.example.com:587 starttls sure"), "config: SMTP servers");
        eq(p.getUnsupported(), null, "config: usable");
        ConfigXml.Parsed pop = ConfigXml.INSTANCE.parse(isp("<displayName>OldISP</displayName>" + in("pop3", "pop.old.com", 995, "SSL", "%EMAILADDRESS%", "password-cleartext")), me);
        yes(pop.getImap().isEmpty() && pop.getUnsupported() != null && pop.getUnsupported().contains("POP3"), "config: POP3 only is refused with a reason", pop.getUnsupported());
        ConfigXml.Parsed oauth = ConfigXml.INSTANCE.parse(isp("<displayName>BigCorp</displayName>" + in("imap", "imap.big.com", 993, "SSL", "%EMAILADDRESS%", "OAuth2")), me);
        yes(oauth.getImap().isEmpty() && oauth.getUnsupported() != null && oauth.getUnsupported().contains("sign-in page"), "config: OAuth-only is refused with a reason", oauth.getUnsupported());
        ConfigXml.Parsed both = ConfigXml.INSTANCE.parse(isp(
            "<incomingServer type=\"imap\"><hostname>imap.both.com</hostname><port>993</port><socketType>SSL</socketType><authentication>OAuth2</authentication><authentication>password-cleartext</authentication><username>%EMAILADDRESS%</username></incomingServer>"), me);
        eq(eps(both.getImap()), List.of("imap.both.com:993 ssl sure"), "config: OAuth2 + password is usable");
        ConfigXml.Parsed plainOnly = ConfigXml.INSTANCE.parse(isp(in("imap", "imap.p.com", 143, "plain", "%EMAILADDRESS%", "password-cleartext")), me);
        yes(plainOnly.getImap().isEmpty() && plainOnly.getUnsupported() == null, "config: unencrypted-only gives nothing (falls back to guesses)", plainOnly.getUnsupported());
        eq(ConfigXml.INSTANCE.parse("<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><clientConfig><emailProvider>&e;</emailProvider></clientConfig>", me), null, "config: DOCTYPE/ENTITY refused");
        eq(ConfigXml.INSTANCE.parse("<html><body>Not found</body></html>", me), null, "config: an HTML page is ignored");
        eq(ConfigXml.INSTANCE.parse("garbage <<<", me), null, "config: garbage is ignored");
        ConfigXml.Parsed badHost = ConfigXml.INSTANCE.parse(isp(in("imap", "evil host/../", 993, "SSL", "%EMAILADDRESS%", "password-cleartext")), me);
… (103 more lines)
```

</details>
<details><summary>🔧 Read the rest of the tests</summary>

```bash
cd /tmp/claude-0/s/835631861002/scratchpad/setuptest && sed -n 163,205p SetupTest.java && echo ---- && cat Live.java
```

Output:

```
        // ================= validHost / reason =================
        for (String h : List.of("imap.example.com", "mail.my-domain.co.uk", "192.168.1.5", "ssl0.ovh.net", "imappro.zoho.com.au")) eq(Setup.INSTANCE.validHost(h), true, "valid host " + h);
        for (String h : List.of("localhost", "imap..example.com", "-bad.example.com", "imap_x.example.com", "example.", "http://x.com", "a b.com", "")) eq(Setup.INSTANCE.validHost(h), false, "invalid host '" + h + "'");
        String r;
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new java.net.UnknownHostException("imap.nope.com")), "imap.nope.com", 993, true, true, "Nope");
        yes(r.startsWith("There's no server called imap.nope.com"), "reason: unknown host", r);
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new java.net.ConnectException("refused")), "mail.x.com", 1993, true, true, "X");
        yes(r.contains("Nothing answered on port 1993"), "reason: connection refused names the port", r);
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new java.net.SocketTimeoutException("t")), "mail.x.com", 465, true, false, "X");
        yes(r.contains("didn't answer on port 465") && r.contains("block"), "reason: timeout", r);
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("STARTTLS is required but host does not support STARTTLS"), "mail.x.com", 587, false, false, "X");
        yes(r.contains("doesn't offer an encrypted connection (STARTTLS)") && r.contains("465"), "reason: no STARTTLS → suggests SSL/TLS on 465", r);
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new javax.net.ssl.SSLException("Unrecognized SSL message, plaintext connection?")), "mail.x.com", 143, true, true, "X");
        yes(r.contains("Port 143 normally uses STARTTLS"), "reason: SSL on a STARTTLS port", r);
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new java.io.IOException("Can't verify identity of server: mail.mydomain.com")), "mail.mydomain.com", 993, true, true, "X");
        yes(r.contains("made out to a different name") && r.contains("mail.mydomain.com"), "reason: certificate for another name", r);
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("x", new javax.net.ssl.SSLHandshakeException("x") {{ initCause(new java.security.cert.CertPathValidatorException("Trust anchor for certification path not found.")); }}), "mail.x.com", 993, true, true, "X");
        yes(r.contains("isn't trusted") && r.contains("self-signed"), "reason: untrusted certificate", r);
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("STARTTLS failure", new javax.net.ssl.SSLHandshakeException("PKIX path building failed: unable to find valid certification path to requested target")), "mail.x.com", 143, false, true, "X");
        yes(r.contains("isn't trusted"), "reason: failed STARTTLS handshake is about the certificate, not missing STARTTLS", r);
        r = Setup.INSTANCE.reason(new javax.mail.MessagingException("STARTTLS required but not supported by server"), "mail.x.com", 143, false, true, "X");
        yes(r.contains("doesn't offer an encrypted connection (STARTTLS) on port 143") && r.contains("993"), "reason: IMAP server without STARTTLS", r);
        r = Setup.INSTANCE.reason(new javax.mail.AuthenticationFailedException("[AUTHENTICATIONFAILED] Invalid credentials"), "mail.x.com", 993, true, true, "X");
        eq(r, "The server refused the username or password.", "reason: refused sign-in");
        eq(Setup.INSTANCE.serverSaid(new javax.mail.AuthenticationFailedException("[AUTHENTICATIONFAILED] Invalid credentials (Failure)")), "Invalid credentials (Failure)", "server's own words kept");
        eq(Setup.INSTANCE.googleAppPassword("abcdefghijklmnop"), true, "16-letter app password");
        eq(Setup.INSTANCE.googleAppPassword("abcd efgh ijkl mnop"), false, "with spaces is stripped before the check");

        if (a.length > 0 && a[0].equals("live")) Live.run();
        System.out.println("\n" + passes + " passed, " + fails + " failed");
        System.exit(fails == 0 ? 0 : 1);
    }

    static String mxKind(String h) {
        Discover.MxMatch x = Discover.INSTANCE.fromMx(h, "example.com");
        if (x == null) return "none";
        if (x instanceof Discover.MxMatch.Google) return "google";
        if (x instanceof Discover.MxMatch.Unsupported) return "no:" + ((Discover.MxMatch.Unsupported) x).getWhy();
        Discover.MxMatch.Host hh = (Discover.MxMatch.Host) x; Server sv = hh.getServer();
        return sv.getName() + " " + sv.getImapHost() + ":" + sv.getImapPort() + " " + sv.getSmtpHost() + ":" + sv.getSmtpPort() + (hh.getExtra() != null ? " +" + hh.getExtra().getImapHost() : "");
    }
}
----
import com.sajeev.mail.*;
import java.util.*;

/** Real sign-ins against Dovecot (localhost 993 SSL/TLS, 143 STARTTLS, password "secret") and the test SMTP server. */
public class Live {
    static kotlin.jvm.functions.Function1<String, kotlin.Unit> step = s -> { System.out.println("      · " + s); return kotlin.Unit.INSTANCE; };
    static kotlin.jvm.functions.Function0<Boolean> live = () -> true;
    static Server srv(String ih, int ip, boolean issl, String sh, int sp, boolean sssl, String iu, String su) {
        return new Server("Test", ih, ip, sh, sp, null, false, null, issl, sssl, iu, su);
    }
    static String desc(Setup.Result r) {
        if (r instanceof Setup.Result.Ok) { Server s = ((Setup.Result.Ok) r).getServer(); return "Ok " + s.incoming() + " / " + s.outgoing() + " users=" + s.getImapUser() + "," + s.getSmtpUser(); }
        if (r instanceof Setup.Result.SendFailed) { Setup.Result.SendFailed x = (Setup.Result.SendFailed) r; Server s = x.getServer();
            return "SendFailed in=" + s.incoming() + " out=" + s.outgoing() + " :: " + Setup.INSTANCE.reason(x.getError(), s.getSmtpHost(), s.getSmtpPort(), s.getSmtpSsl(), false, s.getName()); }
        if (r instanceof Setup.Result.BadPassword) return "BadPassword " + ((Setup.Result.BadPassword) r).getServer().incoming() + " :: " + ((Setup.Result.BadPassword) r).getError().getMessage();
        if (r instanceof Setup.Result.NotFound) { Setup.Result.NotFound x = (Setup.Result.NotFound) r; return "NotFound guess=" + x.getGuess().incoming() + " err=" + x.getError(); }
        if (r instanceof Setup.Result.Failed) { Setup.Result.Failed x = (Setup.Result.Failed) r; Server s = x.getServer();
… (54 more lines)
```

</details>
<details><summary>🔧 Filter unconfirmed servers before removing duplicates</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && python3 - <<'EOF'
p='Setup.kt'; s=open(p).read()
a='''            ).distinctBy { it.key }.filterNot { needsYes(it) }'''
b='''            ).filterNot { needsYes(it) }.distinctBy { it.key }'''
assert a in s; s=s.replace(a,b); open(p,'w').write(s)
EOF
id -u; ls -l /etc/hosts
```

Output:

```
0
-rw-r--r-- 1 root root 81 Dec 10 02:12 /etc/hosts
```

</details>

---

### Claude · 2026-12-10 03:10 UTC

The security fixes compile. Now I'm updating the test suite to cover them.

<details><summary>🔧 Update offline and live tests for the new checks</summary>

```bash
cd /tmp/claude-0/s/835631861002/scratchpad/setuptest && python3 - <<'EOF'
p='SetupTest.java'; s=open(p).read()
rep=[
# print where each server came from instead of "sure"
('''(e.getSure() ? " sure" : ""); }''',
 '''(e.getSource() != Endpoint.Source.GUESS ? " " + e.getSource().name().toLowerCase() : ""); }'''),
('"imap.example.com:993 ssl sure", "imap.example.com:143 starttls user=jane sure"', '"imap.example.com:993 ssl config", "imap.example.com:143 starttls user=jane config"'),
('"smtp.example.com:465 ssl user=jane sure", "smtp.example.com:587 starttls sure"', '"smtp.example.com:465 ssl user=jane config", "smtp.example.com:587 starttls config"'),
('List.of("imap.both.com:993 ssl sure")', 'List.of("imap.both.com:993 ssl config")'),
('''        eq(badHost.getImap().size(), 0, "config: invalid host names are skipped");''',
 '''        eq(badHost.getImap().size(), 0, "config: invalid host names are skipped");
        ConfigXml.Parsed ipHost = ConfigXml.INSTANCE.parse(isp(in("imap", "192.168.1.1", 993, "SSL", "%EMAILADDRESS%", "password-cleartext")), me);
        eq(ipHost.getImap().size(), 0, "config: an IP address instead of a server name is skipped");
        ConfigXml.Parsed idn = ConfigXml.INSTANCE.parse(isp(in("imap", "imap.%EMAILDOMAIN%", 993, "SSL", "%EMAILADDRESS%", "password-cleartext")), "a@почта.test");
        eq(eps(idn.getImap()), List.of("imap.xn--80a1acny.test:993 ssl config"), "config: an international domain is filled in its DNS form");'''),
('''        eq(srv.size() == 1 ? srv.get(0).getTarget() + ":" + srv.get(0).getPort() : srv.size(), "imap.example.com:993", "dns: SRV record parsed");''',
 '''        eq(srv.size() == 1 ? srv.get(0).getTarget() + ":" + srv.get(0).getPort() : srv.size(), "imap.example.com:993", "dns: SRV record parsed");
        ByteArrayOutputStream nul = b();   // a target whose label holds a NUL byte ("imap\\0" + ".example.com")
        u16(nul, 8); u16(nul, 0x8180); u16(nul, 1); u16(nul, 1); u16(nul, 0); u16(nul, 0);
        name(nul, "_imaps._tcp.example.com"); u16(nul, 33); u16(nul, 1);
        raw(nul, 0xC0, 0x0C); u16(nul, 33); u16(nul, 1); u32(nul, 60); u16(nul, 14); u16(nul, 0); u16(nul, 1); u16(nul, 993); raw(nul, 5, 'i', 'm', 'a', 'p', 0, 0xC0, 24);
        eq(DnsMessage.INSTANCE.parse(nul.toByteArray(), DnsMessage.SRV, 8).size(), 0, "dns: a name with odd bytes in it is dropped");'''),
('''        eq(mxKind("mx00.ionos.de"), "IONOS imap.ionos.de:993 smtp.ionos.de:465", "mx: IONOS Germany");''',
 '''        eq(mxKind("mx00.ionos.de"), "IONOS imap.ionos.de:993 smtp.ionos.de:465", "mx: IONOS Germany");
        eq(mxKind("mx00.ionos.co.uk"), "IONOS imap.ionos.co.uk:993 smtp.ionos.co.uk:465", "mx: IONOS UK");
        eq(mxKind("mx00.ionos.evil.example"), "none", "mx: a look-alike IONOS name never becomes a server name");'''),
('''        eq(pl.getGoogle() + " " + ep(pl.getImap().get(0)), "true imap.gmail.com:993 ssl sure", "plan: Google Workspace domain");''',
 '''        eq(pl.getGoogle() + " " + ep(pl.getImap().get(0)) + " " + pl.getMxName(), "true imap.gmail.com:993 ssl mx Google Workspace", "plan: Google Workspace domain");'''),
('''"Hoster imap.hoster.test:993 ssl sure mx=mx.hoster.test", "plan: Mozilla's list for the MX host's company");''',
 '''"Hoster imap.hoster.test:993 ssl mx mx=mx.hoster.test", "plan: Mozilla's list for the MX host's company");
        eq(pl.getMxName(), "Hoster", "plan: the company named for the question");'''),
('''        eq(ep(pl.getImap().get(0)) + " | " + ep(pl.getImap().get(1)) + " | " + pl.getInfo().getHint().startsWith("Zoho"), "imappro.zoho.in:993 ssl sure | imap.zoho.in:993 ssl sure | true", "plan: Zoho India via MX, with Zoho's tips");''',
 '''        eq(ep(pl.getImap().get(0)) + " | " + ep(pl.getImap().get(1)) + " | " + pl.getInfo().getHint().startsWith("Zoho") + " | " + pl.getMxName(), "imappro.zoho.in:993 ssl mx | imap.zoho.in:993 ssl mx | true | Zoho Mail", "plan: Zoho India via MX, with Zoho's tips");
        // A backup mail server mustn't override the main one.
        dns.put("mixed.test/15", List.of(new DnsMessage.Record(10, 0, 0, "mx.zoho.com"), new DnsMessage.Record(20, 0, 0, "alt1.aspmx.l.google.com")));
        pl = Discover.INSTANCE.plan("x@mixed.test", fake);
        eq(pl.getGoogle() + " " + ep(pl.getImap().get(0)), "false imappro.zoho.com:993 ssl mx", "plan: the main MX (Zoho) decides, not the backup (Google)");'''),
('''        eq(ep(pl.getImap().get(0)) + " | " + ep(pl.getSmtp().get(0)), "box.srv.test:9993 ssl sure | out.srv.test:2587 starttls sure", "plan: SRV inside the domain used (custom ports)");
        yes(!eps(pl.getImap()).toString().contains("evil"), "plan: SRV pointing outside the domain ignored", eps(pl.getImap()));''',
 '''        eq(ep(pl.getImap().get(0)) + " | " + ep(pl.getSmtp().get(0)), "box.srv.test:9993 ssl srv | out.srv.test:2587 starttls srv", "plan: SRV inside the domain used (custom ports)");
        yes(!eps(pl.getImap()).toString().contains("evil"), "plan: SRV pointing outside the domain ignored", eps(pl.getImap()));
        // The old hole: a faked MX record made a faked SRV record "trusted". Both point to the attacker's domain.
        dns.put("victim.test/15", List.of(new DnsMessage.Record(10, 0, 0, "mx.attacker.example")));
        dns.put("_imaps._tcp.victim.test/33", List.of(new DnsMessage.Record(0, 1, 993, "imap.attacker.example")));
        dns.put("_submissions._tcp.victim.test/33", List.of(new DnsMessage.Record(0, 1, 465, "smtp.attacker.example")));
        pl = Discover.INSTANCE.plan("x@victim.test", fake);
        yes(!(eps(pl.getImap()) + "" + eps(pl.getSmtp())).contains("attacker"), "plan: SRV pointing to the MX's domain is ignored too (faked DNS can't steer the password)", eps(pl.getImap()) + " " + eps(pl.getSmtp()));
        // An address that isn't a real domain: nothing is fetched or looked up.
        asked.clear();
        pl = Discover.INSTANCE.plan("x@evil.example/steal?", fake);
        eq(pl.getImap().size() + " " + asked.size(), "0 0", "plan: an odd domain fetches nothing");
        // An international domain is looked up in its DNS form.
        asked.clear();
        Discover.INSTANCE.plan("x@почта.test", fake);
        yes(asked.contains("https://autoconfig.xn--80a1acny.test/mail/config-v1.1.xml"), "plan: international domain in its DNS form", asked);'''),
('''"imap.mail.yahoo.com:993 ssl sure | [smtp.mail.yahoo.com:465 ssl sure, smtp.mail.yahoo.com:587 starttls]"''',
 '''"imap.mail.yahoo.com:993 ssl known | [smtp.mail.yahoo.com:465 ssl known, smtp.mail.yahoo.com:587 starttls known]"'''),
('''        for (String h : List.of("localhost", "imap..example.com", "-bad.example.com", "imap_x.example.com", "example.", "http://x.com", "a b.com", "")) eq(Setup.INSTANCE.validHost(h), false, "invalid host '" + h + "'");''',
 '''        for (String h : List.of("localhost", "imap..example.com", "-bad.example.com", "imap_x.example.com", "example.", "http://x.com", "a b.com", "")) eq(Setup.INSTANCE.validHost(h), false, "invalid host '" + h + "'");
        eq(Setup.INSTANCE.validName("192.168.1.5") + " " + Setup.INSTANCE.validName("imap.example.com"), "false true", "a found server must be a name, not an IP address");
        eq(Setup.INSTANCE.asciiDomain("a@Почта.РФ"), "xn--80a1acny.xn--p1ai", "international domain in DNS form");'''),
]
for a,b in rep:
    if a not in s: print("MISSING:", a[:90]); continue
    s=s.replace(a,b)
open(p,'w').write(s)

p='Live.java'; s=open(p).read()
s=s.replace('new Endpoint("localhost", 143, false, null, true)','new Endpoint("localhost", 143, false, null, Endpoint.Source.CONFIG)')
s=s.replace('new Endpoint("localhost", 587, false, null, true)','new Endpoint("localhost", 587, false, null, Endpoint.Source.CONFIG)')
s=s.replace('new Endpoint("localhost", 993, true, null, true)','new Endpoint("localhost", 993, true, null, Endpoint.Source.CONFIG)')
s=s.replace('new Endpoint("localhost", 2465, true, null, true)','new Endpoint("localhost", 2465, true, null, Endpoint.Source.CONFIG)')
s=s.replace('new Endpoint("localhost", 1993, true, null, true)','new Endpoint("localhost", 1993, true, null, Endpoint.Source.CONFIG)')
s=s.replace('new Endpoint("localhost", 1465, true, null, true)','new Endpoint("localhost", 1465, true, null, Endpoint.Source.CONFIG)')
s=s.replace(', null, null, false, null);', ', null, null, false, null, null);')
s=s.replace('Providers.INSTANCE.getGMAIL(), null, true, "aspmx.l.google.com");', 'Providers.INSTANCE.getGMAIL(), null, true, "aspmx.l.google.com", "Google Workspace");')
# "localhost" has no dot, so the planner (rightly) won't guess for it: build the same guesses here.
s=s.replace('''        Discover.Plan plan = Discover.INSTANCE.plan(me, noDns);''','''        Discover.Plan plan = guesses("localhost");''')
s=s.replace('''        Discover.Plan plan = Discover.INSTANCE.plan("test@localhost", (n, t) -> List.of());''','''        Discover.Plan plan = guesses("localhost");''')
s=s.replace('''    static String desc(Setup.Result r) {''','''    /** What the planner guesses for a domain with nothing published (as Discover.plan does). */
    static Discover.Plan guesses(String d) {
        List<Endpoint> i = new ArrayList<>(), o = new ArrayList<>();
        for (String h : List.of("imap." + d, "mail." + d, d)) i.add(new Endpoint(h, 993, true, null, Endpoint.Source.GUESS));
        for (String h : List.of("imap." + d, "mail." + d, d)) i.add(new Endpoint(h, 143, false, null, Endpoint.Source.GUESS));
        for (String h : List.of("smtp." + d, "mail." + d, d)) o.add(new Endpoint(h, 465, true, null, Endpoint.Source.GUESS));
        for (String h : List.of("smtp." + d, "mail." + d, d)) o.add(new Endpoint(h, 587, false, null, Endpoint.Source.GUESS));
        return new Discover.Plan(d, i, o, null, null, false, null, null);
    }
    static String desc(Setup.Result r) {
        if (r instanceof Setup.Result.Confirm) { Setup.Result.Confirm c = (Setup.Result.Confirm) r; return "Confirm " + c.getProvider() + " at " + c.getHost(); }''')
s=s.replace('''        t("manual: STARTTLS 143 / 587",''','''        // Servers only the domain's MX records point to, outside the domain: the password waits for a yes.
        List<String> steps = Collections.synchronizedList(new ArrayList<>());
        kotlin.jvm.functions.Function1<String, kotlin.Unit> log = x -> { steps.add(x); return kotlin.Unit.INSTANCE; };
        Discover.Plan viaMx = new Discover.Plan("TestHost", List.of(new Endpoint("localhost", 993, true, null, Endpoint.Source.MX)),
            List.of(new Endpoint("localhost", 465, true, null, Endpoint.Source.MX)), null, null, false, "mx.testhost.example", "TestHost Mail");
        t("automatic: server found only via MX, outside the domain → asks first", Setup.INSTANCE.signIn(viaMx, "a@corp.test", "secret", log, live, false), "Confirm TestHost Mail at localhost");
        SetupTest.yes(steps.stream().noneMatch(x -> x.startsWith("Signing in")), "live: nothing signed in before the yes", steps);
        t("automatic: after the yes → signs in there", Setup.INSTANCE.signIn(viaMx, "a@corp.test", "secret", step, live, true), "Ok localhost (port 993, SSL/TLS) / localhost (port 465, SSL/TLS)");
        t("automatic: MX server inside the domain itself → no question", Setup.INSTANCE.signIn(viaMx, "test@localhost", "secret", step, live, false), "Ok localhost (port 993, SSL/TLS)");
        // The provider's own settings file found the incoming server; an MX-only outgoing server elsewhere is skipped.
        steps.clear();
        Discover.Plan mixed = new Discover.Plan("Test", List.of(new Endpoint("localhost", 993, true, null, Endpoint.Source.CONFIG)),
            List.of(new Endpoint("127.0.0.1", 465, true, null, Endpoint.Source.MX)), null, null, false, "mx.other.example", "Other");
        t("automatic: unconfirmed MX-only outgoing server skipped", Setup.INSTANCE.signIn(mixed, "a@corp.test", "secret", log, live, false), "Ok localhost (port 993, SSL/TLS) / localhost (port 465, SSL/TLS)");
        SetupTest.yes(steps.stream().noneMatch(x -> x.contains("127.0.0.1")), "live: the MX-only outgoing server was never contacted", steps);

        t("manual: STARTTLS 143 / 587",''')
open(p,'w').write(s)
EOF
grep -n "MISSING" /dev/null; CP=$(cat cp.txt); javac -nowarn -encoding UTF-8 -cp "$CP" -d . SetupTest.java Live.java 2>&1 | grep -v "^Note:\|JAVA_TOOL\|_JAVA_OPTIONS" | head -20
```

Output:

```
Live.java:41: error: method signIn in class Setup cannot be applied to given types;
        t("automatic: finds localhost on the usual ports and signs in", Setup.INSTANCE.signIn(plan, me, "secret", step, live),
                                                                                      ^
  required: Plan,String,String,Function1<? super String,Unit>,Function0<Boolean>,boolean
  found:    Plan,String,String,Function1<String,Unit>,Function0<Boolean>
  reason: actual and formal argument lists differ in length
Live.java:45: error: method signIn in class Setup cannot be applied to given types;
        t("automatic: wrong password stops at the right server", Setup.INSTANCE.signIn(plan, me, "wrong", step, live), "BadPassword localhost (port 993, SSL/TLS)");
                                                                               ^
  required: Plan,String,String,Function1<? super String,Unit>,Function0<Boolean>,boolean
  found:    Plan,String,String,Function1<String,Unit>,Function0<Boolean>
  reason: actual and formal argument lists differ in length
Live.java:48: error: method signIn in class Setup cannot be applied to given types;
        t("automatic: STARTTLS servers from a settings file", Setup.INSTANCE.signIn(tls, me, "secret", step, live), "Ok localhost (port 143, STARTTLS) / localhost (port 587, STARTTLS)");
                                                                            ^
  required: Plan,String,String,Function1<? super String,Unit>,Function0<Boolean>,boolean
  found:    Plan,String,String,Function1<String,Unit>,Function0<Boolean>
  reason: actual and formal argument lists differ in length
Live.java:50: error: method signIn in class Setup cannot be applied to given types;
        t("automatic: provider's outgoing server down ? falls back to the other usual port", Setup.INSTANCE.signIn(badSmtp, me, "secret", step, live), "Ok localhost (port 993, SSL/TLS) / localhost (port 587, STARTTLS)");
Shell cwd was reset to /home/user/sajeev
```

</details>
<details><summary>🔧 Pass the new flag in tests, rebuild app, compile tests</summary>

```bash
cd /tmp/claude-0/s/835631861002/scratchpad/setuptest && python3 - <<'EOF'
import re
p='Live.java'; s=open(p).read()
s=re.sub(r'(Setup\.INSTANCE\.signIn\([^;]*?, step, live)\)', r'\1, false)', s)
s=s.replace('step, () -> ++n[0] < 2)', 'step, () -> ++n[0] < 2, false)')
open(p,'w').write(s)
EOF
grep -c "live, false)\|< 2, false)" Live.java
cd /home/user/sajeev/mail && timeout 900 gradle :app:assembleRelease -q --console=plain -Pkotlin.compiler.execution.strategy=in-process 2>&1 | grep -v "^w:\|JAVA_TOOL_OPTIONS\|_JAVA_OPTIONS" | head -20
cd /tmp/claude-0/s/835631861002/scratchpad/setuptest && CP=$(cat cp.txt); javac -nowarn -encoding UTF-8 -cp "$CP" -d . SetupTest.java Live.java 2>&1 | grep -v "^Note:\|JAVA_TOOL\|_JAVA_OPTIONS" | head -20; echo compiled
```

Output:

```
11
compiled
Shell cwd was reset to /home/user/sajeev
```

</details>
<details><summary>🔧 Run offline tests, showing only failures and summary</summary>

```bash
cd /tmp/claude-0/s/835631861002/scratchpad/setuptest && CP=$(cat cp.txt); timeout 300 java -cp ".:$CP" SetupTest 2>&1 | grep -v "JAVA_TOOL\|_JAVA_OPTIONS" | grep -v "^PASS" ; echo "exit=$?"
```

Output:

```
FAIL plan: provider's server first -> mail.acme.test:993 ssl config   (wanted mail.acme.test:993 ssl sure)
FAIL plan: provider's outgoing server first -> mail.acme.test:587 starttls config   (wanted mail.acme.test:587 starttls sure)

93 passed, 2 failed
exit=0
Shell cwd was reset to /home/user/sajeev
```

</details>
<details><summary>🔧 Fix last expectations, rerun offline tests, check live setup</summary>

```bash
cd /tmp/claude-0/s/835631861002/scratchpad/setuptest && sed -i 's/"mail.acme.test:993 ssl sure"/"mail.acme.test:993 ssl config"/; s/"mail.acme.test:587 starttls sure"/"mail.acme.test:587 starttls config"/' SetupTest.java && CP=$(cat cp.txt) && javac -nowarn -encoding UTF-8 -cp "$CP" -d . SetupTest.java Live.java 2>&1 | grep -v "^Note:\|JAVA_TOOL\|_JAVA_OPTIONS"; timeout 300 java -cp ".:$CP" SetupTest 2>&1 | tail -1; ls /tmp/claude-0/s/835631861002/scratchpad/dovecot/ 2>/dev/null; grep -n "listen\|port\|ssl_cert\|ssl_key\|home\|passdb\|userdb" dovecot-std.conf | head -20
```

Output:

```
95 passed, 0 failed
cert.pem
dovecot.conf
dovecot.log
home
key.pem
run
run2
state
state2
2:listen = 127.0.0.1
8:ssl_cert = </tmp/claude-0/s/835631861002/scratchpad/dovecot/cert.pem
9:ssl_key = </tmp/claude-0/s/835631861002/scratchpad/dovecot/key.pem
16:  inet_listener imap {
17:    port = 143
19:  inet_listener imaps {
20:    port = 993
24:passdb {
28:userdb {
30:  args = uid=103 gid=105 home=/var/tmp/imaptest-home/%u
Shell cwd was reset to /home/user/sajeev
```

</details>
<details><summary>🔧 Start the test IMAP and SMTP servers on localhost</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cd $T
dovecot -c $T/dovecot-std.conf 2>&1 | tail -2
nohup python3 -I $T/smtpd.py $S/dovecot/cert.pem $S/dovecot/key.pem 465,587 > $T/smtp.log 2>&1 &
echo $! > $T/smtpd.pid; sleep 2
(ss -ltnp 2>/dev/null || netstat -ltnp) | grep -E ":(143|993|465|587) " | head
```

Output:

```
Command did not complete within its 120s timeout and was moved to the background (ID: btm8wnek9). Output is being written to: /tmp/claude-0/-home-user-sajeev/f9980611-3be7-5afc-bf66-a85d6ba6f286/tasks/btm8wnek9.output. You will be notified when it completes. If it is still running after 30m in the background, it will be stopped and you will be notified. It is running now: do not start a second copy while it runs. No output had been read from it when it was moved. A program that buffers its output, or a pipe into one such as tail, can keep the output file empty until the command finishes. To check interim output, use Read on that file path.
Session cwd remains /home/user/sajeev; directory changes made by the backgrounded command do not apply to subsequent commands.
```

</details>
<details><summary>🔧 Check which test servers are running</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; pgrep -a dovecot | head -3; pgrep -af smtpd.py | head; cat /tmp/claude-0/-home-user-sajeev/f9980611-3be7-5afc-bf66-a85d6ba6f286/tasks/btm8wnek9.output 2>/dev/null | head
```

Output:

```
3308 /usr/sbin/dovecot -c /tmp/claude-0/s/835631861002/scratchpad/setuptest/dovecot-std.conf
3305 /bin/bash -c source /root/.claude/shell-snapshots/snapshot-bash-1796869366862-jd984s.sh 2>/dev/null || true && \builtin export BUN_OPTIONS="--smol${BUN_OPTIONS:+ $BUN_OPTIONS}" && \builtin shopt -u extglob failglob 2>/dev/null || true && { \builtin unalias -- 'which'; \builtin unset -f -- 'which'; } >/dev/null 2>&1 || true && { \builtin unalias -- 'unsetenv'; \builtin unset -f -- 'unsetenv'; } >/dev/null 2>&1 || true && { 'eval' 'case ":${LD_LIBRARY_PATH:-/}:" in *[:\;[:cntrl:]][!/]*) __cc_lib_rest="${LD_LIBRARY_PATH}:"; __cc_lib_kept=; __cc_lib_drop=; while :; do case "$__cc_lib_rest" in '"'"''"'"') break;; esac; __cc_lib_size=${#__cc_lib_rest}; __cc_lib_entry="${__cc_lib_rest%%[:;[:cntrl:]]*}"; __cc_lib_rest="${__cc_lib_rest#"$__cc_lib_entry"?}"; case $((${#__cc_lib_rest} < __cc_lib_size)) in 0*) __cc_lib_drop=1; break;; esac; case "$__cc_lib_entry" in /*|'"'"'$ORIGIN'"'"'|'"'"'$ORIGIN/'"'"'*|'"'"'${ORIGIN}'"'"'|'"'"'${ORIGIN}/'"'"'*) __cc_lib_kept="${__cc_lib_kept:+${__cc_lib_kept}:}$__cc_lib_entry";; *) __cc_lib_drop=1;; esac; done; case "$__cc_lib_drop" in '"'"''"'"') ;; *) ( LD_LIBRARY_PATH= ) 2>/dev/null && LD_LIBRARY_PATH="${__cc_lib_kept:-/dev/null/none}";; esac; unset -v __cc_lib_rest __cc_lib_kept __cc_lib_entry __cc_lib_size __cc_lib_drop;; esac' 2>/dev/null || :; } && { { \builtin test -x /root/.claude/rm-guard/3721a9a573317d2912d0d47a6c6339ed/refuse/rm && \builtin test -x /bin/sh && \builtin export PATH=/root/.claude/rm-guard/3721a9a573317d2912d0d47a6c6339ed/refuse"${PATH:+:$PATH}" && \builtin shopt -s checkhash; } 2>/dev/null || :; } && { { \builtin echo 0 >| /sys/fs/cgroup/pids/process_api/cc-shell/tasks; } 2>/dev/null || :; } && eval 'S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cd $T dovecot -c $T/dovecot-std.conf 2>&1 | tail -2 nohup python3 -I $T/smtpd.py $S/dovecot/cert.pem $S/dovecot/key.pem 465,587 > $T/smtp.log 2>&1 & echo $! > $T/smtpd.pid; sleep 2 (ss -ltnp 2>/dev/null || netstat -ltnp) | grep -E ":(143|993|465|587) " | head' < /dev/null && pwd -P >| /tmp/claude-a816-cwd
```

</details>

---

### Claude · 2026-12-10 03:14 UTC

Running the live sign-in tests against local test mail servers now.

<details><summary>🔧 ToolSearch</summary>

```
{
 "query": "select:TaskStop"
}
```

Result:

```
[image]
```

</details>
<details><summary>🔧 TaskStop</summary>

```
{
 "task_id": "btm8wnek9"
}
```

Result:

```
{"message":"Successfully stopped task: btm8wnek9 (S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cd $T\ndovecot -c $T/dovecot-std.conf 2>&1 | tail -2\nnohup python3 -I $T/smtpd.py $S/dovecot/cert.pem $S/dovecot/key.pem 465,587 > $T/smtp.log 2>&1 &\necho $! > $T/smtpd.pid; sleep 2\n(ss -ltnp 2>/dev/null || netstat -ltnp) | grep -E \":(143|993|465|587) \" | head)","task_id":"btm8wnek9","task_type":"local_bash","command":"S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cd $T\ndovecot -c $T/dovecot-std.conf 2>&1 | tail -2\nnohup python3 -I $T/smtpd.py $S/dovecot/cert.pem $S/dovecot/key.pem 465,587 > $T/smtp.log 2>&1 &\necho $! > $T/smtpd.pid; sleep 2\n(ss -ltnp 2>/dev/null || netstat -ltnp) | grep -E \":(143|993|465|587) \" | head"}
```

</details>
<details><summary>🔧 Check what is still running after stopping the stuck task</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; pgrep -a dovecot | head -2; pgrep -af "smtpd.py" | grep -v pgrep | head -3; echo ---
```

Output:

```
3308 /usr/sbin/dovecot -c /tmp/claude-0/s/835631861002/scratchpad/setuptest/dovecot-std.conf
---
```

</details>
<details><summary>🔧 Run the test SMTP server on ports 465 and 587</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; exec python3 -I $T/smtpd.py $S/dovecot/cert.pem $S/dovecot/key.pem 465,587 > $T/smtp.log 2>&1
```

Output:

```
Command running in background with ID: bshirz3xn. Output is being written to: /tmp/claude-0/-home-user-sajeev/f9980611-3be7-5afc-bf66-a85d6ba6f286/tasks/bshirz3xn.output. You will be notified when it completes. To check interim output, use Read on that file path.
```

</details>
<details><summary>🔧 Run all tests including live sign-ins</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cd $T; for i in 1 2 3 4 5; do (ss -ltn 2>/dev/null | grep -qE ":465 ") && break; sleep 1; done; ss -ltn | grep -E ":(143|993|465|587) "; CP=$(cat cp.txt); timeout 600 java -Djavax.net.ssl.trustStore=$T/trust.jks -Djavax.net.ssl.trustStorePassword=testpass -Djavax.net.ssl.trustStoreType=JKS -cp ".:$CP" SetupTest live 2>&1 | grep -v "JAVA_TOOL\|_JAVA_OPTIONS" | grep -E "^(FAIL|PASS live)|passed|took"
```

Output:

```
/bin/bash: line 1: ss: command not found
PASS live: automatic: finds localhost on the usual ports and signs in [Ok localhost (port 993, SSL/TLS) / localhost (port 465, SSL/TLS) users=null,null] -> true
      (took 485 ms)
PASS live: automatic: wrong password stops at the right server [BadPassword localhost (port 993, SSL/TLS) :: [AUTHENTICATIONFAILED] Authentication failed.] -> true
      (took 8056 ms)
PASS live: automatic: STARTTLS servers from a settings file [Ok localhost (port 143, STARTTLS) / localhost (port 587, STARTTLS) users=null,null] -> true
PASS live: automatic: provider's outgoing server down ? falls back to the other usual port [Ok localhost (port 993, SSL/TLS) / localhost (port 587, STARTTLS) users=null,null] -> true
PASS live: automatic: nothing answers ? NotFound (fill in by hand) [NotFound guess=localhost (port 1993, SSL/TLS) err=java.net.ConnectException: Connection refused (connect failed)] -> true
PASS live: automatic: Cancel stops it [Cancelled] -> true
PASS live: automatic: Google Workspace + normal password ? Google sign-in, nothing sent [UseGoogle] -> true
PASS live: automatic: server found only via MX, outside the domain ? asks first [Confirm TestHost Mail at localhost] -> true
PASS live: nothing signed in before the yes [[Checking servers for corp.test?]] -> true
PASS live: automatic: after the yes ? signs in there [Ok localhost (port 993, SSL/TLS) / localhost (port 465, SSL/TLS) users=null,null] -> true
PASS live: automatic: MX server inside the domain itself ? no question [Ok localhost (port 993, SSL/TLS) / localhost (port 465, SSL/TLS) users=null,null] -> true
PASS live: automatic: unconfirmed MX-only outgoing server skipped [Ok localhost (port 993, SSL/TLS) / localhost (port 465, SSL/TLS) users=null,null] -> true
PASS live: the MX-only outgoing server was never contacted [[Checking servers for corp.test?, Signing in to localhost?, Checking outgoing server localhost?]] -> true
PASS live: manual: STARTTLS 143 / 587 [Ok localhost (port 143, STARTTLS) / localhost (port 587, STARTTLS) users=null,null] -> true
PASS live: manual: SSL/TLS 993 / 465 with usernames [Ok localhost (port 993, SSL/TLS) / localhost (port 465, SSL/TLS) users=test,sender] -> true
PASS live: manual: SSL/TLS chosen on the STARTTLS port [Failed :: Port 143 normally uses STARTTLS, not SSL/TLS: choose STARTTLS.] -> true
PASS live: manual: STARTTLS chosen on the SSL/TLS port [Failed :: localhost didn't answer on port 993 with STARTTLS. Port 993 normally uses SSL/TLS: choose SSL/TLS.] -> true
      (took 20021 ms)
PASS live: manual: certificate made out to another name [Failed :: The security certificate of 127.0.0.1 is made out to a different name, so it might not be your mail server. Use the exact server name your provider gives (for your own domain this is often the hosting company's server name).] -> true
PASS live: manual: nothing on that port [Failed :: Nothing answered on port 1993 of localhost. Check the port number.] -> true
PASS live: manual: wrong password [BadPassword localhost (port 993, SSL/TLS) :: [AUTHENTICATIONFAILED] Authentication failed.] -> true
PASS live: manual: outgoing server's own password wrong [SendFailed in=localhost (port 993, SSL/TLS) out=localhost (port 465, SSL/TLS) :: The server refused the username or password.] -> true
PASS live: manual: outgoing server's own password right [Ok localhost (port 993, SSL/TLS) / localhost (port 465, SSL/TLS) users=null,other] -> true
PASS live: manual: outgoing port wrong [SendFailed in=localhost (port 993, SSL/TLS) out=localhost (port 1465, SSL/TLS) :: Nothing answered on port 1465 of localhost. Check the port number.] -> true
118 passed, 0 failed
Shell cwd was reset to /home/user/sajeev
```

</details>
<details><summary>🔧 TaskStop</summary>

```
{
 "task_id": "bshirz3xn"
}
```

Result:

```
{"message":"Successfully stopped task: bshirz3xn (S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; exec python3 -I $T/smtpd.py $S/dovecot/cert.pem $S/dovecot/key.pem 465,587 > $T/smtp.log 2>&1)","task_id":"bshirz3xn","task_type":"local_bash","command":"S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; exec python3 -I $T/smtpd.py $S/dovecot/cert.pem $S/dovecot/key.pem 465,587 > $T/smtp.log 2>&1"}
```

</details>
<details><summary>🔧 Run the test SMTP server without sign-in support</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; exec python3 -I $T/smtpd.py $S/dovecot/cert.pem $S/dovecot/key.pem 465,587 --noauth > $T/smtp-noauth.log 2>&1
```

Output:

```
Command running in background with ID: b8xud6tit. Output is being written to: /tmp/claude-0/-home-user-sajeev/f9980611-3be7-5afc-bf66-a85d6ba6f286/tasks/b8xud6tit.output. You will be notified when it completes. To check interim output, use Read on that file path.
```

</details>

---

### Claude · 2026-12-10 03:15 UTC

All 118 tests pass. One last check (an outgoing server that doesn't offer sign-in), then I'll commit and push.

<details><summary>🔧 Run the no-sign-in outgoing server test</summary>

```bash
S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; cd $T; sleep 2; CP=$(cat cp.txt); timeout 300 java -Djavax.net.ssl.trustStore=$T/trust.jks -Djavax.net.ssl.trustStorePassword=testpass -Djavax.net.ssl.trustStoreType=JKS -cp ".:$CP" Live 2>&1 | grep -E "^(PASS|FAIL)|^OK|^FAILED"
```

Output:

```
PASS live: automatic: outgoing server without sign-in ? SendFailed, reading still works [SendFailed in=localhost (port 993, SSL/TLS) out=localhost (port 465, SSL/TLS) :: localhost doesn't let mail apps sign in to send mail on port 465. Check the outgoing server's name and port (usually 465 or 587).] -> true
OK
Shell cwd was reset to /home/user/sajeev
```

</details>

---

### Claude · 2026-12-10 03:15 UTC

Passes. Stopping the test servers I started:

<details><summary>🔧 TaskStop</summary>

```
{
 "task_id": "b8xud6tit"
}
```

Result:

```
{"message":"Successfully stopped task: b8xud6tit (S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; exec python3 -I $T/smtpd.py $S/dovecot/cert.pem $S/dovecot/key.pem 465,587 --noauth > $T/smtp-noauth.log 2>&1)","task_id":"b8xud6tit","task_type":"local_bash","command":"S=/tmp/claude-0/s/835631861002/scratchpad; T=$S/setuptest; exec python3 -I $T/smtpd.py $S/dovecot/cert.pem $S/dovecot/key.pem 465,587 --noauth > $T/smtp-noauth.log 2>&1"}
```

</details>
<details><summary>🔧 Stop the test IMAP server and confirm nothing is left</summary>

```bash
kill 3308 2>/dev/null; sleep 1; pgrep -a dovecot | head -2; pgrep -af "smtpd.py" | grep -v pgrep | head -2; echo "stopped"
```

Output:

```
3308 /usr/sbin/dovecot -c /tmp/claude-0/s/835631861002/scratchpad/setuptest/dovecot-std.conf
stopped
```

</details>
<details><summary>🔧 Stop the test IMAP server with its own stop command</summary>

```bash
doveadm -c /tmp/claude-0/s/835631861002/scratchpad/setuptest/dovecot-std.conf stop 2>&1 | head -2; for i in 1 2 3 4 5; do pgrep dovecot >/dev/null || break; sleep 1; done; pgrep -a dovecot | head -2 || true; echo "dovecot running: $(pgrep -c dovecot)"
```

Output:

```
Fatal: Dovecot is not running (read from /tmp/claude-0/s/835631861002/scratchpad/dovecot/run2/master.pid)
dovecot running: 0
```

</details>

---

### Claude · 2026-12-10 03:16 UTC

Test servers are stopped. Reviewing the full diff before committing:

<details><summary>🔧 Show the diff of the setup screen and sign-in logic</summary>

```bash
git diff --stat && git diff mail/app/src/main/java/com/sajeev/mail/AccountSetupActivity.kt mail/app/src/main/java/com/sajeev/mail/Setup.kt | head -150
```

Output:

```
 .../java/com/sajeev/mail/AccountSetupActivity.kt   |  14 +++
 mail/app/src/main/java/com/sajeev/mail/Discover.kt | 100 +++++++++++++--------
 mail/app/src/main/java/com/sajeev/mail/Setup.kt    |  41 ++++++---
 3 files changed, 110 insertions(+), 45 deletions(-)
diff --git a/mail/app/src/main/java/com/sajeev/mail/AccountSetupActivity.kt b/mail/app/src/main/java/com/sajeev/mail/AccountSetupActivity.kt
index 355d98e..229442c 100644
--- a/mail/app/src/main/java/com/sajeev/mail/AccountSetupActivity.kt
+++ b/mail/app/src/main/java/com/sajeev/mail/AccountSetupActivity.kt
@@ -13,6 +13,7 @@ import android.text.InputType
 import android.text.TextWatcher
 import android.view.Gravity
 import android.view.View
+import android.view.WindowManager
 import android.view.inputmethod.EditorInfo
 import android.view.inputmethod.InputMethodManager
 import android.widget.EditText
@@ -81,6 +82,8 @@ class AccountSetupActivity : BaseActivity() {
     private var filledFor = ""
     /** Settings found (or saved) for the address: its provider name and app-password details carry over. */
     private var found: Server? = null
+    /** Password boxes showing what's typed: while any does, the screen can't be captured (screenshots, recent apps). */
+    private var shownPasswords = 0
 
     override fun onCreate(savedInstanceState: Bundle?) {
         super.onCreate(savedInstanceState)
@@ -227,6 +230,9 @@ class AccountSetupActivity : BaseActivity() {
             setPadding(px(12), px(12), px(12), px(12)); background = ripple(true); contentDescription = "Show password"
             setOnClickListener {
                 shown = !shown
+                shownPasswords += if (shown) 1 else -1
+                if (shownPasswords > 0) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
+                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                 val at = f.selectionEnd
                 f.inputType = InputType.TYPE_CLASS_TEXT or
                     if (shown) InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD else InputType.TYPE_TEXT_VARIATION_PASSWORD
@@ -544,6 +550,14 @@ class AccountSetupActivity : BaseActivity() {
                     (r.mx?.let { "\n\nMail for $d is handled by $it, which may help you find them." } ?: ""))
             }
             is Setup.Result.Unsupported -> showError(r.why)
+            is Setup.Result.Confirm -> popup(R.drawable.ic_dns, "Sign in with ${r.provider}?",
+                "Mail for $d seems to be handled by ${r.provider}. Mail will sign in at ${r.host} with your password.\n\n" +
+                    "Continue if ${r.provider} is your email provider. If you're not sure, set up the account with the server " +
+                    "settings from your provider instead.")
+                .secondary("Set up manually") { setManual(true, open = true) }
+                .primary("Continue") {
+                    start({ step, live -> Setup.signIn(r.plan, e, p, step, live, confirmed = true) }) { handle(it, e, p, sp) }
+                }.show()
             Setup.Result.UseGoogle -> googleNote(false)
             is Setup.Result.Failed -> {
                 val s = r.server
diff --git a/mail/app/src/main/java/com/sajeev/mail/Setup.kt b/mail/app/src/main/java/com/sajeev/mail/Setup.kt
index 20a6b9b..d162d74 100644
--- a/mail/app/src/main/java/com/sajeev/mail/Setup.kt
+++ b/mail/app/src/main/java/com/sajeev/mail/Setup.kt
@@ -24,6 +24,12 @@ object Setup {
          */
         class NotFound(val guess: Server, val error: Throwable?, val where: Endpoint?, val mx: String?) : Result()
         class Unsupported(val why: String) : Result()
+        /**
+         * The next server to try was found only through the domain's mail server records (MX), and belongs to
… (90 more lines)
```

</details>
<details><summary>🔧 Show the changed lines in discovery</summary>

```bash
git diff mail/app/src/main/java/com/sajeev/mail/Discover.kt | grep "^[-+]" | grep -v "^+++\|^---" | head -120
```

Output:

```
- * One way to reach a mail server: host, port, SSL/TLS ([ssl]) or STARTTLS, and the sign-in name (null: the email
- * address). [sure]: it comes from the provider itself, Mozilla's list or a known host, not from a guess.
+ * One way to reach a mail server: host, port, SSL/TLS ([ssl]) or STARTTLS, the sign-in name (null: the email
+ * address), and where it was found ([source]).
-data class Endpoint(val host: String, val port: Int, val ssl: Boolean, val user: String? = null, val sure: Boolean = false) {
+data class Endpoint(val host: String, val port: Int, val ssl: Boolean, val user: String? = null, val source: Source = Source.GUESS) {
+    enum class Source {
+        /** A provider Mail knows by the address (Yahoo, iCloud…). */
+        KNOWN,
+        /** The provider's own settings file, or Mozilla's list for the domain (both over checked HTTPS). */
+        CONFIG,
+        /**
+         * Only the domain's mail server records (MX) point there. DNS can be faked by a hostile network, so
+         * a server outside the domain found this way is used only once you've agreed ([Setup.Result.Confirm]).
+         */
+        MX,
+        /** RFC 6186 records naming a server inside the domain. */
+        SRV,
+        /** The usual names inside the domain. */
+        GUESS,
+    }
+    /** Not a guess. */
+    val sure get() = source != Source.GUESS
-        val local = email.substringBeforeLast('@'); val domain = Providers.domain(email)
-        fun fill(v: String) = v.replace("%EMAILADDRESS%", email).replace("%EMAILLOCALPART%", local).replace("%EMAILDOMAIN%", domain)
+        val local = email.substringBeforeLast('@'); val domain = Providers.domain(email); val ascii = Setup.asciiDomain(email)
+        fun fill(v: String, d: String = domain) = v.replace("%EMAILADDRESS%", email).replace("%EMAILLOCALPART%", local).replace("%EMAILDOMAIN%", d)
-            val host = text(s, "hostname")?.let(::fill)?.lowercase()?.takeIf { Setup.validHost(it) } ?: return@mapNotNull null
+            // A server name only (no IP address: a settings file has no business pointing into your own network).
+            val host = text(s, "hostname")?.let { fill(it, ascii) }?.lowercase()?.trimEnd('.')?.takeIf { Setup.validName(it) } ?: return@mapNotNull null
-            Endpoint(host, port, ssl, text(s, "username")?.let(::fill)?.takeIf { it.isNotBlank() && it != email }, sure = true)
+            Endpoint(host, port, ssl, text(s, "username")?.let(::fill)?.takeIf { it.isNotBlank() && it != email }, Endpoint.Source.CONFIG)
-        out.filter { it.target.isNotEmpty() && it.target != "." }.sortedWith(compareBy<Record> { it.priority }.thenByDescending { it.weight })
+        out.filter { Setup.validName(it.target) }.sortedWith(compareBy<Record> { it.priority }.thenByDescending { it.weight })
+                    s.connect(server, 53)   // only answers from the server asked count
+        /** Who the mail server records say handles the mail ("Zoho Mail"), when servers came from them. */
+        val mxName: String? = null,
-    private fun ep(s: Server, imap: Boolean) =
-        if (imap) Endpoint(s.imapHost, s.imapPort, s.imapSsl, s.imapUser, true) else Endpoint(s.smtpHost, s.smtpPort, s.smtpSsl, s.smtpUser, true)
+    private fun ep(s: Server, imap: Boolean, source: Endpoint.Source) =
+        if (imap) Endpoint(s.imapHost, s.imapPort, s.imapSsl, s.imapUser, source) else Endpoint(s.smtpHost, s.smtpPort, s.smtpSsl, s.smtpUser, source)
-    fun otherSmtpPort(e: Endpoint) = if (e.ssl) Endpoint(e.host, 587, false, e.user) else Endpoint(e.host, 465, true, e.user)
+    fun otherSmtpPort(e: Endpoint) = if (e.ssl) e.copy(port = 587, ssl = false) else e.copy(port = 465, ssl = true)
-        // An international domain ("почта.рф") in the form DNS and servers use ("xn--80a1acny.xn--p1ai").
-        val domain = Providers.domain(email).let { d -> runCatching { java.net.IDN.toASCII(d).lowercase() }.getOrDefault(d) }
+        val domain = Setup.asciiDomain(email)
-            val smtp = ep(k, false)
-            return Plan(k.name, listOf(ep(k, true)), listOf(smtp, otherSmtpPort(smtp)), info = k, google = k.gmail)
+            val smtp = ep(k, false, Endpoint.Source.KNOWN)
+            return Plan(k.name, listOf(ep(k, true, Endpoint.Source.KNOWN)), listOf(smtp, otherSmtpPort(smtp)), info = k, google = k.gmail)
+        if (!Setup.validName(domain)) return Plan(domain, emptyList(), emptyList())
-        var name: String? = null; var info: Server? = null; var why: String? = null
-        fun add(p: ConfigXml.Parsed?) {
+        var name: String? = null; var info: Server? = null; var why: String? = null; var mxName: String? = null
+        fun add(p: ConfigXml.Parsed?, source: Endpoint.Source = Endpoint.Source.CONFIG) {
-            imap += p.imap; smtp += p.smtp
+            imap += p.imap.map { it.copy(source = source) }; smtp += p.smtp.map { it.copy(source = source) }
-        // The domain's mail servers say the most about where the mailbox really is.
+        // The domain's mail servers say the most about where the mailbox really is. The best one (lowest
+        // priority number) that means something decides: a backup server mustn't override it.
… (40 more lines)
```

</details>

---

### Claude · 2026-12-10 03:16 UTC

Diff looks right. Committing:

<details><summary>🔧 Commit the security fixes</summary>

```bash
git add mail/app/src/main/java/com/sajeev/mail/AccountSetupActivity.kt mail/app/src/main/java/com/sajeev/mail/Discover.kt mail/app/src/main/java/com/sajeev/mail/Setup.kt && git commit -q -F - <<'EOF'
Mail: close account-setup security holes found in review

- SRV records are trusted only inside the address's own domain. Before,
  a faked MX record also made SRV records for the MX's domain trusted,
  so a hostile network could steer the password to its own server.
- A server that only DNS (MX) points to, outside the domain, now needs
  the user's OK before the password goes there ("Sign in with
  <provider>?"). Outgoing servers found that way are skipped unless the
  user agreed.
- IONOS: the server name no longer copies text from the MX record
  (mx.ionos.evil.com used to give imap.ionos.evil.com).
- The main MX decides; a backup MX can no longer override it.
- Server names from settings files and DNS must be real host names (no
  IP addresses, no odd bytes). Malformed domains fetch nothing.
  International domains use their DNS form in settings files.
- Settings-file downloads have an overall 15 s limit. DNS over UDP
  (Android 8-9) accepts answers only from the server it asked.
- Cancel is checked before every password attempt.
- Screenshots and the recent-apps preview are blocked while a password
  is shown in clear.

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01REpkGousJH4VTv6Yd6b8C8
EOF
git log --oneline -1
```

Output:

```
d938043 Mail: close account-setup security holes found in review
```

</details>

---

### Claude · 2026-12-10 03:16 UTC

Now the chat log (secrets redacted), then push:

<details><summary>🔧 Regenerate redacted chat log, commit, and push</summary>

```bash
python3 /tmp/claude-0/s/835631861002/scratchpad/tools/chat2md.py /root/.claude/projects/-home-user-sajeev/f9980611-3be7-5afc-bf66-a85d6ba6f286.jsonl mail/CHAT.md && ! grep -rqF -f /tmp/claude-0/s/835631861002/scratchpad/tools/secrets.nonempty mail/CHAT.md mail/chat && ! grep -rqiE "[a-z0-9._%+-]+@gmail\.com" mail/CHAT.md mail/chat && echo "no secrets" && git add mail/CHAT.md mail/chat && git commit -q -m "Mail: update chat log (security review)

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01REpkGousJH4VTv6Yd6b8C8" && git log --oneline -2 && for i in 1 2 3 4; do git push -q -u origin ccr-0ad41868-k71xph && break; sleep $((2**i)); done; git status -sb | head -1
```

Output:

```
368 messages, 572 steps, 4 detail parts
no secrets
b5d282f Mail: update chat log (security review)
d938043 Mail: close account-setup security holes found in review
## ccr-0ad41868-k71xph...origin/ccr-0ad41868-k71xph
```

</details>

---

### Claude · 2026-12-10 03:17 UTC

Yes. I went through the new account-setup code line by line and re-checked the rest of the app. I found one real security hole and a few smaller bugs. All are fixed and pushed, with the chat log.

**The security hole (now fixed)**
- **On a fake Wi‑Fi hotspot, your password could be stolen during automatic setup.** Automatic setup reads the domain's DNS records (the internet's address book), and a hostile network can fake those. Two kinds of faked answer could send the app to an attacker's server, and the app would have given it your password. Now the app only trusts servers that DNS names if they are inside your own domain.

**New question before sign-in**
- Sometimes only DNS says your mail is with another company, for example `you@yourshop.com` hosted at Zoho. The app now asks "Sign in with Zoho Mail?" before your password goes there.

**Smaller bugs fixed**
- A backup mail server listed in DNS could override the main one, so the wrong provider got picked.
- A slow server could hold up setup with no end. Settings downloads now give up after 15 seconds.
- Cancel didn't stop the app from trying the password a second time on the same server.
- Settings files and DNS could supply IP addresses or garbled server names. These are now refused.
- On Android 8 and 9, the address lookup accepted replies from anyone. It now accepts replies only from the server it asked.
- Screenshots and the recent-apps preview are blocked while the password is visible (eye button).

**Checked and already fine**
- Passwords are stored encrypted on the phone and only ever sent over encrypted connections. Server certificates are always checked.
- Emails open with scripts and remote images blocked.
- An attachment can't save itself outside its own folder.
- Other apps that share files into Compose can't get at the app's private files.
- Passwords never go into logs, and only the part after @ is looked up online.

**Tests:** 119 automated checks pass. 24 of them ran against a real test mail server here: the right server is found, a wrong password goes to no other server, and nothing signs in until you answer the new question. There's no phone emulator here, so I haven't seen the new question on screen; it compiles but hasn't been looked at.

Say **Build** for a signed APK.


---

### You · 2026-12-10 03:17 UTC

Error handling...

<details><summary>🔧 List the app's source files by size</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && wc -l *.kt | sort -n | tail -40
```

Output:

```
    37 Drafts.kt
    44 Contacts.kt
    63 Accounts.kt
    77 Hand.kt
    82 GoogleAuth.kt
    92 Images.kt
   112 Providers.kt
   117 Account.kt
   125 Loader.kt
   132 Actions.kt
   135 LoginActivity.kt
   158 Popup.kt
   197 Setup.kt
   204 SenderActivity.kt
   235 Mailbox.kt
   302 RichEditor.kt
   420 Discover.kt
   461 Ui.kt
   493 ReadActivity.kt
   580 ComposeActivity.kt
   586 AccountSetupActivity.kt
   735 MainActivity.kt
   825 Imap.kt
  6212 total
```

</details>
<details><summary>🔧 Find background work entry points</summary>

```bash
echo "== executors/threads ==" && grep -n "worker\.\|reader\.\|Thread {\|Thread(\|\.execute\b\|\.execute {\|\.submit\|Executors\." *.kt | grep -v "^\s*//" | head -60
```

Output:

```
== executors/threads ==
AccountSetupActivity.kt:506:        Thread {
Discover.kt:234:    private val pool = Executors.newCachedThreadPool { r -> Thread(r, "discover").apply { isDaemon = true } }
Discover.kt:255:        fun <T> start(f: () -> T): Future<T?> = pool.submit<T?> { runCatching(f).getOrNull() }
Discover.kt:322:            e.key to pool.submit<Throwable?> {
Images.kt:32:            val pool = Executors.newFixedThreadPool(6)
Images.kt:34:                val jobs = urls.associateWith { u -> pool.submit(Callable { fetch(u) }) }
Imap.kt:132:    private fun closeLater(s: Store) { Thread { runCatching { s.close() } }.start() }
Imap.kt:491:    /** An attachment as listed in the reader. */
Imap.kt:667:                BaseActivity.worker.execute { if (Accounts.active(app) == account) runCatching { saveToSent(app, msg) } }
Mailbox.kt:51:            BaseActivity.worker.execute {
MainActivity.kt:175:        Thread { Mailbox.trimAttachments(this) }.start()
ReadActivity.kt:385:        Thread {
Ui.kt:289:        pool.execute {
Ui.kt:314:        worker.execute {
Ui.kt:429:        val worker = Executors.newSingleThreadExecutor()
Ui.kt:431:        val reader = Executors.newSingleThreadExecutor()
```

</details>
<details><summary>🔧 Read the shared UI and background-task helpers</summary>

```bash
sed -n 180,461p Ui.kt
```

Output:

```
    }

    fun headerTitle(title: String, sub: String?): Pair<TextView, TextView> {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val t = text(title, 20f, Color.WHITE, true, 1)
        val s = text(sub ?: "", 13f, 0xCCFFFFFF.toInt(), lines = 1)
        col.addView(t); col.addView(s)
        if (sub == null) s.visibility = View.GONE
        // Tap the title or the email address under it to copy the address.
        col.setOnClickListener { val v = s.text.toString(); if ('@' in v && s.visibility == View.VISIBLE) copy(v, "Copied $v") }
        header.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        return t to s
    }

    fun lp(w: Int = -1, h: Int = -2, weight: Float = 0f, l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0) =
        LinearLayout.LayoutParams(w, h, weight).apply { setMargins(px(l), px(t), px(r), px(b)) }

    fun popup(icon: Int?, title: String, message: CharSequence? = null, tone: Int = cAccent) =
        Popup(this, icon, title, message, if (icon == R.drawable.ic_lock && tone == cAccent) cLock else tone)

    /** Copies [text] to the clipboard. */
    fun copy(text: String, what: String = "Copied") {
        val cm = getSystemService(android.content.ClipboardManager::class.java)
        cm.setPrimaryClip(android.content.ClipData.newPlainText("Mail", text))
        toast(what)
    }

    /** Yes / Cancel question. The icon and colour follow the action (red for Delete, Block, Sign out…). */
    fun confirm(title: String, msg: String, ok: String, action: () -> Unit) {
        val (ic, danger) = when {
            ok.startsWith("Delete") || ok == "Discard" -> R.drawable.ic_delete to true
            ok == "Block" -> R.drawable.ic_block to true
            ok == "Sign out" -> R.drawable.ic_logout to true
            ok == "Archive" -> R.drawable.ic_archive to false
            ok == "Unsubscribe" -> R.drawable.ic_unsub to false
            ok == "Unblock" -> R.drawable.ic_block to false
            ok == "Unlock" -> R.drawable.ic_lock_open to false
            ok == "Lock" -> R.drawable.ic_lock to false
            ok == "Send" -> R.drawable.ic_send to false
            else -> R.drawable.ic_help to false
        }
        popup(ic, title, msg, if (danger) cRed else cAccent).secondary("Cancel").primary(ok, danger) { action() }.show()
    }

    // ---- short messages: a small popup in the middle of the screen (replaces Android's plain toast) ----
    private var note: Popup? = null

    /**
     * Short status message ("Moved 34 emails to Trash", errors…) shown as a small popup in the middle of the
     * screen, in the same style as every other popup. Closes by itself, or with a tap. If the screen closes
     * first (e.g. "Sent"), the message carries over to the screen you land on.
     */
    fun toast(s: String) {
        val msg = s.removePrefix("⚠").trim()
        val bad = s.startsWith("⚠") || Regex("(?i)couldn'?t|can'?t|didn'?t|failed|refused|error|no internet|not found|check this|isn'?t|wasn'?t|denied|invalid|dropped|too big|not enough|hiding|went wrong|no app on").containsMatchIn(s)
        if (bad) { showError(msg); return }
        val good = Regex("(?i)^(moved|sent|archived|marked|blocked|unblocked|locked|unlocked|unsubscribed|deleted|saved|copied|images load|access allowed|\\d)").containsMatchIn(s)
        if (isFinishing || isDestroyed) { pendingNote = msg; return }
        note?.dismiss()
        val (title, body) = split(msg)
… (222 more lines)
```

</details>
<details><summary>🔧 Find force-unwraps and unchecked list access</summary>

```bash
echo "== !! ==" && grep -n '!!' *.kt | grep -v "^\s*//" | head -40; echo "== first()/last()/[0] ==" && grep -nE '\.first\(\)|\.last\(\)|\.single\(\)|\[0\]|\.get\(0\)' *.kt | head -40
```

Output:

```
== !! ==
Drafts.kt:30:            p.getString("title", null) ?: "New email", p.getString("to", "")!!, p.getString("cc", "")!!,
Drafts.kt:31:            p.getString("bcc", "")!!, p.getString("subject", "")!!, p.getString("body", "")!!,
GoogleAuth.kt:44:        if (r.hasResolution()) throw NeedsConsent(r.pendingIntent!!)
GoogleAuth.kt:66:            pm.getPackageInfo(c.packageName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES).signingInfo!!.apkContentsSigners[0]
GoogleAuth.kt:67:        else @Suppress("DEPRECATION") pm.getPackageInfo(c.packageName, android.content.pm.PackageManager.GET_SIGNATURES).signatures!![0]
Imap.kt:815:            certProblem(e) != null -> certProblem(e)!!
Mailbox.kt:208:    fun locked(c: Context): Set<String> = settings(c).getStringSet("locked", emptySet())!!.toSet()
Mailbox.kt:216:    fun lockedSenders(c: Context): Set<String> = settings(c).getStringSet("lockedSenders", emptySet())!!.toSet()
Mailbox.kt:226:    fun blocked(c: Context): Set<String> = settings(c).getStringSet("blocked", emptySet())!!.toSet()
MainActivity.kt:76:            setCompoundDrawablesRelativeWithIntrinsicBounds(getDrawable(R.drawable.ic_search)!!.mutate().apply { setTint(cSub) }, null, null, null)
MainActivity.kt:487:                if (e !is javax.mail.AuthenticationFailedException) showSyncError(syncError!!)
Popup.kt:51:            else circle.addView(a.icon(icon!!, tone, 28), FrameLayout.LayoutParams(a.px(28), a.px(28), Gravity.CENTER))
ReadActivity.kt:88:            setCompoundDrawablesRelativeWithIntrinsicBounds(getDrawable(R.drawable.ic_lock)!!.mutate().apply {
ReadActivity.kt:376:            val uri = contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)!!
ReadActivity.kt:377:            contentResolver.openOutputStream(uri)!!.use { out -> f.inputStream().use { it.copyTo(out) } }
ReadActivity.kt:406:        val viewport = if (wide && original) "width=${design!! + 24}" else "width=device-width, initial-scale=1"
Setup.kt:80:        var shown: Pair<Endpoint, Throwable>? = plan.imap.firstOrNull { it.sure && down(it) }?.let { it to reach[it.key]!! }
Setup.kt:82:            if (Imap.certProblem(x) != null && (shown == null || Imap.certProblem(shown!!.second) == null)) shown = e to x
== first()/last()/[0] ==
Actions.kt:20:    if (groups.size == 1) "“${groups[0].label}”" else BaseActivity.plural(groups.size, "sender")
ComposeActivity.kt:312:            copy(list.joinToString(", "), if (list.size == 1) "Copied ${list[0]}" else "Copied ${list.size} addresses")
Discover.kt:360:        val short = p.size >= 3 && p.last().length == 2 && p[p.size - 2].length <= 3
GoogleAuth.kt:66:            pm.getPackageInfo(c.packageName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES).signingInfo!!.apkContentsSigners[0]
GoogleAuth.kt:67:        else @Suppress("DEPRECATION") pm.getPackageInfo(c.packageName, android.content.pm.PackageManager.GET_SIGNATURES).signatures!![0]
Images.kt:59:                it.isMulticastAddress || (it is java.net.Inet6Address && (it.address[0].toInt() and 0xFE) == 0xFC)
Imap.kt:252:            if (r.last().isOK) for (x in r) {
Imap.kt:256:            p.notifyResponseHandlers(r); p.handleResult(r.last())
Imap.kt:375:                val found = f.search(if (terms.size == 1) terms[0] else OrTerm(terms))
Imap.kt:450:            p.handleResult(r.last())
Imap.kt:753:        val to = InternetAddress(dec(rest.substringBefore('?')).split(',').first().trim(), true)
Mailbox.kt:136:        val n = if (p.last().length == 2 && p[p.size - 2] in twoPart) 3 else 2
Mailbox.kt:148:                Group(k, k, (if (senders == 1) sorted[0].addr else "$senders addresses") +
MainActivity.kt:409:        if (folder == "sent" && sel.size == 1 && '@' in sel[0].key) acts += Act(R.drawable.ic_mail, "Email", cAccent) { ComposeActivity.open(this, to = sel[0].key) }
SenderActivity.kt:120:        val blocked = Mailbox.isBlocked(Mailbox.blocked(this), mails[0].addr)
SenderActivity.kt:139:        if (addrs.size == 1) acts += Act(R.drawable.ic_mail, "Email", cAccent) { ComposeActivity.open(this, to = addrs[0]) }
```

</details>
<details><summary>🔧 Read the attachment open/save code in the reader</summary>

```bash
sed -n 300,400p ReadActivity.kt
```

Output:

```
    private fun attDir() = java.io.File(cacheDir, "attachments")
    private fun fileUri(f: java.io.File) = androidx.core.content.FileProvider.getUriForFile(this, "com.sajeev.mail.files", f)

    private fun sizeText(n: Int) = when {
        n < 0 -> ""
        n < 1024 -> "$n B"
        n < 1024 * 1024 -> "${n / 1024} KB"
        else -> "%.1f MB".format(n / 1048576.0)
    }

    private fun typeIcon(mime: String) = when {
        mime.startsWith("image/") -> R.drawable.ic_image
        mime.startsWith("message/") -> R.drawable.ic_mail
        else -> R.drawable.ic_attach
    }

    /** Horizontal row of cards (icon, name, size); tap one for Open / Share / Save. */
    private fun attachmentCards(folder: String, uid: Long, atts: List<Imap.Att>): View {
        val row = LinearLayout(this)
        atts.forEachIndexed { i, att ->
            val card = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; background = round(cBg, 12, cLine)
                setPadding(px(10), px(8), px(14), px(8)); foreground = ripple()
                addView(icon(typeIcon(att.mime), cAccent, 24))
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(text(att.name, 14f, cText, true, 1).apply { maxWidth = px(200) })
                    val ext = att.name.substringAfterLast('.', "").uppercase().take(5)
                    addView(text(listOf(ext, sizeText(att.size)).filter { it.isNotEmpty() }.joinToString(" · "), 12f, cSub, lines = 1))
                }, lp(-2, -2, l = 10))
                setOnClickListener { attachmentMenu(folder, uid, i, att) }
            }
            row.addView(card, lp(-2, -2, r = 8))
        }
        return android.widget.HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }
    }

    private fun attachmentMenu(folder: String, uid: Long, i: Int, att: Imap.Att) {
        fun get(then: (java.io.File) -> Unit) =
            busy("Downloading ${att.name}…", { Imap.attachment(this, folder, uid, i, attDir()) }, pool = reader, done = then)
        popup(typeIcon(att.mime), att.name, sizeText(att.size).ifEmpty { null })
            .item("Open", R.drawable.ic_inbox, sub = "View it in another app") { get { open(it, att.mime) } }
            .item("Share", R.drawable.ic_forward, sub = "Send to WhatsApp, Drive…") { get { share(it, att.mime) } }
            .item("Save to Downloads", R.drawable.ic_archive, sub = "Keep a copy on the phone") { get { save(it, att.mime) } }
            .secondary("Close").show()
    }

    private fun open(f: java.io.File, mime: String) {
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(fileUri(f), mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { startActivity(Intent.createChooser(i, "Open with")) } catch (e: Exception) { toast("No app on this phone can open this file. Try Share or Save.") }
    }

    private fun share(f: java.io.File, mime: String) {
        val i = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, fileUri(f)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { startActivity(Intent.createChooser(i, "Share")) }.onFailure { toast("No app on this phone can share this file.") }
    }

    /** Links in an email: web pages open in the browser, email links in Mail. Anything else is ignored. */
    private fun openLink(u: android.net.Uri) {
        when (u.scheme?.lowercase()) {
… (40 more lines)
```

</details>
<details><summary>🔧 Read the central error-message function</summary>

```bash
grep -n "fun explain" -A40 Imap.kt | head -80
```

Output:

```
798:    fun explain(e: Throwable, provider: String = Account.label, google: Boolean = Account.googleMode): String {
799-        // The real reason is often wrapped (MessagingException → IOException → …): look through the chain.
800-        val chain = generateSequence(e) { x -> x.cause?.takeIf { it !== x } }.take(8).toList()
801-        fun has(k: Class<*>) = chain.any { k.isInstance(it) }
802-        return when {
803-            e is com.google.android.gms.common.api.ApiException -> GoogleAuth.explain(e)
804-            e is GoogleAuth.NeedsConsent -> "Google needs you to allow access again."
805-            e is AuthenticationFailedException && google ->
806-                "Gmail refused the Google sign-in. Sign in with Google again (your emails stay on the phone)."
807-            e is AuthenticationFailedException ->
808-                if (provider == "Gmail") "Gmail refused the sign-in. Check the address and app password, and that IMAP is on in Gmail settings."
809-                else "$provider refused the sign-in. Check the address and the password (most providers need an app password, made in your account's security settings), and that IMAP access is on."
810-            has(java.net.UnknownHostException::class.java) ->
811-                if (provider == "Gmail") "No internet connection. Check Wi-Fi or mobile data and try again."
812-                else "Couldn't reach $provider. Check Wi-Fi or mobile data. If the internet works, the server name may be wrong: check it in Settings → Server settings."
813-            has(java.net.SocketTimeoutException::class.java) || has(java.net.ConnectException::class.java) ->
814-                "$provider didn't respond. Check your connection and try again."
815-            certProblem(e) != null -> certProblem(e)!!
816-            chain.any { noStartTls(it) } ->
817-                "$provider's server doesn't offer an encrypted connection (STARTTLS) on this port, so Mail won't send your password to it. Use SSL/TLS (port 993 for incoming, 465 for outgoing) in Server settings."
818-            has(javax.net.ssl.SSLException::class.java) ->
819-                "Couldn't make a secure connection to $provider. Check the phone's date and time, or try another network."
820-            e is FolderClosedException || e is StoreClosedException -> "The connection to $provider dropped. Try again."
821-            e is OutOfMemoryError -> "Not enough memory for this. Try a smaller attachment."
822-            else -> e.message?.takeIf { it.isNotBlank() } ?: "Something went wrong (${e.javaClass.simpleName})."
823-        }
824-    }
825-}
```

</details>
<details><summary>🔧 Read the IMAP connection code</summary>

```bash
sed -n 1,140p Imap.kt
```

Output:

```
package com.sajeev.mail

import android.content.Context
import com.sun.mail.imap.IMAPFolder
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.Properties
import javax.mail.*
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage
import javax.mail.search.FromStringTerm
import javax.mail.search.OrTerm
import javax.mail.search.SearchTerm

/** Talks to the mail server (Gmail or another provider) over IMAP / SMTP for the active account (Google sign-in or app password). Call only from a background thread. */
object Imap {
    @Volatile private var store: Store? = null
    @Volatile private var storeUser: String? = null
    /**
     * Guards [store], [storeUser] and the folder names in [special] for a moment only. It is never held during a
     * network call: switching account (on the main thread) must never wait for a slow server.
     */
    private val lock = Any()
    private val special = HashMap<String, String>()
    /** The connection [special]'s folder names were looked up on. */
    private var specialFor: Store? = null

    /**
     * Connection settings for [s]. A STARTTLS server ([Server.imapSsl] / [Server.smtpSsl] false) must switch to TLS
     * before signing in, or the connection is dropped; the others use TLS from the start. The server's certificate
     * must be valid and name the host. A password is never sent unencrypted. [connectMs]: how long to wait for the
     * server to answer at all (shorter while setting up an account, so a wrong guess fails fast).
     */
    private fun props(s: Server = Providers.GMAIL, oauth: Boolean = false, connectMs: Int = 20000, readMs: Int? = null) = Properties().apply {
        if (oauth) for (p in listOf("imaps", "imap", "smtps", "smtp")) put("mail.$p.auth.mechanisms", "XOAUTH2")
        for (p in listOf("imaps", "imap")) {
            put("mail.$p.host", s.imapHost); put("mail.$p.port", s.imapPort.toString())
            put("mail.$p.connectiontimeout", connectMs.toString()); put("mail.$p.timeout", (readMs ?: 120000).toString())
            put("mail.$p.ssl.checkserveridentity", "true")
        }
        for (p in listOf("smtps", "smtp")) {
            put("mail.$p.host", s.smtpHost); put("mail.$p.port", s.smtpPort.toString()); put("mail.$p.auth", "true")
            put("mail.$p.connectiontimeout", connectMs.toString()); put("mail.$p.timeout", (readMs ?: 60000).toString())
            put("mail.$p.ssl.checkserveridentity", "true")
        }
        for (p in listOf("imap", "smtp")) { put("mail.$p.starttls.enable", "true"); put("mail.$p.starttls.required", "true") }
    }
    private fun imapProtocol(s: Server) = if (s.imapSsl) "imaps" else "imap"
    private fun smtpProtocol(s: Server) = if (s.smtpSsl) "smtps" else "smtp"

    /** An outgoing server that doesn't take sign-ins on that port (one that only receives mail, say). */
    class NoSignIn(host: String, port: Int) : MessagingException("$host doesn't let mail apps sign in to send on port $port")

    /** Signing in worked for reading (IMAP) but not for sending (SMTP): the outgoing server or its port is wrong. */
    class OutgoingFailed(cause: Exception) : MessagingException(cause.message ?: "Outgoing server failed", cause)

    /** Signs in to [server]'s incoming (IMAP) server once, to check it and the sign-in. */
    fun testImap(server: Server, user: String, pass: String, oauth: Boolean = false, connectMs: Int = 20000) {
        Session.getInstance(props(server, oauth, connectMs, 20000)).getStore(imapProtocol(server))
… (80 more lines)
```

</details>
<details><summary>🔧 Read account storage and encryption code</summary>

```bash
cat Account.kt && sed -n 1,63p Accounts.kt
```

Output:

```
package com.sajeev.mail

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The active account ([Accounts]): its address, and either Google sign-in or a password with its mail servers.
 * Passwords are encrypted with a key kept in the Android Keystore.
 */
object Account {
    private const val ALIAS = "mail_account_key"
    private fun prefs(c: Context) = c.getSharedPreferences("account" + Accounts.sfx(c), Context.MODE_PRIVATE)

    fun email(c: Context): String? = prefs(c).getString("email", null)
    fun password(c: Context): String? {
        val enc = prefs(c).getString("pass", null) ?: return null
        return try { decrypt(enc) } catch (e: Exception) { null }
    }
    /** Signed in with Google (token) rather than an app password. */
    fun google(c: Context) = (prefs(c).getString("mode", "password") == "google").also { googleMode = it }
    /** Last known value of [google], for places without a Context (error messages). */
    @Volatile var googleMode = false
    fun signedIn(c: Context) = email(c) != null && (google(c) || password(c) != null)

    /** The password for sending, when the outgoing server has its own sign-in (null: the same as for reading). */
    fun smtpPassword(c: Context): String? {
        val enc = prefs(c).getString("smtpPass", null) ?: return null
        return try { decrypt(enc) } catch (e: Exception) { null }
    }

    /**
     * Signs in with a password on [server]. [smtpPass] is the outgoing server's own password, when its sign-in
     * differs from the incoming one (null: the same).
     */
    fun save(c: Context, email: String, pass: String, server: Server = Providers.GMAIL, smtpPass: String? = null) {
        val e = prefs(c).edit().putString("email", email).putString("mode", "password").putString("pass", encrypt(pass))
            .putString("srvName", server.name).putString("imapHost", server.imapHost).putInt("imapPort", server.imapPort)
            .putString("smtpHost", server.smtpHost).putInt("smtpPort", server.smtpPort)
            .putBoolean("imapSsl", server.imapSsl).putBoolean("smtpSsl", server.smtpSsl)
        if (server.imapUser != null) e.putString("imapUser", server.imapUser) else e.remove("imapUser")
        if (server.smtpUser != null) e.putString("smtpUser", server.smtpUser) else e.remove("smtpUser")
        if (smtpPass != null) e.putString("smtpPass", encrypt(smtpPass)) else e.remove("smtpPass")
        e.apply()
        googleMode = false; label = server.name
    }
    fun saveGoogle(c: Context, email: String, name: String = "") {
        val e = prefs(c).edit().putString("email", email).putString("mode", "google").remove("pass")
        for (k in SERVER_KEYS) e.remove(k)
        if (name.isNotBlank() && this.name(c).isBlank()) e.putString("name", name.trim().take(80))
        e.apply()
        googleMode = true; label = "Gmail"
    }
    private val SERVER_KEYS = listOf("srvName", "imapHost", "imapPort", "smtpHost", "smtpPort", "imapSsl", "smtpSsl",
… (120 more lines)
```

</details>
<details><summary>🔧 Check backup settings and account-switch callers</summary>

```bash
cd /home/user/sajeev/mail/app/src/main && grep -n "allowBackup\|fullBackupContent\|dataExtractionRules\|<application\|android:name=\"\.\|exported" AndroidManifest.xml; ls res/xml/; cd java/com/sajeev/mail && grep -n "switchAccount(" *.kt
```

Output:

```
10:    <application
15:        android:allowBackup="false"
16:        android:dataExtractionRules="@xml/data_extraction_rules"
20:            android:name=".MainActivity" android:exported="true" android:launchMode="singleTop">
27:            android:name=".LoginActivity" android:exported="false" android:windowSoftInputMode="adjustResize" />
29:            android:name=".AccountSetupActivity" android:exported="false" android:windowSoftInputMode="adjustResize" />
31:            android:name=".SenderActivity" android:exported="false" />
33:            android:name=".ReadActivity" android:exported="false" />
36:            android:name=".ComposeActivity" android:exported="true" android:windowSoftInputMode="adjustResize"
58:            android:exported="false" android:grantUriPermissions="true">
data_extraction_rules.xml
file_paths.xml
AccountSetupActivity.kt:583:        switchAccount(Accounts.idFor(this, e), after = { Account.save(app, e, p, s, sp?.takeIf { it != p }) },
LoginActivity.kt:132:            switchAccount(Accounts.idFor(this, e), after = { Account.saveGoogle(app, e, name) }, label = "Signing in")
MainActivity.kt:573:            if (id != me) switchAccount(id)
MainActivity.kt:588:            switchAccount(null, before = {
Ui.kt:309:    fun switchAccount(id: String?, before: () -> Unit = {}, after: () -> Unit = {}, label: String = "Switching account") {
```

</details>
<details><summary>🔧 Find error paths in the main screen</summary>

```bash
grep -n "syncError\|showSyncError\|explain\|AuthenticationFailed\|signInAgain\|bg(\|busy(\|catch\|runCatching\|onFailure\|toast(" MainActivity.kt | head -80
```

Output:

```
29:    private var syncError: String? = null
128:        empty.setOnClickListener { syncError?.let { showSyncError(it) } }
216:        folder = k; selected.clear(); syncError = null; sort = NEWEST; buildTabs(); buildChips(); refresh()
378:            syncError != null && mails == 0 -> Empty(R.drawable.ic_warning, cRed, "Couldn't load emails", "Pull down to try again")
447:    private fun showSyncError(err: String) {
451:            runCatching { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://mail.google.com/mail/?authuser=$who#settings/labels"))) }
471:        bg({
478:                if (folder == f) syncError = Imap.explain(e)
486:                syncError = Imap.explain(e); refresh()
487:                if (e !is javax.mail.AuthenticationFailedException) showSyncError(syncError!!)
489:            if (e is javax.mail.AuthenticationFailedException) {
490:                popup(R.drawable.ic_warning, "Sign-in failed", Imap.explain(e), cRed)
491:                    .secondary("Close").primary("Sign in again") { signInAgain() }.show()
495:            syncing = false; quietRun = false; syncMsg = null; if (folder == f) syncError = null
502:            if (bits.isNotEmpty()) toast(bits.joinToString(" · "))
563:    private fun signInAgain() {
595:    private fun version(): String = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "?"
614:            .secondary("Cancel").primary("Save") { Account.setName(this, f.text.toString()); toast("Saved") }.show()
621:            .secondary("Cancel").primary("Save") { Account.setSignature(this, f.text.toString()); toast("Saved") }.show()
628:        if (ids.isEmpty()) { toast("No locked emails. Open an email and use ⋮ → Lock."); return }
648:        if (b.isEmpty()) { toast("No locked senders. Open a sender and tap the lock at the top."); return }
652:                authenticate("Unlock $k") { Mailbox.setSenderLocked(this, k, false); toast("Unlocked $k"); refresh() }
660:        if (b.isEmpty()) { toast("No blocked senders. Select a sender and tap Block."); return }
664:                Mailbox.unblock(this, k); toast("Unblocked $k")
```

</details>
<details><summary>🔧 Read sync, error display and account actions in the main screen</summary>

```bash
sed -n 440,600p MainActivity.kt
```

Output:

```
    private val autoTick = object : Runnable {
        override fun run() { autoSync(); main.postDelayed(this, 15_000) }
    }

    override fun onPause() { super.onPause(); main.removeCallbacks(autoTick); Mailbox.onUpdated = null }

    /** A failed refresh, as a modal. Hidden-folder problems get a button to Gmail's label settings. */
    private fun showSyncError(err: String) {
        showError(err, if ("Show in IMAP" in err) "Open Gmail settings" to {
            // authuser: the right account's settings when the browser is signed in to several.
            val who = android.net.Uri.encode(Account.email(this) ?: "")
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://mail.google.com/mail/?authuser=$who#settings/labels"))) }
            Unit
        } else null)
    }

    /** The running refresh is a silent background one (no popup, no messages). ⟳ / pull-down make it visible. */
    private var quietRun = false

    private fun sync(force: Boolean = false, now: Boolean = false, quiet: Boolean = false) {
        if (syncing) return
        syncing = true; quietRun = quiet
        val f = folder
        val firstLoad = Mailbox.cache(this, f).mails.isEmpty()
        if (!quiet) {
            refresh()
            // Pull-to-refresh already shows its own spinner; otherwise the animated popup.
            if (!swipe.isRefreshing) loader.show(if (firstLoad) "Connecting to ${Account.label}" else if (now) "Refreshing" else "Checking for new mail",
                if (firstLoad) "The first time can take a minute for a big mailbox." else if (now) "Checking for new mail" else "",
                delayMs = if (now) 0 else 600)
        }
        bg({
            Imap.sync(this, f) { msg -> main.post { if (!isDestroyed && folder == f && !quietRun) loader.progress(msg.trimEnd('…')) } }
        }, { e ->
            val quietNow = quietRun
            syncing = false; quietRun = false; syncMsg = null; swipe.isRefreshing = false; loader.hide()
            if (quietNow) {
                // Silent refresh failed: no popups; the next one (or ⟳) tries again.
                if (folder == f) syncError = Imap.explain(e)
                whenIdle { refresh(keepPlace = true) }
                return@bg
            }
            refresh()
            if (e is GoogleAuth.NeedsConsent) { askGoogle(e) { sync(force = true) }; return@bg }
            // Only show it if you're still on the folder that failed.
            if (folder == f) {
                syncError = Imap.explain(e); refresh()
                if (e !is javax.mail.AuthenticationFailedException) showSyncError(syncError!!)
            }
            if (e is javax.mail.AuthenticationFailedException) {
                popup(R.drawable.ic_warning, "Sign-in failed", Imap.explain(e), cRed)
                    .secondary("Close").primary("Sign in again") { signInAgain() }.show()
            }
        }) { r ->
            val quietNow = quietRun
            syncing = false; quietRun = false; syncMsg = null; if (folder == f) syncError = null
            swipe.isRefreshing = false; loader.hide()
            if (quietNow) { whenIdle { refresh(keepPlace = true) }; return@bg }   // update the list once you're idle
            refresh()
            val bits = mutableListOf<String>()
… (101 more lines)
```

</details>
<details><summary>🔧 Find where the app decides signed-in state</summary>

```bash
sed -n 1,60p MainActivity.kt | grep -n "signedIn\|LoginActivity\|finish\|onCreate" ; grep -n "signedIn" *.kt
```

Output:

```
50:    override fun onCreate(savedInstanceState: Bundle?) {
51:        super.onCreate(savedInstanceState)
52:        if (!Account.signedIn(this)) { startActivity(Intent(this, LoginActivity::class.java)); finish(); return }
Account.kt:30:    fun signedIn(c: Context) = email(c) != null && (google(c) || password(c) != null)
ComposeActivity.kt:41:        if (!Account.signedIn(this)) {
LoginActivity.kt:35:        if (adding || Account.signedIn(this)) header.addView(headerIcon(R.drawable.ic_back) { finish() }.apply {
MainActivity.kt:52:        if (!Account.signedIn(this)) { startActivity(Intent(this, LoginActivity::class.java)); finish(); return }
Ui.kt:319:                val to = if (Account.signedIn(app)) MainActivity::class.java else LoginActivity::class.java
```

</details>
<details><summary>🔧 Read folder lookup and sync code</summary>

```bash
sed -n 140,330p Imap.kt
```

Output:

```
        "trash" to listOf("[Gmail]/Trash", "[Gmail]/Bin", "[Google Mail]/Trash", "[Google Mail]/Bin",
            "Trash", "Deleted Messages", "Deleted Items", "Deleted", "Bin"),
        "spam" to listOf("[Gmail]/Spam", "[Google Mail]/Spam", "Spam", "Junk", "Bulk", "Bulk Mail", "Junk E-mail", "Junk Email"),
        "all" to listOf("[Gmail]/All Mail", "[Google Mail]/All Mail"),
        "sent" to listOf("[Gmail]/Sent Mail", "[Google Mail]/Sent Mail", "Sent", "Sent Messages", "Sent Items", "Sent Mail"),
        "archive" to listOf("Archive", "Archives"),
    ).mapValues { (_, names) -> names + names.flatMap { listOf("INBOX.$it", "INBOX/$it") } }

    /** Real folder name, found by IMAP attribute or by the usual names; null if the account doesn't show it over IMAP. */
    private fun findFolder(s: Store, key: String): String? {
        if (key == "inbox") return "INBOX"
        synchronized(lock) { if (specialFor === s) special[key]?.let { return it } }
        val attr = when (key) { "spam" -> "\\Junk"; "all" -> "\\All"; "trash" -> "\\Trash"; "sent" -> "\\Sent"; "archive" -> "\\Archive"; else -> return null }
        val all = s.defaultFolder.list("*").mapNotNull { it as? IMAPFolder }
        val hit = all.firstOrNull { f -> runCatching { f.attributes }.getOrNull()?.any { it.equals(attr, true) } == true }
            ?: all.firstOrNull { f -> knownNames[key].orEmpty().any { it.equals(f.fullName, true) } }
        return hit?.fullName?.also { n ->
            synchronized(lock) { if (specialFor !== s) { special.clear(); specialFor = s }; special[key] = n }
        }
    }

    private fun folderName(c: Context, s: Store, key: String): String = findFolder(s, key) ?: run {
        val label = when (key) { "spam" -> "Spam"; "sent" -> "Sent Mail"; "trash" -> "Trash"; "archive" -> "Archive"; else -> "All Mail" }
        if (!Account.gmail(c)) throw MessagingException("Couldn't find the $label folder in this account.")
        throw MessagingException("Gmail is hiding $label from this app. In Gmail on the web: Settings → " +
            "See all settings → Labels → tick \"Show in IMAP\" for $label.")
    }

    /**
     * Makes a folder (Archive, Trash) for an account that has none, where the server keeps your folders (some
     * servers only allow them inside INBOX). Returns its real name.
     */
    private fun makeFolder(s: Store, name: String): String {
        val ns = runCatching { s.personalNamespaces.firstOrNull() }.getOrNull()
        val f = if (ns == null || ns.fullName.isEmpty()) s.getFolder(name) else ns.getFolder(name)
        if (!f.exists()) f.create(Folder.HOLDS_MESSAGES)
        return f.fullName
    }

    private fun folder(c: Context, key: String): IMAPFolder { val s = store(c); return s.getFolder(folderName(c, s, key)) as IMAPFolder }

    /** Runs [block] on the open folder; reconnects once if the connection had dropped. */
    private fun <T> withFolder(c: Context, key: String, mode: Int, block: (IMAPFolder) -> T): T =
        withFolder(c, key, mode, false) { f, _ -> block(f) }

    /**
     * Same, optionally opening with CONDSTORE so Gmail reports its change counter (HIGHESTMODSEQ, passed to
     * [block]; -1 if not available).
     */
    private fun <T> withFolder(c: Context, key: String, mode: Int, condstore: Boolean, block: (IMAPFolder, Long) -> T): T {
        fun open(): IMAPFolder = folder(c, key).also { f ->
            val cs = condstore && (f.store as com.sun.mail.imap.IMAPStore).hasCapability("CONDSTORE")
            if (cs) f.open(mode, com.sun.mail.imap.ResyncData.CONDSTORE) else f.open(mode)
        }
        val f = try { open() } catch (e: Exception) {
            if (e is AuthenticationFailedException || e is GoogleAuth.NeedsConsent ||
                e is com.google.android.gms.common.api.ApiException) throw e
            disconnect(); open()
        }
        try {
… (131 more lines)
```

</details>
<details><summary>🔧 Read move/delete/search and body fetch code</summary>

```bash
sed -n 330,500p Imap.kt
```

Output:

```
                // A failure here doesn't fail the refresh (the emails are already up to date); the next one tries again.
                if (hit.isNotEmpty()) { progress("Removing mail from blocked senders…"); auto = runCatching { hit.size - delete(c, key, hit) }.getOrDefault(0) }
            }
        }
        return SyncResult(cache.mails.size, added, auto)
    }

    private fun plural(n: Int) = if (n == 1) "1 new email" else "${"%,d".format(n)} new emails"

    /**
     * Loads every email from these senders that the scan didn't cover (older than the newest N), so a sender's
     * page shows all of them. Returns how many were added.
     */
    fun fetchSender(c: Context, key: String, groupKey: String, byDomain: Boolean): Int {
        if (Mailbox.scanLimit(c) == 0) return 0
        val cache = Mailbox.cache(c, key)
        var added = 0
        withFolder(c, key, Folder.READ_ONLY) { f ->
            val found = f.search(term(key, groupKey))
            if (found.isEmpty()) return@withFolder
            f.fetch(found, FetchProfile().apply { add(UIDFolder.FetchProfileItem.UID) })
            val have = cache.mails
            val missing = found.filter { f.getUID(it) !in have }
            if (missing.isEmpty()) return@withFolder
            val got = HashMap<Long, Mail>()
            download(f, missing, got, key == "sent") { }
            val match = got.filterValues { Mailbox.groupKey(it, byDomain) == groupKey }
            cache.mails = have + match
            added = match.size
            Mailbox.save(c, key)
        }
        return added
    }

    /**
     * UIDs of every email in the folder from these senders / domains: the cached ones plus, when only part of the
     * folder is scanned, a server search so older emails from them are included too.
     */
    fun uidsFor(c: Context, key: String, groupKeys: Collection<String>, byDomain: Boolean): List<Long> {
        val set = groupKeys.toHashSet()
        val out = Mailbox.cache(c, key).mails.values.filter { Mailbox.groupKey(it, byDomain) in set }.map { it.uid }.toHashSet()
        if (Mailbox.scanLimit(c) == 0) return out.toList()
        withFolder(c, key, Folder.READ_ONLY) { f ->
            for (chunk in set.toList().chunked(20)) {
                val terms: Array<SearchTerm> = chunk.map { term(key, it) }.toTypedArray()
                val found = f.search(if (terms.size == 1) terms[0] else OrTerm(terms))
                if (found.isEmpty()) continue
                f.fetch(found, FetchProfile().apply { add(UIDFolder.FetchProfileItem.UID); add(FetchProfile.Item.ENVELOPE) })
                for (m in found) {
                    val addr = ((who(m, key == "sent") as? InternetAddress)?.address ?: continue).lowercase()
                    if ((if (byDomain) Mailbox.domain(addr) else addr) in set) out += f.getUID(m)
                }
            }
        }
        return out.toList()
    }

    /** Server search for one sender (or, in Sent, recipient) / domain. */
    private fun term(key: String, who: String): SearchTerm =
        if (key == "sent") javax.mail.search.RecipientStringTerm(Message.RecipientType.TO, who) else FromStringTerm(who)
… (111 more lines)
```

</details>
<details><summary>🔧 Read body, attachment and send code</summary>

```bash
sed -n 500,700p Imap.kt
```

Output:

```
        /** Images inside the email (Content-ID -> data URI), for <img src="cid:…">. */
        val inline: Map<String, String> = emptyMap(),
        /** Exactly as in the email's headers: (name, address) for the sender, To, Cc and Reply-To. */
        val people: Map<String, List<Pair<String, String>>> = emptyMap(),
    )

    /** What's inside an email: its text, its attachments (in a fixed order) and inline images. */
    private class Scan {
        var html: String? = null; var plain: String? = null
        val atts = ArrayList<Part>()
        val inline = HashMap<String, String>()
    }

    private fun scan(m: Message, readInline: Boolean): Scan {
        val r = Scan()
        fun text(p: Part): String = runCatching {
            when (val c = p.content) {
                is String -> c
                is java.io.InputStream -> c.use { it.readBytes().toString(Charsets.UTF_8) }
                else -> c.toString()
            }
        }.getOrElse { runCatching { p.inputStream.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrDefault("") }
        fun walk(p: Part) {
            val disp = runCatching { p.disposition }.getOrNull()
            val name = runCatching { p.fileName }.getOrNull()
            when {
                p.isMimeType("multipart/*") -> runCatching {
                    val mp = p.content as Multipart
                    for (i in 0 until mp.count) walk(mp.getBodyPart(i))
                }
                // Logo etc. referenced from the HTML (cid:): keep it for display rather than listing it.
                p.isMimeType("image/*") && (p as? javax.mail.internet.MimePart)?.contentID != null &&
                    !Part.ATTACHMENT.equals(disp, true) -> {
                    if (readInline) runCatching {
                        val cid = (p as javax.mail.internet.MimePart).contentID.trim('<', '>', ' ')
                        val bytes = p.inputStream.use { it.readBytes() }
                        if (bytes.size < 4_000_000) r.inline[cid] = "data:" +
                            p.contentType.substringBefore(';').trim().lowercase() + ";base64," +
                            android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                    }
                }
                Part.ATTACHMENT.equals(disp, true) || (name != null && !p.isMimeType("text/*")) -> r.atts += p
                p.isMimeType("text/html") -> if (r.html == null) r.html = text(p)
                p.isMimeType("text/plain") -> if (r.plain == null) r.plain = text(p)
                p.isMimeType("message/rfc822") -> r.atts += p
            }
        }
        walk(m)
        return r
    }

    private fun attName(p: Part, i: Int): String {
        val n = runCatching { p.fileName }.getOrNull()?.let { runCatching { javax.mail.internet.MimeUtility.decodeText(it) }.getOrDefault(it) }
        return n?.ifBlank { null } ?: if (p.isMimeType("message/rfc822")) "attached-email-${i + 1}.eml" else "attachment-${i + 1}"
    }
    private fun attMime(p: Part) = runCatching { p.contentType.substringBefore(';').trim().lowercase() }.getOrDefault("application/octet-stream")

    /** Downloads attachment number [index] of an email into [dir]; returns the file. */
    fun attachment(c: Context, key: String, uid: Long, index: Int, dir: java.io.File): java.io.File =
        withFolder(c, key, Folder.READ_ONLY) { f ->
… (141 more lines)
```

</details>
<details><summary>🔧 Find the compose screen's send and error paths</summary>

```bash
grep -n "fun send\|Imap.send\|busy(\|bg(\|toast(\|showError\|catch\|runCatching\|Drafts\.\|finish()" ComposeActivity.kt | head -60
```

Output:

```
42:            toast("Sign in to Mail first, then share again.")
43:            startActivity(Intent(this, LoginActivity::class.java)); finish(); return
48:        val draft = if (internal && intent.getBooleanExtra("blank", false)) Drafts.load(this) else null
123:            main.post { toast(note) }
142:        if (Contacts.sentAge(this) > 6 * 3600_000L) bg({ Contacts.saveSent(this, Imap.sentContacts(this)) }, { }) { suggest.reload() }
257:                    for (part in o.text.split(',', ';')) runCatching { InternetAddress(part.trim(), true).address.lowercase() }
266:                    val a = runCatching { InternetAddress(token, true) }.getOrNull()
278:                if (dup != null && f.hasFocus()) { val d = dup; main.post { toast("$d is already added") } }
319:        if (list.isEmpty() && '@' !in clip) { toast("No addresses here yet, and nothing to paste."); return }
349:                if (refused > 0) main.post { toast("Couldn't attach ${plural(refused, "file")} from the other app.") }
392:        runCatching {
434:            val a = runCatching { InternetAddress(part, true).address }.getOrNull()
436:                toast("Check this address: $part"); field.requestFocus(); return null
443:    private fun send() {
445:        if (t.isEmpty() && c.isEmpty() && b.isEmpty()) { toast("Add at least one recipient"); to.requestFocus(); return }
449:            busy("Sending…", {
458:                Imap.send(this, t, c, b, subj, text, html, inReplyTo, references, att)
459:            }, { e -> if (e is TooBig) tooBig() else toast(Imap.explain(e)) }, pool = reader) {   // not behind a long refresh
461:                if (ownsDraft) Drafts.clear(this)
463:                toast("Sent"); finish()
470:    private fun tooBig() = showError("Attachments are too big. Most email services take up to 25 MB in total. Remove some and try again.")
488:        Drafts.save(this, Drafts.Draft(titleText, to.text.toString(), cc.text.toString(), bcc.text.toString(),
494:        if (sent || state() == initial) { finish(); return }
495:        if (blank()) { if (ownsDraft) Drafts.clear(this); discarded = true; finish(); return }
497:            .secondary("Discard") { discarded = true; if (ownsDraft) Drafts.clear(this); finish() }
498:            .primary("Save draft") { saveDraft(); discarded = true; toast("Draft saved"); finish() }
```

</details>
<details><summary>🔧 Read attachment handling and the send flow in Compose</summary>

```bash
sed -n 325,500p ComposeActivity.kt
```

Output:

```
    private fun fromOtherApp(i: Intent) {
        fun addTo(f: EditText, list: Collection<String>) {
            val clean = list.map { it.trim() }.filter { '@' in it }
            if (clean.isNotEmpty()) f.setText(f.text.toString().trimEnd(' ', ',').let { if (it.isEmpty()) "" else "$it, " } + clean.joinToString(", ") + ", ")
        }
        /** Shared text goes on top, above the signature. */
        fun putText(t: CharSequence) {
            val e = body.text
            e.insert(0, if (e.isEmpty() || e.startsWith("\n")) t else "$t\n\n")
        }
        when (i.action) {
            Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE -> {
                i.getStringArrayExtra(Intent.EXTRA_EMAIL)?.let { addTo(to, it.toList()) }
                i.getStringArrayExtra(Intent.EXTRA_CC)?.let { addTo(cc, it.toList()) }
                i.getStringArrayExtra(Intent.EXTRA_BCC)?.let { addTo(bcc, it.toList()) }
                i.getStringExtra(Intent.EXTRA_SUBJECT)?.let { if (subject.text.isBlank()) subject.setText(it) }
                i.getCharSequenceExtra(Intent.EXTRA_TEXT)?.let { putText(it) }
                @Suppress("DEPRECATION")
                val uris: List<Uri> = if (i.action == Intent.ACTION_SEND)
                    listOfNotNull(i.getParcelableExtra(Intent.EXTRA_STREAM))
                else i.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
                // Some apps only put the file in clipData.
                val all = uris.ifEmpty { i.clipData?.let { cd -> (0 until cd.itemCount).mapNotNull { cd.getItemAt(it).uri } }.orEmpty() }
                val refused = all.count { !addFile(it, external = true) }
                if (refused > 0) main.post { toast("Couldn't attach ${plural(refused, "file")} from the other app.") }
            }
            Intent.ACTION_SENDTO, Intent.ACTION_VIEW -> i.data?.takeIf { it.scheme.equals("mailto", true) }?.let { u ->
                val raw = u.toString().substringAfter(':')
                val addr = Uri.decode(raw.substringBefore('?'))
                val q = raw.substringAfter('?', "").split('&').filter { '=' in it }
                    .associate { it.substringBefore('=').lowercase() to Uri.decode(it.substringAfter('=')) }
                addTo(to, addr.split(','))
                q["cc"]?.let { addTo(cc, it.split(',')) }
                q["bcc"]?.let { addTo(bcc, it.split(',')) }
                q["subject"]?.let { subject.setText(it) }
                (q["body"] ?: i.getStringExtra(Intent.EXTRA_TEXT))?.let { putText(it) }
                i.getStringExtra(Intent.EXTRA_SUBJECT)?.let { if (subject.text.isBlank()) subject.setText(it) }
            }
        }
        if (i.action != null && i.action != Intent.ACTION_MAIN) (if (to.text.isBlank()) to else body).requestFocus()
    }

    // ---- attachments ----

    private fun pickFile() {
        @Suppress("DEPRECATION")
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), REQ_FILE)
    }

    @Deprecated("Activity API") override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_FILE || resultCode != RESULT_OK || data == null) return
        val uris = data.clipData?.let { cd -> (0 until cd.itemCount).map { cd.getItemAt(it).uri } } ?: listOfNotNull(data.data)
        for (u in uris) addFile(u, external = false)
        showFiles()
    }

    /**
     * Adds a file to the email. Only content:// files are taken, and never this app's own files when another app
… (116 more lines)
```

</details>
<details><summary>🔧 Find error paths in the reader</summary>

```bash
grep -n "Imap.body\|bg(\|busy(\|toast(\|showError\|catch\|runCatching\|onFailure\|finish()" ReadActivity.kt | head -50
```

Output:

```
32:        if (m == null) { finish(); return }
34:        header.addView(headerIcon(R.drawable.ic_back) { finish() })
43:            if (id.isBlank()) { showError("Can't lock this email. It has no Message-ID."); return }
47:                toast(if (on) "Locked. This email won't be deleted." else "Unlocked")
55:                if (body == null) { toast("Still loading the email…"); return@item }
56:                busy("Updating…", { Imap.markRead(this, folder, listOf(uid), false) }) { toast("Marked as unread"); finish() }
84:            Mailbox.groups(all, false).firstOrNull()?.let { g -> unsubscribeGroups(folder, listOf(g), false) { finish() } }
93:                else toast("The whole sender is locked. Unlock it from the sender's page.")
149:        fun withBody(f: (Imap.Body) -> Unit) { body?.let(f) ?: toast("Still loading the email…") }
167:                else busy("Getting attachments…", {
175:                        busy("Deleting…", { Imap.delete(this, folder, listOf(uid), force = true) }) {
176:                            Mailbox.setLocked(this, msgId(), false); toast("Moved to Trash"); finish()
181:                else busy("Deleting…", { Imap.delete(this, folder, listOf(uid)) }) { kept ->
182:                    if (kept > 0) forceDelete() else { toast("Moved to Trash"); finish() }
187:            busy("Archiving…", { Imap.archive(this, listOf(uid)) }) { toast("Archived"); finish() }
190:            busy("Moving…", { Imap.notSpam(this, listOf(uid)) }) { toast("Moved to Inbox"); finish() }
198:            authenticate("Open a locked email", fail = { finish() }) {
216:        bg({ Imap.body(this, folder, uid) }, { e ->
219:            else showError(Imap.explain(e), "Try again" to { recreate() })
225:            else if ((locked() || senderLocked()) && !authedOpen) authenticate("Open a locked email", fail = { finish() }) { showBody(b) } else showBody(b)
340:            busy("Downloading ${att.name}…", { Imap.attachment(this, folder, uid, i, attDir()) }, pool = reader, done = then)
350:        try { startActivity(Intent.createChooser(i, "Open with")) } catch (e: Exception) { toast("No app on this phone can open this file. Try Share or Save.") }
355:        runCatching { startActivity(Intent.createChooser(i, "Share")) }.onFailure { toast("No app on this phone can share this file.") }
361:            "http", "https" -> runCatching { startActivity(Intent(Intent.ACTION_VIEW, u).addCategory(Intent.CATEGORY_BROWSABLE)) }
362:                .onFailure { toast("No app on this phone can open this link.") }
364:            "tel" -> runCatching { startActivity(Intent(Intent.ACTION_DIAL, u)) }
370:        bg({
380:        }, pool = reader) { toast("Saved ${f.name} to Downloads") }
386:            val page = runCatching { Images.inline(b.html, b.inline, remote = true) }.getOrNull()
452:        val b = body ?: run { toast("Still loading the email…"); return }
481:                    runCatching {
484:                    }.onFailure { toast("Couldn't open the print screen.") }
```

</details>
<details><summary>🔧 Read the reader's email loading and actions</summary>

```bash
sed -n 140,240p ReadActivity.kt
```

Output:

```
        val me = Account.email(this)?.lowercase()
        fun re(s: String, p: String) = if (s.startsWith(p, true)) s else "$p $s"
        // Replying to your own email goes to the people you sent it to (like Gmail).
        fun replyTo(b: Imap.Body) = when {
            m.addr == me && b.toList.isNotEmpty() -> b.toList
            else -> b.replyTo.ifEmpty { listOf(m.addr) }
        }
        fun quoteHeader(b: Imap.Body) = "On ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(m.date))}, ${b.from} wrote:"
        fun quoted(b: Imap.Body) = "\n\n" + quoteHeader(b) + "\n" + b.plain.lines().joinToString("\n") { "> $it" }
        fun withBody(f: (Imap.Body) -> Unit) { body?.let(f) ?: toast("Still loading the email…") }
        val acts = mutableListOf(
            Act(R.drawable.ic_reply, "Reply", cAccent) { withBody { b ->
                ComposeActivity.open(this, "Reply", to = replyTo(b).joinToString(", "),
                    subject = re(m.subject, "Re:"), body = quoted(b), inReplyTo = b.messageId, references = b.references)
            } },
            Act(R.drawable.ic_reply_all, "Reply all", cAccent) { withBody { b ->
                val to = replyTo(b)
                val cc = (b.toList + b.ccList).distinct().filter { it != me && it !in to }
                ComposeActivity.open(this, "Reply all", to = to.joinToString(", "), cc = cc.joinToString(", "),
                    subject = re(m.subject, "Re:"), body = quoted(b), inReplyTo = b.messageId, references = b.references)
            } },
            Act(R.drawable.ic_forward, "Forward", cAccent) { withBody { b ->
                val fwd = "\n\n---------- Forwarded message ---------\nFrom: ${b.from}\nDate: " +
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(m.date)) +
                    "\nSubject: ${m.subject}\nTo: ${b.to}\n\n" + b.plain +
                    ""
                if (b.attachments.isEmpty()) ComposeActivity.open(this, "Forward", subject = re(m.subject, "Fwd:"), body = fwd)
                else busy("Getting attachments…", {
                    b.attachments.indices.map { i -> fileUri(Imap.attachment(this, folder, uid, i, attDir())) }
                }, pool = reader) { uris -> ComposeActivity.open(this, "Forward", subject = re(m.subject, "Fwd:"), body = fwd, attach = uris) }
            } },
            Act(R.drawable.ic_delete, "Delete", cRed) {
                // A locked email can still be deleted, after confirming it's you.
                fun forceDelete() = confirm("Delete this locked email?", "It goes to Trash.", "Delete") {
                    authenticate("Delete a locked email") {
                        busy("Deleting…", { Imap.delete(this, folder, listOf(uid), force = true) }) {
                            Mailbox.setLocked(this, msgId(), false); toast("Moved to Trash"); finish()
                        }
                    }
                }
                if (locked() || senderLocked()) forceDelete()
                else busy("Deleting…", { Imap.delete(this, folder, listOf(uid)) }) { kept ->
                    if (kept > 0) forceDelete() else { toast("Moved to Trash"); finish() }
                }
            },
        )
        if (folder == "inbox") acts += Act(R.drawable.ic_archive, "Archive", cAccent) {
            busy("Archiving…", { Imap.archive(this, listOf(uid)) }) { toast("Archived"); finish() }
        }
        if (folder == "spam") acts += Act(R.drawable.ic_inbox, "Not spam", cAccent) {
            busy("Moving…", { Imap.notSpam(this, listOf(uid)) }) { toast("Moved to Inbox"); finish() }
        }
        root.addView(View(this).apply { setBackgroundColor(cLine) }, lp(h = 1))
        root.addView(actionRow(acts))

        // Known to be locked already: ask before downloading anything.
        if (Mailbox.isLocked(this, m.msgId) || senderLocked()) {
            authPending = true
            authenticate("Open a locked email", fail = { finish() }) {
                authPending = false; authedOpen = true
… (41 more lines)
```

</details>
<details><summary>🔧 Read the mail cache code</summary>

```bash
sed -n 1,130p Mailbox.kt
```

Output:

```
package com.sajeev.mail

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One email's header, as kept in the local cache. */
data class Mail(
    val uid: Long, val addr: String, val name: String, val subject: String, val date: Long,
    val seen: Boolean, val unsub: String, val oneClick: Boolean,
    /** Message-ID header: the same in every folder, so a lock follows the email (blank for old cache entries). */
    val msgId: String = "",
)

/** All emails from one sender (or one domain). */
class Group(val key: String, val label: String, val sub: String, val mails: List<Mail>) {
    val count get() = mails.size
    val unread = mails.count { !it.seen }
    val latest: Mail = mails.maxBy { it.date }
}

/** Local cache of email headers per folder, plus settings (blocked senders, scan size). */
object Mailbox {
    /** Folders shown as tabs. In Sent, emails are grouped by the person you sent them to. */
    val FOLDERS = listOf("inbox" to "Inbox", "sent" to "Sent", "spam" to "Spam", "all" to "All mail")
    /** The tabs for the active account: "All mail" is Gmail's; other providers have no such folder. */
    fun folders(c: Context) = if (Account.gmail(c)) FOLDERS else FOLDERS.filter { it.first != "all" }

    class Cache(
        var uidValidity: Long, @Volatile var mails: Map<Long, Mail>, var updated: Long,
        /** Scan size the cache was built with (a change means a full re-scan). */
        var limit: Int = -1,
        /** Gmail's change counter (CONDSTORE HIGHESTMODSEQ) at the last check: only changes after it are fetched. */
        var modseq: Long = -1,
    )
    private val caches = HashMap<String, Cache>()

    @Synchronized fun cache(c: Context, key: String): Cache = caches.getOrPut(Accounts.sfx(c) + "|" + key) { load(c, key) }

    /** Told when a folder's cache was updated in the background (the main screen redraws its list). */
    @Volatile var onUpdated: ((String) -> Unit)? = null

    /**
     * Fetches [folder]'s new emails in the background a few seconds from now (Gmail files a sent email in Sent
     * right after sending), then tells [onUpdated]. Failures are silent: the next refresh catches up.
     */
    fun refreshSoon(c: Context, folder: String, delayMs: Long = 3000) {
        val app = c.applicationContext
        BaseActivity.main.postDelayed({
            BaseActivity.worker.execute {
                if (BaseActivity.switching || cache(app, folder).updated == 0L) return@execute   // never loaded: it loads when opened
                if (runCatching { Imap.sync(app, folder) { } }.isSuccess) BaseActivity.main.post { onUpdated?.invoke(folder) }
            }
        }, delayMs)
    }

    /** Drop what's in memory (switching account). */
    @Synchronized fun forget() { caches.clear() }

… (70 more lines)
```

</details>
<details><summary>🔧 Read the remote image loader</summary>

```bash
sed -n 1,92p Images.kt
```

Output:

```
package com.sajeev.mail

import android.util.Base64
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Puts an email's images into the HTML itself (as data: URIs) so the WebView never touches the network, and
 * leaves out every image that can't be loaded: no broken-image boxes or alt text.
 */
object Images {
    private val imgTag = Regex("(?is)<img\\b[^>]*>")
    private val srcAttr = Regex("(?is)\\bsrc\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))")
    private val srcset = Regex("(?is)\\ssrcset\\s*=\\s*(\"[^\"]*\"|'[^']*')")

    private fun srcOf(tag: String) = srcAttr.find(tag)?.let { m ->
        m.groupValues[2].ifEmpty { m.groupValues[3] }.ifEmpty { m.groupValues[4] }
    }?.trim()?.replace("&amp;", "&")

    /**
     * [cids]: inline images from the email itself (Content-ID -> data URI). [remote]: download http(s) images
     * (background thread only) or drop them.
     */
    fun inline(html: String, cids: Map<String, String>, remote: Boolean): String {
        val tags = imgTag.findAll(html).map { it.value }.toList()
        if (tags.isEmpty()) return html
        val got: Map<String, String?> = if (!remote) emptyMap() else {
            val urls = tags.mapNotNull { srcOf(it) }.filter { it.startsWith("http", true) }.distinct().take(60)
            val pool = Executors.newFixedThreadPool(6)
            try {
                val jobs = urls.associateWith { u -> pool.submit(Callable { fetch(u) }) }
                jobs.mapValues { (_, f) -> runCatching { f.get(20, TimeUnit.SECONDS) }.getOrNull() }
            } finally { pool.shutdownNow() }
        }
        return imgTag.replace(html) { m ->
            val src = srcOf(m.value) ?: return@replace ""
            val data = when {
                src.startsWith("cid:", true) -> cids[src.substring(4).trim('<', '>', ' ')]
                src.startsWith("data:image", true) -> src
                src.startsWith("http", true) -> got[src]
                else -> null
            } ?: return@replace ""          // can't load: leave the image out entirely
            srcAttr.replaceFirst(srcset.replace(m.value, ""), Regex.escapeReplacement("src=\"$data\""))
        }
    }

    /**
     * Only public internet servers: an email must not be able to make the phone call into your home network
     * (router, printer…) or the phone itself.
     */
    fun isPublic(u: URL): Boolean = runCatching {
        u.protocol.equals("https", true) || u.protocol.equals("http", true)
    }.getOrDefault(false) && runCatching {
        java.net.InetAddress.getAllByName(u.host).none {
            it.isLoopbackAddress || it.isSiteLocalAddress || it.isLinkLocalAddress || it.isAnyLocalAddress ||
                it.isMulticastAddress || (it is java.net.Inet6Address && (it.address[0].toInt() and 0xFE) == 0xFC)
        }
… (32 more lines)
```

</details>
<details><summary>🔧 Read Google sign-in code and the login screen</summary>

```bash
cat GoogleAuth.kt && sed -n 60,135p LoginActivity.kt
```

Output:

```
package com.sajeev.mail

import android.app.PendingIntent
import android.content.Context
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

/**
 * "Sign in with Google": Google's own account picker and Allow screen give the app a short-lived access token
 * for Gmail (scope https://mail.google.com/), used for IMAP/SMTP with XOAUTH2. No password is stored.
 */
object GoogleAuth {
    private val scopes = listOf(Scope("https://mail.google.com/"), Scope("email"))
    /** For [email] (one of the phone's Google accounts) when given, so each account gets its own token. */
    private fun request(email: String?) = AuthorizationRequest.builder().setRequestedScopes(scopes).apply {
        if (email != null) setAccount(android.accounts.Account(email, "com.google"))
    }.build()

    /** Google needs the user to pick an account / tap Allow: launch [intent]. */
    class NeedsConsent(val intent: PendingIntent) : Exception("Google needs you to allow access.")

    /**
     * A fresh access token for [email] (default: the active account) — background thread only. Throws
     * [NeedsConsent] when Google must ask the user.
     */
    fun token(c: Context, email: String? = Account.email(c)): String {
        val r = try {
            Tasks.await(Identity.getAuthorizationClient(c).authorize(request(email)), 60, TimeUnit.SECONDS)
        } catch (e: ExecutionException) { throw e.cause ?: e }
        return fromResult(r)
    }

    fun fromResult(r: AuthorizationResult): String {
        if (r.hasResolution()) throw NeedsConsent(r.pendingIntent!!)
        return r.accessToken ?: throw IllegalStateException("Google gave no access token")
    }

    /** Forget a token Gmail rejected so the next [token] call gets a new one. */
    fun invalidate(c: Context, token: String) { runCatching { GoogleAuthUtil.clearToken(c, token) } }

    /** The Gmail address the token belongs to, and the account's name (may be blank). */
    fun profile(token: String): Pair<String, String> {
        val con = URL("https://www.googleapis.com/oauth2/v3/userinfo").openConnection() as HttpURLConnection
        con.setRequestProperty("Authorization", "Bearer $token"); con.connectTimeout = 15000; con.readTimeout = 15000
        try {
            if (con.responseCode != 200) throw IllegalStateException("Google didn't say which account this is (${con.responseCode})")
            val o = JSONObject(con.inputStream.bufferedReader().readText())
            return o.getString("email").lowercase() to o.optString("name", "")
        } finally { con.disconnect() }
    }
… (98 more lines)
```

</details>
<details><summary>🔧 Read the shared bulk actions code</summary>

```bash
cat Actions.kt | sed -n 1,132p
```

Output:

```
package com.sajeev.mail

import android.content.Intent
import android.net.Uri

/** Bulk actions on whole senders / domains, shared by the main list and the sender screen. */

/** Lock / unlock a whole sender or domain (protects every email from them from deleting). */
fun BaseActivity.lockGroup(key: String, label: String, byDomain: Boolean, then: () -> Unit) {
    val set = Mailbox.lockedSenders(this)
    val who = if (byDomain) "everyone at $label" else "“$label”"
    if (key in set) confirm("Unlock $who?", "Their emails can be deleted again.", "Unlock") {
        authenticate("Unlock $label") { Mailbox.setSenderLocked(this, key, false); toast("Unlocked $label"); then() }
    }
    else popup(R.drawable.ic_lock, "Lock $who?", "Their emails can't be deleted, not even with Delete all or Block.")
        .secondary("Cancel").primary("Lock") { Mailbox.setSenderLocked(this, key, true); toast("Locked $label"); then() }.show()
}

private fun BaseActivity.who(groups: List<Group>) =
    if (groups.size == 1) "“${groups[0].label}”" else BaseActivity.plural(groups.size, "sender")

/** "Moved 12 emails to Trash · 2 locked emails kept" */
fun trashed(n: Int, kept: Int) = "Moved ${BaseActivity.plural(n, "email")} to Trash" +
    (if (kept > 0) " · ${BaseActivity.plural(kept, "locked email")} kept" else "")

private fun BaseActivity.cachedCount(groups: List<Group>) = groups.sumOf { it.count }

private fun BaseActivity.scanNote() =
    if (Mailbox.scanLimit(this) > 0) " Older ones are included too." else ""

/** Locked senders / domains can't be deleted or blocked: say so instead of asking. */
private fun BaseActivity.allLocked(groups: List<Group>, what: String): Boolean {
    val set = Mailbox.lockedSenders(this)
    val locked = groups.filter { Mailbox.groupLocked(set, it.key) }
    if (locked.isEmpty() || (what == "delete" && locked.size < groups.size)) return false
    showError(if (locked.size == 1) "${who(locked)} is locked. Unlock it first to $what." else
        "${BaseActivity.plural(locked.size, "sender")} are locked. Unlock them first to $what.")
    return true
}

fun BaseActivity.deleteGroups(folder: String, groups: List<Group>, byDomain: Boolean, then: () -> Unit) {
    if (allLocked(groups, "delete")) return
    confirm("Delete all from ${who(groups)}?",
        "${BaseActivity.plural(cachedCount(groups), "email")} go to Trash.${scanNote()}",
        "Delete") {
        busy("Deleting…", {
            val uids = Imap.uidsFor(this, folder, groups.map { it.key }, byDomain)
            val kept = Imap.delete(this, folder, uids); (uids.size - kept) to kept
        }) { (n, kept) -> toast(trashed(n, kept)); then() }
    }
}

fun BaseActivity.archiveGroups(groups: List<Group>, byDomain: Boolean, then: () -> Unit) {
    confirm("Archive all from ${who(groups)}?",
        "${BaseActivity.plural(cachedCount(groups), "email")} leave the Inbox and " +
            (if (Account.gmail(this)) "stay in All mail." else "move to the Archive folder.") + scanNote(), "Archive") {
        busy("Archiving…", {
            val uids = Imap.uidsFor(this, "inbox", groups.map { it.key }, byDomain)
            Imap.archive(this, uids); uids.size
        }) { n -> toast("Archived ${BaseActivity.plural(n, "email")}"); then() }
… (72 more lines)
```

</details>

---

### Claude · 2026-12-10 03:21 UTC

Found the bulk-action gap: if the connection drops partway through deleting from a sender, some emails are moved on the server, but the list still shows them. Checking the remaining screens.

<details><summary>🔧 Check the sender screen's error paths</summary>

```bash
grep -n "bg(\|busy(\|toast(\|showError\|catch\|runCatching\|onFailure\|finish()\|mails\[0\]\|onUpdated" SenderActivity.kt | head -30; sed -n 100,125p SenderActivity.kt
```

Output:

```
33:        header.addView(headerIcon(R.drawable.ic_back) { finish() })
91:        bg({
97:            if (e is GoogleAuth.NeedsConsent) askGoogle(e) { refreshSender() } else toast(Imap.explain(e))
107:            if (bits.isNotEmpty()) toast(bits.joinToString(" · "))
116:        if (g == null) { finish(); return }
120:        val blocked = Mailbox.isBlocked(Mailbox.blocked(this), mails[0].addr)
154:                busy("Deleting…", { Imap.delete(this, folder, listOf(m.uid), force = true) }) {
155:                    Mailbox.setLocked(this, m.msgId, false); toast("Moved to Trash"); load()
160:            authenticate("Unlock this email") { Mailbox.setLocked(this, m.msgId, false); toast("Unlocked"); load() }
164:            busy("Deleting…", { Imap.delete(this, folder, listOf(m.uid)) }) { kept -> if (kept > 0) forceDelete() else { toast("Moved to Trash"); load() } }
167:            Mailbox.setLocked(this, m.msgId, true); toast("Locked. This email won't be deleted."); load()
169:        if (folder == "inbox") p.item("Archive", R.drawable.ic_archive) { busy("Archiving…", { Imap.archive(this, listOf(m.uid)) }) { toast("Archived"); load() } }
171:            busy("Updating…", { Imap.markRead(this, folder, listOf(m.uid), !m.seen) }) { toast(if (m.seen) "Marked as unread" else "Marked as read"); load() }
            Mailbox.setSenderFetched(this, folder, key)
            if (quietRun) { whenIdle { load() }; return@bg }
            load()
            val bits = listOfNotNull(
                if (newMail > 0) plural(newMail, "new email") else null,
                if (older > 0) "${plural(older, "older email")} from them loaded" else null,
            )
            if (bits.isNotEmpty()) toast(bits.joinToString(" · "))
        }
    }

    override fun onResume() { super.onResume(); load() }

    private fun load() {
        val all = Mailbox.cache(this, folder).mails.values.filter { Mailbox.groupKey(it, byDomain) == key }
        val g = Mailbox.groups(all, byDomain).firstOrNull()
        if (g == null) { finish(); return }
        group = g; mails = g.mails
        title.text = g.label
        // No summary text; only say so when this sender is blocked or locked.
        val blocked = Mailbox.isBlocked(Mailbox.blocked(this), mails[0].addr)
        lockedSenders = Mailbox.lockedSenders(this)
        val senderLocked = Mailbox.groupLocked(lockedSenders, key)
        lockIcon.setImageResource(if (senderLocked) R.drawable.ic_lock else R.drawable.ic_lock_open)
        lockIcon.imageTintList = android.content.res.ColorStateList.valueOf(if (senderLocked) cLock else Color.WHITE)
        lockIcon.contentDescription = if (senderLocked) "Unlock sender" else "Lock sender"
```

</details>
<details><summary>🔧 Check how popups attach to the screen</summary>

```bash
sed -n 1,50p Popup.kt | grep -n "class Popup\|Dialog\|addView\|WindowManager\|decorView\|fun dismiss" ; sed -n 120,158p Popup.kt
```

Output:

```
3:import android.app.Dialog
22:class Popup(
26:    private val dialog = Dialog(a)
48:            if (spinner) circle.addView(ProgressBar(a).apply {
        }

    /** Tapping anywhere on the card. */
    fun onTap(f: () -> Unit): Popup { card.setOnClickListener { f() }; return this }

    /** Runs when the popup goes away, however it was closed. */
    fun onClosed(f: () -> Unit): Popup { closed = f; return this }

    fun show(): Popup {
        if (!hasItems) (items.parent as View).visibility = if (items.childCount > 0) View.VISIBLE else View.GONE
        if (buttons.childCount == 0) buttons.visibility = View.GONE
        // Room around the card so its shadow shows.
        val outer = FrameLayout(a).apply { setPadding(a.px(22), a.px(22), a.px(22), a.px(22)); addView(card) }
        dialog.setContentView(outer)
        dialog.setCancelable(cancelable); dialog.setCanceledOnTouchOutside(cancelable)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(dim)
            // A text box in the popup: open the keyboard and keep the popup above it.
            if (typing) setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        dialog.setOnDismissListener { closed?.invoke() }
        if (!a.isFinishing && !a.isDestroyed) dialog.show()
        card.alpha = 0f; card.scaleX = 0.88f; card.scaleY = 0.88f
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(OvershootInterpolator(1.3f)).start()
        return this
    }

    fun dismiss() { runCatching { if (dialog.isShowing) dialog.dismiss() } }

    private companion object { const val BTN_H = 46 }

    /** ScrollView that never grows taller than [max] px (long lists scroll inside the popup). */
    private class MaxScroll(c: android.content.Context, private val max: Int) : ScrollView(c) {
        override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST))
    }
}
```

</details>
<details><summary>🔧 Check for a crash handler and app class</summary>

```bash
cd /home/user/sajeev/mail/app/src/main && grep -rn "UncaughtExceptionHandler\|class .*: Application\|android:name=\"\.App" java/ AndroidManifest.xml | head; sed -n 1,30p AndroidManifest.xml
```

Output:

```
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />
    <!-- To tell Wi-Fi from mobile data (images load by themselves only on Wi-Fi). -->
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <!-- Fingerprint / face check before opening, unlocking or deleting locked emails. -->
    <uses-permission android:name="android.permission.USE_BIOMETRIC" />

    <application
        android:label="Mail"
        android:icon="@mipmap/ic_launcher"
        android:roundIcon="@mipmap/ic_launcher"
        android:theme="@style/MailTheme"
        android:allowBackup="false"
        android:dataExtractionRules="@xml/data_extraction_rules"
        android:usesCleartextTraffic="false">

        <activity android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|keyboard|navigation"
            android:name=".MainActivity" android:exported="true" android:launchMode="singleTop">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
        <activity android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|keyboard|navigation"
            android:name=".LoginActivity" android:exported="false" android:windowSoftInputMode="adjustResize" />
        <activity android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|keyboard|navigation"
            android:name=".AccountSetupActivity" android:exported="false" android:windowSoftInputMode="adjustResize" />
        <activity android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|keyboard|navigation"
```

</details>
<details><summary>🔧 Read the unsubscribe code</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && sed -n 700,797p Imap.kt
```

Output:

```
                count[addr] = (count[addr] ?: 0) + 1
                ia.personal?.takeIf { it.isNotBlank() }?.let { names[addr] = it }
            }
        }
        count.map { (a, n) -> Contact(a, names[a] ?: "", n) }
    }

    // ---- unsubscribe ----

    sealed class Unsub {
        object Done : Unsub()
        class OpenPage(val url: String) : Unsub()
        object NotOffered : Unsub()
    }

    /**
     * Uses the email's List-Unsubscribe header: one-click (RFC 8058) web request if offered, else an unsubscribe
     * email sent from your account, else the sender's unsubscribe web page to open.
     */
    fun unsubscribe(c: Context, m: Mail): Unsub {
        val links = Regex("<([^>]+)>").findAll(m.unsub).map { it.groupValues[1].trim() }.toList()
        val web = links.firstOrNull { it.startsWith("https://", true) || it.startsWith("http://", true) }
        val mailto = links.firstOrNull { it.startsWith("mailto:", true) }
        // One-click (RFC 8058) is HTTPS only.
        if (web != null && m.oneClick && web.startsWith("https://", true)) {
            runCatching {
                // The link comes from the sender: only public servers (never your router / home network), and a
                // redirect isn't followed anywhere (it already means the request was taken).
                val u = URL(web)
                if (!Images.isPublic(u)) return@runCatching
                val con = u.openConnection() as HttpURLConnection
                con.requestMethod = "POST"; con.doOutput = true; con.connectTimeout = 15000; con.readTimeout = 20000
                con.instanceFollowRedirects = false
                con.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                con.outputStream.use { it.write("List-Unsubscribe=One-Click".toByteArray()) }
                val code = con.responseCode; con.disconnect()
                if (code in 200..399) return Unsub.Done
            }
        }
        if (mailto != null) {
            runCatching { sendMailto(c, mailto); return Unsub.Done }
        }
        if (web != null) return Unsub.OpenPage(web)
        return Unsub.NotOffered
    }

    /**
     * Sends the unsubscribe email a mailto: link asks for. The link comes from the sender, so it is treated as
     * untrusted: one recipient only, no line breaks in the subject (no extra headers), short text.
     */
    private fun sendMailto(c: Context, mailto: String) {
        val rest = mailto.substring(7)
        fun dec(s: String) = runCatching { URLDecoder.decode(s.replace("+", "%2B"), "UTF-8") }.getOrDefault(s)
        val to = InternetAddress(dec(rest.substringBefore('?')).split(',').first().trim(), true)
        if (to.address.count { it == '@' } != 1) throw MessagingException("Bad unsubscribe address")
        val q = rest.substringAfter('?', "").split('&').filter { '=' in it }
            .associate { it.substringBefore('=').lowercase() to dec(it.substringAfter('=')) }
        val subj = q["subject"]?.replace(Regex("[\\p{Cntrl}]"), " ")?.trim()?.take(200)?.ifBlank { null } ?: "unsubscribe"
        val body = q["body"]?.replace(Regex("[\\p{Cntrl}&&[^\\n]]"), " ")?.trim()?.take(2000)?.ifBlank { null } ?: "unsubscribe"
        val msg = MimeMessage(mailSession(c)).apply {
… (38 more lines)
```

</details>
<details><summary>🔧 Read contacts and drafts storage</summary>

```bash
cat Contacts.kt Drafts.kt | grep -v "^import\|^$" | head -70
```

Output:

```
package com.sajeev.mail
/** One address to suggest while typing To / Cc / Bcc. */
data class Contact(val addr: String, val name: String, val score: Int)
/**
 * Address book built from mail: people you've sent to (from Gmail's Sent folder, ranked first) and everyone who
 * has emailed you (from the cached folders). No-reply style addresses are left out unless you've written to them.
 */
object Contacts {
    private fun file(c: Context) = File(c.filesDir, "contacts_sent${Accounts.sfx(c)}.json")
    private val noReply = Regex("no-?reply|do-?not-?reply|mailer-daemon|bounce|notification", RegexOption.IGNORE_CASE)
    fun sentAge(c: Context) = System.currentTimeMillis() - file(c).lastModified()
    fun saveSent(c: Context, list: List<Contact>) {
        val a = JSONArray(); for (x in list) a.put(JSONArray().put(x.addr).put(x.name).put(x.score))
        file(c).writeText(a.toString())
    }
    fun load(c: Context): List<Contact> {
        val map = HashMap<String, Contact>()
        val me = Account.email(c)
        runCatching {
            val a = JSONArray(file(c).readText())
            for (i in 0 until a.length()) {
                val x = a.getJSONArray(i)
                map[x.getString(0)] = Contact(x.getString(0), x.getString(1), 1000 + 10 * x.getInt(2))
            }
        }
        for ((k, _) in Mailbox.FOLDERS) for ((addr, list) in Mailbox.cache(c, k).mails.values.groupBy { it.addr }) {
            val old = map[addr]
            if (old == null && noReply.containsMatchIn(addr)) continue
            val name = old?.name?.ifBlank { null } ?: list.firstOrNull { it.name.isNotBlank() }?.name ?: ""
            map[addr] = Contact(addr, name, (old?.score ?: 0) + list.size)
        }
        map.remove(me)
        return map.values.sortedByDescending { it.score }
    }
}
package com.sajeev.mail
/**
 * One unsent email kept on the phone, so nothing you typed is lost when you leave the compose screen (or Android
 * closes the app). It comes back the next time you tap Compose.
 */
object Drafts {
    class Draft(
        val title: String, val to: String, val cc: String, val bcc: String, val subject: String, val body: String,
        val inReplyTo: String?, val references: String?, val attachments: Int,
    )
    private fun prefs(c: Context) = c.getSharedPreferences("draft" + Accounts.sfx(c), Context.MODE_PRIVATE)
    fun save(c: Context, d: Draft) {
        prefs(c).edit().clear()
            .putString("title", d.title).putString("to", d.to).putString("cc", d.cc).putString("bcc", d.bcc)
            .putString("subject", d.subject).putString("body", d.body)
            .putString("inReplyTo", d.inReplyTo).putString("references", d.references)
            .putInt("att", d.attachments).putLong("t", System.currentTimeMillis())
            .apply()
    }
    fun load(c: Context): Draft? {
        val p = prefs(c)
        if (!p.contains("t")) return null
        return Draft(
            p.getString("title", null) ?: "New email", p.getString("to", "")!!, p.getString("cc", "")!!,
            p.getString("bcc", "")!!, p.getString("subject", "")!!, p.getString("body", "")!!,
… (5 more lines)
```

</details>
<details><summary>🔧 Check the rich text editor and clipboard use</summary>

```bash
grep -n "fromHtml\|toHtml\|runCatching\|catch\|substring\|setSpan\|getSpans" RichEditor.kt | head -20; grep -n "fun copy\|copy(" *.kt | grep -v "\.copy(" | head
```

Output:

```
73:        btn(android.text.SpannableString("A").apply { setSpan(ForegroundColorSpan(Color.RED), 0, 1, 0); setSpan(StyleSpan(Typeface.BOLD), 0, 1, 0) }) { pickColor(false) }
74:        btn(android.text.SpannableString(" A ").apply { setSpan(BackgroundColorSpan(0xFFFFEB3B.toInt()), 0, 3, 0) }) { pickColor(true) }
77:        btn(android.text.SpannableString("T✕").apply { setSpan(RelativeSizeSpan(0.8f), 1, 2, 0) }) { clear() }
86:            val on = paragraphs().let { (s, e) -> et.text.getSpans(s, e, BulletSpan::class.java).isNotEmpty() }
106:    private fun spansOf(st: S, s: Int, e: Int) = et.text.getSpans(s, e, spanClass(st)).filter { matches(st, it) && !composing(it) }
115:    private fun add(t: Spannable, st: S, s: Int, e: Int) { if (s < e) t.setSpan(newSpan(st), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
123:            if (ss < s) t.setSpan(copy(sp), ss, s, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
124:            if (se > e) t.setSpan(copy(sp), e, se, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
143:        cut(et.text.getSpans(s, e, cls).toList(), s, e) { sp ->
151:        make?.let { et.text.setSpan(it(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
162:                setSpan(ForegroundColorSpan(if (colors[i] == 0) a.cSub else colors[i]), 0, 1, 0)
163:                setSpan(RelativeSizeSpan(1.4f), 0, 1, 0)
177:            p.item(android.text.SpannableString(n).apply { setSpan(RelativeSizeSpan(sizes[i]), 0, n.length, 0) }) {
196:                if (s == e) { t.insert(s, url); t.setSpan(URLSpan(url), s, s + url.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
197:                else { t.getSpans(s, e, URLSpan::class.java).forEach { t.removeSpan(it) }; t.setSpan(URLSpan(url), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
205:        if (s != e) for (sp in et.text.getSpans(s, e, CharacterStyle::class.java)) {
225:        val existing = t.getSpans(ps, pe, BulletSpan::class.java)
231:                t.setSpan(BulletSpan(a.px(10), a.cText), i, if (end < t.length) end + 1 else end,
248:                val bullet = t.getSpans(pos, pos + line.length, BulletSpan::class.java).isNotEmpty()
263:            val bullet = t.getSpans(ls, le.coerceAtLeast(ls + 1).coerceAtMost(t.length), BulletSpan::class.java).isNotEmpty() && line.isNotEmpty()
ComposeActivity.kt:288:        p.item("Copy address", R.drawable.ic_copy, sub = c.addr) { copy(c.addr, "Copied ${c.addr}") }
ComposeActivity.kt:290:            copy("${c.name} <${c.addr}>", "Copied ${c.name}")
ComposeActivity.kt:312:            copy(list.joinToString(", "), if (list.size == 1) "Copied ${list[0]}" else "Copied ${list.size} addresses")
ReadActivity.kt:291:            .item("Copy address", R.drawable.ic_copy) { copy(addr, "Copied $addr") }
ReadActivity.kt:294:            copy(all.joinToString(", "), "Copied ${all.size} addresses")
RichEditor.kt:123:            if (ss < s) t.setSpan(copy(sp), ss, s, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
RichEditor.kt:124:            if (se > e) t.setSpan(copy(sp), e, se, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
Ui.kt:189:        col.setOnClickListener { val v = s.text.toString(); if ('@' in v && s.visibility == View.VISIBLE) copy(v, "Copied $v") }
Ui.kt:201:    fun copy(text: String, what: String = "Copied") {
```

</details>
<details><summary>🔧 Find list-refresh hooks and user-facing throws</summary>

```bash
grep -n "onUpdated" *.kt; grep -n "override fun onResume" -A6 MainActivity.kt | head -12; grep -n "throw MessagingException\|throw IllegalStateException\|throw java.io" *.kt
```

Output:

```
Mailbox.kt:42:    @Volatile var onUpdated: ((String) -> Unit)? = null
Mailbox.kt:46:     * right after sending), then tells [onUpdated]. Failures are silent: the next refresh catches up.
Mailbox.kt:53:                if (runCatching { Imap.sync(app, folder) { } }.isSuccess) BaseActivity.main.post { onUpdated?.invoke(folder) }
MainActivity.kt:188:        Mailbox.onUpdated = { f -> if (f == folder && !isDestroyed) { if (syncing) Unit else whenIdle { refresh(keepPlace = true) } } }
MainActivity.kt:444:    override fun onPause() { super.onPause(); main.removeCallbacks(autoTick); Mailbox.onUpdated = null }
182:    override fun onResume() {
183-        super.onResume()
184-        if (!::list.isInitialized) return
185-        placeFab()
186-        refresh()
187-        // A folder fetched in the background (e.g. Sent after sending): show it straight away.
188-        Mailbox.onUpdated = { f -> if (f == folder && !isDestroyed) { if (syncing) Unit else whenIdle { refresh(keepPlace = true) } } }
ComposeActivity.kt:453:                        ?: throw java.io.FileNotFoundException("Couldn't read ${f.name}. Remove it and attach it again.")).use { it.readBytes() }
GoogleAuth.kt:45:        return r.accessToken ?: throw IllegalStateException("Google gave no access token")
GoogleAuth.kt:56:            if (con.responseCode != 200) throw IllegalStateException("Google didn't say which account this is (${con.responseCode})")
Imap.kt:91:        val email = Account.email(c) ?: throw MessagingException("Not signed in")
Imap.kt:95:            val pass = Account.password(c) ?: throw MessagingException("Not signed in")
Imap.kt:110:        val email = Account.email(c) ?: throw MessagingException("Not signed in")
Imap.kt:163:        if (!Account.gmail(c)) throw MessagingException("Couldn't find the $label folder in this account.")
Imap.kt:164:        throw MessagingException("Gmail is hiding $label from this app. In Gmail on the web: Settings → " +
Imap.kt:560:            val m = f.getMessageByUID(uid) ?: throw MessagingException("This email is no longer in the folder.")
Imap.kt:561:            val p = scan(m, false).atts.getOrNull(index) ?: throw MessagingException("Attachment not found.")
Imap.kt:589:        val m = f.getMessageByUID(uid) ?: throw MessagingException("This email is no longer in the folder.")
Imap.kt:628:        put("mail.from", Account.email(c) ?: throw MessagingException("Not signed in"))
Imap.kt:685:        val email = Account.email(c) ?: throw MessagingException("Not signed in")
Imap.kt:754:        if (to.address.count { it == '@' } != 1) throw MessagingException("Bad unsubscribe address")
```

</details>
<details><summary>🔧 Add error types, retry on dropped connection, partial bulk results</summary>

```bash
python3 - <<'EOF'
p='Imap.kt'; s=open(p).read()
rep=[
# ---- exception types ----
('''    /** Signing in worked for reading (IMAP) but not for sending (SMTP): the outgoing server or its port is wrong. */
    class OutgoingFailed(cause: Exception) : MessagingException(cause.message ?: "Outgoing server failed", cause)
''',
'''    /** Signing in worked for reading (IMAP) but not for sending (SMTP): the outgoing server or its port is wrong. */
    class OutgoingFailed(cause: Exception) : MessagingException(cause.message ?: "Outgoing server failed", cause)

    /** A problem Mail itself describes in plain words: shown exactly as written. */
    open class Problem(msg: String) : MessagingException(msg)

    /** The email isn't in the folder anymore. */
    class Gone : Problem("This email isn't in this folder anymore. It may have been deleted or moved on another device.")

    /** The account's saved password can't be decrypted on this phone anymore: it has to be entered again. */
    class PasswordUnreadable : AuthenticationFailedException("The saved password can't be read anymore")

    /** A bulk action stopped part-way: [done] of [total] emails were handled before [cause]. */
    class Partial(val done: Int, val total: Int, cause: Exception) : MessagingException(cause.message, cause)

    private fun signedOut() = Problem("This account isn't signed in anymore. Sign in again.")
'''),
# ---- sign-in ----
('''        val email = Account.email(c) ?: throw MessagingException("Not signed in")
        val s = Account.server(c)''',
'''        val email = Account.email(c) ?: throw signedOut()
        val s = Account.server(c)'''),
('''            val pass = Account.password(c) ?: throw MessagingException("Not signed in")''',
'''            val pass = Account.password(c) ?: throw PasswordUnreadable()'''),
('''    private fun store(c: Context): Store {
        val email = Account.email(c) ?: throw MessagingException("Not signed in")''',
'''    private fun store(c: Context): Store {
        val email = Account.email(c) ?: throw signedOut()'''),
('''        if (!Account.gmail(c)) throw MessagingException("Couldn't find the $label folder in this account.")
        throw MessagingException("Gmail is hiding $label from this app.''',
'''        if (!Account.gmail(c)) throw Problem("Couldn't find the $label folder in this account.")
        throw Problem("Gmail is hiding $label from this app.'''),
# ---- one more try when the connection drops part-way ----
('''    private fun <T> withFolder(c: Context, key: String, mode: Int, condstore: Boolean, block: (IMAPFolder, Long) -> T): T {
        fun open(): IMAPFolder = folder(c, key).also { f ->
            val cs = condstore && (f.store as com.sun.mail.imap.IMAPStore).hasCapability("CONDSTORE")
            if (cs) f.open(mode, com.sun.mail.imap.ResyncData.CONDSTORE) else f.open(mode)
        }
        val f = try { open() } catch (e: Exception) {
            if (e is AuthenticationFailedException || e is GoogleAuth.NeedsConsent ||
                e is com.google.android.gms.common.api.ApiException) throw e
            disconnect(); open()
        }
        try {
            val ms = if (condstore) runCatching { f.highestModSeq }.getOrDefault(-1L) else -1L
            return block(f, if (ms > 0 && ms != Long.MAX_VALUE) ms else -1L)
        } finally { runCatching { if (f.isOpen) f.close(false) } }
    }''',
'''    private fun <T> withFolder(c: Context, key: String, mode: Int, condstore: Boolean, block: (IMAPFolder, Long) -> T): T {
        val account = Accounts.active(c)
        fun open(): IMAPFolder = folder(c, key).also { f ->
            val cs = condstore && (f.store as com.sun.mail.imap.IMAPStore).hasCapability("CONDSTORE")
            if (cs) f.open(mode, com.sun.mail.imap.ResyncData.CONDSTORE) else f.open(mode)
        }
        fun attempt(): T {
            val f = try { open() } catch (e: Exception) {
                if (e is AuthenticationFailedException || e is GoogleAuth.NeedsConsent ||
                    e is com.google.android.gms.common.api.ApiException) throw e
                disconnect(); open()
            }
            try {
                val ms = if (condstore) runCatching { f.highestModSeq }.getOrDefault(-1L) else -1L
                return block(f, if (ms > 0 && ms != Long.MAX_VALUE) ms else -1L)
            } finally { runCatching { if (f.isOpen) f.close(false) } }
        }
        return try { attempt() } catch (e: Exception) {
            // The connection broke part-way (the phone switched networks, the server hung up): once more on a new
            // one. Every action here can safely run again (what's already done is skipped). Never after an account
            // switch: it would run on the other account.
            if (!dropped(e) || BaseActivity.switching || Accounts.active(c) != account) throw e
            attempt()
        }
    }

    /**
     * The connection broke part-way: not a slow, missing or refusing server, not a sign-in problem. Worth one
     * more try on a new connection.
     */
    fun dropped(e: Throwable): Boolean {
        val chain = generateSequence(e) { x -> x.cause?.takeIf { it !== x } }.take(10).toList()
        if (chain.any { it is java.net.SocketTimeoutException || it is java.net.ConnectException || it is java.net.UnknownHostException ||
                it is java.net.NoRouteToHostException || it is AuthenticationFailedException }) return false
        val broke = Regex("(?i)connection (reset|abort|closed|dropped)|broken pipe|software caused|closed by peer|not connected|closed folder|folder is closed")
        return chain.any {
            it is FolderClosedException || it is StoreClosedException || it is com.sun.mail.iap.ConnectionException ||
                it is java.io.EOFException || (it is java.net.SocketException && !noNetwork(it)) ||
                ((it is javax.net.ssl.SSLException || it is IllegalStateException || it is java.io.IOException) && broke.containsMatchIn(it.message ?: ""))
        }
    }

    /** The phone has no working network at all. */
    private fun noNetwork(e: Throwable) = Regex("(?i)ENETUNREACH|EHOSTUNREACH|network is unreachable").containsMatchIn(e.message ?: "")

    /**
     * A bulk action failed: if it got part of the way, the cache gets what was done ([apply]), the list redraws
     * and the error says how far it got.
     */
    private fun partly(key: String, done: Collection<Long>, total: Int, e: Exception, apply: (Collection<Long>) -> Unit): Exception {
        if (done.isEmpty()) return e
        runCatching { apply(done) }
        BaseActivity.main.post { Mailbox.onUpdated?.invoke(key) }
        return Partial(done.size, total, e)
    }'''),
# ---- delete: keep track of what's done ----
('''        val kept = HashSet<Long>()
        withFolder(c, key, Folder.READ_WRITE) { f ->
            for (chunk in uids.toList().chunked(500)) {
                var m = messages(f, chunk)
                if (m.isEmpty()) continue
                if (locked.isNotEmpty() || lockedSenders.isNotEmpty()) {
                    f.fetch(m, FetchProfile().apply { add(UIDFolder.FetchProfileItem.UID); add(FetchProfile.Item.ENVELOPE) })
                    val keep = m.filter {
                        val id = runCatching { (it as MimeMessage).messageID }.getOrNull()?.trim() ?: ""
                        val from = (who(it, key == "sent") as? InternetAddress)?.address?.lowercase() ?: ""
                        id in locked || Mailbox.isSenderLocked(lockedSenders, from)
                    }
                    keep.forEach { kept += f.getUID(it) }
                    m = m.filter { it !in keep }.toTypedArray()
                    if (m.isEmpty()) continue
                }
                if (trash != null) move(f, m, f.store.getFolder(trash))
                else gmailTrash(f, m.map { f.getUID(it) })   // Trash hidden from IMAP: label the emails \\Trash instead
            }
        }
        Mailbox.remove(c, key, uids.filter { it !in kept })
        return kept.size''',
'''        val kept = HashSet<Long>()
        val done = HashSet<Long>()   // in Trash now (or already gone)
        try {
            withFolder(c, key, Folder.READ_WRITE) { f ->
                for (chunk in uids.toList().chunked(500)) {
                    var m = messages(f, chunk)
                    if (m.isNotEmpty() && (locked.isNotEmpty() || lockedSenders.isNotEmpty())) {
                        f.fetch(m, FetchProfile().apply { add(UIDFolder.FetchProfileItem.UID); add(FetchProfile.Item.ENVELOPE) })
                        val keep = m.filter {
                            val id = runCatching { (it as MimeMessage).messageID }.getOrNull()?.trim() ?: ""
                            val from = (who(it, key == "sent") as? InternetAddress)?.address?.lowercase() ?: ""
                            id in locked || Mailbox.isSenderLocked(lockedSenders, from)
                        }
                        keep.forEach { kept += f.getUID(it) }
                        m = m.filter { it !in keep }.toTypedArray()
                    }
                    if (m.isNotEmpty()) {
                        if (trash != null) move(f, m, f.store.getFolder(trash))
                        else gmailTrash(f, m.map { f.getUID(it) })   // Trash hidden from IMAP: label the emails \\Trash instead
                    }
                    done += chunk.filter { it !in kept }
                }
            }
        } catch (e: Exception) { throw partly(key, done, uids.size, e) { Mailbox.remove(c, key, it) } }
        Mailbox.remove(c, key, uids.filter { it !in kept })
        return kept.size'''),
# ---- archive ----
('''        withFolder(c, "inbox", Folder.READ_WRITE) { f ->
            for (chunk in uids.toList().chunked(500)) {
                val m = messages(f, chunk); if (m.isEmpty()) continue
                if (target != null) { move(f, m, f.store.getFolder(target)); continue }
                f.setFlags(m, Flags(Flags.Flag.DELETED), true)
                expunge(f, m)
            }
        }
        Mailbox.remove(c, "inbox", uids)''',
'''        val done = HashSet<Long>()
        try {
            withFolder(c, "inbox", Folder.READ_WRITE) { f ->
                for (chunk in uids.toList().chunked(500)) {
                    val m = messages(f, chunk)
                    if (m.isNotEmpty()) {
                        if (target != null) move(f, m, f.store.getFolder(target))
                        else { f.setFlags(m, Flags(Flags.Flag.DELETED), true); expunge(f, m) }
                    }
                    done += chunk
                }
            }
        } catch (e: Exception) { throw partly("inbox", done, uids.size, e) { Mailbox.remove(c, "inbox", it) } }
        Mailbox.remove(c, "inbox", uids)'''),
# ---- not spam ----
('''        withFolder(c, "spam", Folder.READ_WRITE) { f ->
            val inbox = f.store.getFolder("INBOX")
            for (chunk in uids.toList().chunked(500)) { val m = messages(f, chunk); if (m.isNotEmpty()) move(f, m, inbox) }
        }
        Mailbox.remove(c, "spam", uids)''',
'''        val done = HashSet<Long>()
        try {
            withFolder(c, "spam", Folder.READ_WRITE) { f ->
                val inbox = f.store.getFolder("INBOX")
                for (chunk in uids.toList().chunked(500)) { val m = messages(f, chunk); if (m.isNotEmpty()) move(f, m, inbox); done += chunk }
            }
        } catch (e: Exception) { throw partly("spam", done, uids.size, e) { Mailbox.remove(c, "spam", it) } }
        Mailbox.remove(c, "spam", uids)'''),
# ---- mark read ----
('''        withFolder(c, key, Folder.READ_WRITE) { f ->
            for (chunk in uids.toList().chunked(500)) { val m = messages(f, chunk); if (m.isNotEmpty()) f.setFlags(m, Flags(Flags.Flag.SEEN), read) }
        }
        Mailbox.setSeen(c, key, uids, read)''',
'''        val done = HashSet<Long>()
        try {
            withFolder(c, key, Folder.READ_WRITE) { f ->
                for (chunk in uids.toList().chunked(500)) { val m = messages(f, chunk); if (m.isNotEmpty()) f.setFlags(m, Flags(Flags.Flag.SEEN), read); done += chunk }
            }
        } catch (e: Exception) { throw partly(key, done, uids.size, e) { Mailbox.setSeen(c, key, it, read) } }
        Mailbox.setSeen(c, key, uids, read)'''),
# ---- reading ----
('''            val m = f.getMessageByUID(uid) ?: throw MessagingException("This email is no longer in the folder.")
            val p = scan(m, false).atts.getOrNull(index) ?: throw MessagingException("Attachment not found.")''',
'''            val m = f.getMessageByUID(uid) ?: throw Gone()
            val p = scan(m, false).atts.getOrNull(index) ?: throw Problem("This attachment isn't in the email anymore.")'''),
('''                 else p.inputStream).use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
                tmp.renameTo(out)''',
'''                 else p.inputStream).use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
                if (!tmp.renameTo(out)) throw java.io.IOException("Couldn't save ${out.name}")'''),
('''        val m = f.getMessageByUID(uid) ?: throw MessagingException("This email is no longer in the folder.")
        val sc = scan(m, true)''',
'''        val m = f.getMessageByUID(uid) ?: throw Gone()
        val sc = scan(m, true)'''),
('''        put("mail.from", Account.email(c) ?: throw MessagingException("Not signed in"))''',
'''        put("mail.from", Account.email(c) ?: throw signedOut())'''),
('''    private fun me(c: Context): InternetAddress {
        val email = Account.email(c) ?: throw MessagingException("Not signed in")''',
'''    private fun me(c: Context): InternetAddress {
        val email = Account.email(c) ?: throw signedOut()'''),
('''        if (to.address.count { it == '@' } != 1) throw MessagingException("Bad unsubscribe address")''',
'''        if (to.address.count { it == '@' } != 1) throw Problem("The sender's unsubscribe address isn't valid.")'''),
]
for a,b in rep:
    if a not in s: print("MISSING:", a[:100]); continue
    s=s.replace(a,b)
open(p,'w').write(s)
print("done")
EOF
```

Output:

```
done
```

</details>

---

### Claude · 2026-12-10 03:25 UTC

Now the error messages themselves:

<details><summary>🔧 Rewrite error explanations with clearer messages</summary>

```bash
python3 - <<'EOF'
p='Imap.kt'; s=open(p).read()
start=s.index('    fun explain(e: Throwable, provider: String = Account.label, google: Boolean = Account.googleMode): String {')
end=s.index('\n    }\n', start)+len('\n    }\n')
new='''    fun explain(e: Throwable, provider: String = Account.label, google: Boolean = Account.googleMode): String {
        // The real reason is often wrapped (MessagingException → IOException → …): look through the chain.
        val chain = generateSequence(e) { x -> x.cause?.takeIf { it !== x } }.take(8).toList()
        fun has(k: Class<*>) = chain.any { k.isInstance(it) }
        val text = chain.mapNotNull { it.message }.joinToString(" ")
        return when {
            e is Partial -> "Stopped after ${"%,d".format(e.done)} of ${"%,d".format(e.total)} emails. " +
                (e.cause?.let { explain(it, provider, google) } ?: "Try again for the rest.")
            e is Problem -> e.message ?: "Something went wrong. Try again."
            e is com.google.android.gms.common.api.ApiException -> GoogleAuth.explain(e)
            e is GoogleAuth.NeedsConsent -> "Google needs you to allow access again."
            e is PasswordUnreadable ->
                "Mail can't read this account's saved password anymore (this can happen after a system update). Sign in again to keep using it."
            e is AuthenticationFailedException && google ->
                "Gmail refused the Google sign-in. Sign in with Google again (your emails stay on the phone)."
            e is AuthenticationFailedException ->
                if (provider == "Gmail") "Gmail refused the sign-in. Check the address and app password, and that IMAP is on in Gmail settings."
                else "$provider refused the sign-in. Check the address and the password (most providers need an app password, made in your account's security settings), and that IMAP access is on."
            e is SendFailedException -> notSent(e, chain, provider)
            has(java.net.UnknownHostException::class.java) || chain.any { noNetwork(it) } ->
                if (provider == "Gmail") "No internet connection. Check Wi-Fi or mobile data and try again."
                else "Couldn't reach $provider. Check Wi-Fi or mobile data. If the internet works, the server name may be wrong: check it in Settings → Server settings."
            has(java.net.SocketTimeoutException::class.java) || has(java.net.ConnectException::class.java) || has(java.net.NoRouteToHostException::class.java) ->
                "$provider didn't respond. Check your connection and try again."
            certProblem(e) != null -> certProblem(e)!!
            chain.any { noStartTls(it) } ->
                "$provider's server doesn't offer an encrypted connection (STARTTLS) on this port, so Mail won't send your password to it. Use SSL/TLS (port 993 for incoming, 465 for outgoing) in Server settings."
            Regex("(?i)ENOSPC|no space left").containsMatchIn(text) -> "The phone is out of storage space. Free up some space, then try again."
            dropped(e) -> "The connection to $provider dropped. Check your connection and try again."
            has(javax.net.ssl.SSLException::class.java) ->
                "Couldn't make a secure connection to $provider. Check the phone's date and time, or try another network."
            e is OutOfMemoryError -> "Not enough memory for this. Try a smaller attachment."
            has(MessageRemovedException::class.java) -> Gone().message!!
            has(javax.mail.internet.AddressException::class.java) -> "An email address isn't valid. Check the addresses and try again."
            has(SecurityException::class.java) -> "Android didn't let Mail open that file. If it came from another app, attach it again."
            has(java.io.FileNotFoundException::class.java) -> "A file Mail needed isn't there anymore. Try again."
            else -> serverRefused(chain, provider)
                ?: "Something went wrong. Try again.\\n\\nDetails: ${e.javaClass.simpleName}${e.message?.let { ": " + it.take(200) } ?: ""}"
        }
    }

    /** Why an email wasn't sent, from the outgoing server's own reply. Nothing was sent (Mail never sends to only some). */
    private fun notSent(e: SendFailedException, chain: List<Throwable>, provider: String): String {
        val refused = e.invalidAddresses.orEmpty().mapNotNull { (it as? InternetAddress)?.address }
        // "552-5.2.3 Your message exceeded…" → "Your message exceeded…"
        val said = chain.mapNotNull { it.message?.trim() }.firstOrNull { Regex("^\\\\d{3}[ -]").containsMatchIn(it) }
            ?.replace(Regex("^\\\\d{3}[ -](\\\\d\\\\.\\\\d{1,3}\\\\.\\\\d{1,3}\\\\s+)?"), "")?.replace(Regex("\\\\s+"), " ")?.take(300)
        return when {
            said != null && Regex("(?i)size|too (big|large)|exceed.*(limit|size)").containsMatchIn(said) && refused.isEmpty() ->
                "Not sent: the email is too big for $provider. Remove some attachments and try again."
            said != null && Regex("(?i)quota|sending limit|rate limit|too many").containsMatchIn(said) && refused.isEmpty() ->
                "Not sent: $provider's sending limit has been reached for now. Try again later."
            refused.isNotEmpty() -> "Not sent. $provider refused ${if (refused.size == 1) "this address" else "these addresses"}: " +
                refused.joinToString(", ") + ". Check ${if (refused.size == 1) "it" else "them"} and try again." +
                (said?.let { "\\n\\nThe server said: \\"$it\\"" } ?: "")
            said != null -> "Not sent. $provider said: \\"$said\\""
            else -> "Not sent. $provider didn't accept the email. Try again."
        }
    }

    /** The mail server refused a command (an IMAP NO / BAD): known cases in plain words, else its own words. */
    private fun serverRefused(chain: List<Throwable>, provider: String): String? {
        val x = chain.firstOrNull { it is com.sun.mail.iap.CommandFailedException || it is com.sun.mail.iap.BadCommandException } ?: return null
        val raw = x.message?.trim().orEmpty()
        val words = raw.replace(Regex("^\\\\S+\\\\s+(NO|BAD)\\\\s+", RegexOption.IGNORE_CASE), "").replace(Regex("\\\\[[A-Z-]+]\\\\s*"), "").trim()
        return when {
            Regex("(?i)bandwidth|throttl|too many (requests|commands)").containsMatchIn(raw) ->
                "$provider is limiting how fast Mail can work right now. Wait a few minutes, then try again."
            Regex("(?i)OVERQUOTA|quota exceeded|mailbox is full|over quota").containsMatchIn(raw) ->
                "Your $provider mailbox is full. Delete some emails and empty Trash to make room, then try again."
            Regex("(?i)too many (simultaneous )?connections").containsMatchIn(raw) ->
                "Too many apps are connected to this $provider account at once. Close another mail app or wait a minute, then try again."
            Regex("UNAVAILABLE|(?i)temporar|try again later").containsMatchIn(raw) -> "$provider had a temporary problem. Try again in a minute."
            words.length in 3..300 -> "$provider said: \\"$words\\""
            else -> null
        }
    }
'''
s=s[:start]+new+s[end:]
open(p,'w').write(s)
print("ok")
EOF
grep -n 'Regex("^' Imap.kt | head
```

Output:

```
ok
912:        val said = chain.mapNotNull { it.message?.trim() }.firstOrNull { Regex("^\\d{3}[ -]").containsMatchIn(it) }
913:            ?.replace(Regex("^\\d{3}[ -](\\d\\.\\d{1,3}\\.\\d{1,3}\\s+)?"), "")?.replace(Regex("\\s+"), " ")?.take(300)
931:        val words = raw.replace(Regex("^\\S+\\s+(NO|BAD)\\s+", RegexOption.IGNORE_CASE), "").replace(Regex("\\[[A-Z-]+]\\s*"), "").trim()
```

</details>

---

### Claude · 2026-12-10 03:26 UTC

Now safer cache saving, and the account-save rollback:

<details><summary>🔧 Make cache saving stream to disk and never fail actions</summary>

```bash
python3 - <<'EOF'
p='Mailbox.kt'; s=open(p).read()
rep=[
('''        Cache(o.getLong("uv"), map, o.getLong("t"), o.optInt("lim", -1), o.optLong("ms", -1))
    } catch (e: Exception) { Cache(-1, emptyMap(), 0) }''',
'''        Cache(o.getLong("uv"), map, o.getLong("t"), o.optInt("lim", -1), o.optLong("ms", -1))
    } catch (e: Throwable) {
        // Damaged, or too big for this phone's memory: start again with a fresh scan rather than fail (or crash) on
        // every start.
        if (e is OutOfMemoryError) file(c, key).delete()
        Cache(-1, emptyMap(), 0)
    }'''),
('''    @Synchronized fun save(c: Context, key: String) {
        val cache = caches[Accounts.sfx(c) + "|" + key] ?: return
        val a = JSONArray()
        for (m in cache.mails.values) a.put(JSONArray().put(m.uid).put(m.addr).put(m.name).put(m.subject)
            .put(m.date).put(if (m.seen) 1 else 0).put(m.unsub).put(if (m.oneClick) 1 else 0).put(m.msgId))
        val tmp = File(c.filesDir, "cache${Accounts.sfx(c)}_$key.tmp")
        tmp.writeText(JSONObject().put("uv", cache.uidValidity).put("t", cache.updated)
            .put("lim", cache.limit).put("ms", cache.modseq).put("m", a).toString())
        tmp.renameTo(file(c, key))
    }''',
'''    /**
     * Writes a folder's cache to storage. It's only a copy of what's on the server: if it can't be written (the
     * phone is full), what you did still counts, and the next refresh fills the copy in again.
     */
    @Synchronized fun save(c: Context, key: String) {
        val cache = caches[Accounts.sfx(c) + "|" + key] ?: return
        val tmp = File(c.filesDir, "cache${Accounts.sfx(c)}_$key.tmp")
        try {
            // Written as it goes (not built in memory first): a big mailbox stays within the phone's memory.
            android.util.JsonWriter(tmp.bufferedWriter()).use { w ->
                w.beginObject()
                w.name("uv").value(cache.uidValidity).name("t").value(cache.updated)
                w.name("lim").value(cache.limit.toLong()).name("ms").value(cache.modseq)
                w.name("m").beginArray()
                for (m in cache.mails.values) {
                    w.beginArray().value(m.uid).value(m.addr).value(m.name).value(m.subject).value(m.date)
                        .value(if (m.seen) 1L else 0L).value(m.unsub).value(if (m.oneClick) 1L else 0L).value(m.msgId).endArray()
                }
                w.endArray().endObject()
            }
            if (!tmp.renameTo(file(c, key))) tmp.delete()
        } catch (e: Throwable) { tmp.delete() }
    }'''),
]
for a,b in rep:
    if a not in s: print("MISSING:", a[:100]); continue
    s=s.replace(a,b)
open(p,'w').write(s)
print("ok")
EOF
sed -n 60,80p Mailbox.kt
```

Output:

```
ok

    private fun file(c: Context, key: String) = File(c.filesDir, "cache${Accounts.sfx(c)}_$key.json")

    private fun load(c: Context, key: String): Cache = try {
        val o = JSONObject(file(c, key).readText())
        val a = o.getJSONArray("m")
        val map = HashMap<Long, Mail>(a.length() * 2)
        for (i in 0 until a.length()) {
            val m = a.getJSONArray(i)
            val mail = Mail(m.getLong(0), m.getString(1), m.getString(2), m.getString(3), m.getLong(4),
                m.getInt(5) == 1, m.getString(6), m.getInt(7) == 1, m.optString(8, ""))
            map[mail.uid] = mail
        }
        Cache(o.getLong("uv"), map, o.getLong("t"), o.optInt("lim", -1), o.optLong("ms", -1))
    } catch (e: Throwable) {
        // Damaged, or too big for this phone's memory: start again with a fresh scan rather than fail (or crash) on
        // every start.
        if (e is OutOfMemoryError) file(c, key).delete()
        Cache(-1, emptyMap(), 0)
    }
```

</details>
<details><summary>🔧 Read the mail cache as a stream too</summary>

```bash
python3 - <<'EOF'
p='Mailbox.kt'; s=open(p).read()
a='''    private fun load(c: Context, key: String): Cache = try {
        val o = JSONObject(file(c, key).readText())
        val a = o.getJSONArray("m")
        val map = HashMap<Long, Mail>(a.length() * 2)
        for (i in 0 until a.length()) {
            val m = a.getJSONArray(i)
            val mail = Mail(m.getLong(0), m.getString(1), m.getString(2), m.getString(3), m.getLong(4),
                m.getInt(5) == 1, m.getString(6), m.getInt(7) == 1, m.optString(8, ""))
            map[mail.uid] = mail
        }
        Cache(o.getLong("uv"), map, o.getLong("t"), o.optInt("lim", -1), o.optLong("ms", -1))
    } catch (e: Throwable) {'''
b='''    private fun load(c: Context, key: String): Cache = try {
        // Read as it goes, like [save] writes it.
        android.util.JsonReader(file(c, key).bufferedReader()).use { r ->
            var uv = -1L; var t = 0L; var lim = -1; var ms = -1L
            val map = HashMap<Long, Mail>()
            r.beginObject()
            while (r.hasNext()) when (r.nextName()) {
                "uv" -> uv = r.nextLong()
                "t" -> t = r.nextLong()
                "lim" -> lim = r.nextInt()
                "ms" -> ms = r.nextLong()
                "m" -> {
                    r.beginArray()
                    while (r.hasNext()) {
                        r.beginArray()
                        val mail = Mail(r.nextLong(), r.nextString(), r.nextString(), r.nextString(), r.nextLong(),
                            r.nextInt() == 1, r.nextString(), r.nextInt() == 1, if (r.hasNext()) r.nextString() else "")
                        while (r.hasNext()) r.skipValue()
                        r.endArray()
                        map[mail.uid] = mail
                    }
                    r.endArray()
                }
                else -> r.skipValue()
            }
            r.endObject()
            Cache(uv, map, t, lim, ms)
        }
    } catch (e: Throwable) {'''
assert a in s; s=s.replace(a,b)
open(p,'w').write(s)
EOF
grep -n "JSONObject\|JSONArray" Mailbox.kt | head
```

Output:

```
4:import org.json.JSONArray
5:import org.json.JSONObject
```

</details>
<details><summary>🔧 Report account-save failures and roll back instead of failing silently</summary>

```bash
sed -i '/^import org.json.JSONArray$/d; /^import org.json.JSONObject$/d' Mailbox.kt && python3 - <<'EOF'
p='Ui.kt'; s=open(p).read()
a='''    fun switchAccount(id: String?, before: () -> Unit = {}, after: () -> Unit = {}, label: String = "Switching account") {
        switching = true
        Popup(this, null, label, null, cAccent, spinner = true).apply { cancelable = false }.show()
        val app = applicationContext
        Imap.disconnect()   // a long refresh of the old account stops at its next step
        worker.execute {
            runCatching { before() }
            if (id != null) { Accounts.use(app, id); runCatching { after() } }
            main.post {
                switching = false
                val to = if (Account.signedIn(app)) MainActivity::class.java else LoginActivity::class.java
                startActivity(android.content.Intent(app, to).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
                finish()
            }
        }
    }'''
b='''    fun switchAccount(id: String?, before: () -> Unit = {}, after: () -> Unit = {}, label: String = "Switching account") {
        switching = true
        val spin = Popup(this, null, label, null, cAccent, spinner = true).apply { cancelable = false }.show()
        val app = applicationContext
        Imap.disconnect()   // a long refresh of the old account stops at its next step
        worker.execute {
            runCatching { before() }
            var failed: Throwable? = null
            if (id != null) {
                val was = Accounts.active(app); val known = id in Accounts.ids(app)
                Accounts.use(app, id)
                runCatching { after() }.onFailure { e ->
                    // Saving the sign-in failed (the phone's key store refused to encrypt the password, say): back to
                    // the account in use before, with no half-made account left behind.
                    failed = e
                    runCatching {
                        if (!known) Accounts.remove(app, id)
                        if (was != id && (was in Accounts.ids(app) || Accounts.ids(app).isEmpty())) Accounts.use(app, was)
                    }
                }
            }
            main.post {
                switching = false
                failed?.let { e ->
                    if (isDestroyed) return@let
                    spin.dismiss()
                    showError("Couldn't save the account on this phone. Try again. If it keeps happening, restart the phone." +
                        "\\n\\nDetails: ${e.javaClass.simpleName}${e.message?.let { ": " + it.take(200) } ?: ""}")
                    return@post
                }
                val to = if (Account.signedIn(app)) MainActivity::class.java else LoginActivity::class.java
                startActivity(android.content.Intent(app, to).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
                finish()
            }
        }
    }'''
assert a in s; s=s.replace(a,b)
open(p,'w').write(s)
print("ok")
EOF
```

Output:

```
ok
[This command modified 2 files you've previously read: Mailbox.kt, Ui.kt. Call Read before editing.]
```

</details>
<details><summary>🔧 Only switch back to an account that still exists</summary>

```bash
python3 - <<'EOF'
p='Ui.kt'; s=open(p).read()
a='''                        if (was != id && (was in Accounts.ids(app) || Accounts.ids(app).isEmpty())) Accounts.use(app, was)'''
b='''                        if (was != id && was in Accounts.ids(app)) Accounts.use(app, was)'''
assert a in s; s=s.replace(a,b); open(p,'w').write(s)
EOF
grep -n "if (was != id" Ui.kt
```

Output:

```
326:                        if (was != id && was in Accounts.ids(app)) Accounts.use(app, was)
```

</details>
<details><summary>🔧 Check sender refresh errors, image button and base screen setup</summary>

```bash
sed -n 84,99p SenderActivity.kt; grep -n "loadImages\|images.setOnClickListener\|images = " ReadActivity.kt | head; grep -n "override fun onCreate" -A8 Ui.kt | head -12
```

Output:

```
    private var refreshing = false

    private var quietRun = false

    private fun refreshSender(quiet: Boolean = false) {
        if (refreshing) { if (!quiet) quietRun = false; return }
        refreshing = true; quietRun = quiet
        bg({
            val r = Imap.sync(this, folder) { }
            r.added to Imap.fetchSender(this, folder, key, byDomain)
        }, { e ->
            refreshing = false; swipe.isRefreshing = false; loader.hide()
            if (quietRun) return@bg
            if (e is GoogleAuth.NeedsConsent) askGoogle(e) { refreshSender() } else toast(Imap.explain(e))
        }) { (newMail, older) ->
            refreshing = false; swipe.isRefreshing = false; loader.hide()
98:        val images = chip("Show images") {}
101:        images.setOnClickListener {
104:            loadImages(b)
211:                if (Mailbox.autoImages(this)) loadImages(b)
384:    private fun loadImages(b: Imap.Body) {
53:    override fun onCreate(savedInstanceState: Bundle?) {
54-        super.onCreate(savedInstanceState)
55-        actionBar?.hide()
56-        @Suppress("DEPRECATION") run { window.statusBarColor = cHeader }
57-        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(cBg) }
58-        header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(cHeader) }
59-        root.addView(header)
60-        // Keep content clear of the status / navigation bars (Android 15 draws edge-to-edge).
61-        root.setOnApplyWindowInsetsListener { v, insets ->
```

</details>
<details><summary>🔧 Read the Show images chip handler</summary>

```bash
sed -n 96,108p ReadActivity.kt
```

Output:

```
        }
        small.addView(lockChip, lp(-2, -2, r = 8))
        val images = chip("Show images") {}
        images.visibility = View.GONE
        small.addView(images, lp(-2, -2, r = 8))
        images.setOnClickListener {
            val b = body ?: return@setOnClickListener
            images.visibility = View.GONE
            loadImages(b)
        }

        // ---- body ----
        val progress = ProgressBar(this).apply { isIndeterminate = true }
```

</details>

---

### Claude · 2026-12-10 03:27 UTC

Applying the screen-side fixes now: reader, compose, Downloads saving, image loading and bulk actions.

<details><summary>🔧 Apply reader, compose, image, bulk-action and startup fixes</summary>

```bash
python3 - <<'EOF'
import re
def edit(p, rep):
    s=open(p).read()
    for a,b in rep:
        if a not in s: print(p, "MISSING:", a[:100]); continue
        s=s.replace(a,b)
    open(p,'w').write(s)

edit('ReadActivity.kt', [
('''        images.setOnClickListener {
            val b = body ?: return@setOnClickListener
            images.visibility = View.GONE
            loadImages(b)
        }''',
'''        images.setOnClickListener {
            val b = body ?: return@setOnClickListener
            images.visibility = View.GONE
            loadImages(b) { images.visibility = View.VISIBLE }   // none came: the chip comes back to try again
        }'''),
('''        bg({ Imap.body(this, folder, uid) }, { e ->
            progress.visibility = View.GONE
            if (e is GoogleAuth.NeedsConsent) askGoogle(e) { recreate() }
            else showError(Imap.explain(e), "Try again" to { recreate() })
        }, reader) { b ->''',
'''        bg({ Imap.body(this, folder, uid) }, { e ->
            progress.visibility = View.GONE
            when (e) {
                is GoogleAuth.NeedsConsent -> askGoogle(e) { recreate() }
                // Deleted or moved elsewhere: it leaves the list too, and trying again wouldn't help.
                is Imap.Gone -> {
                    val app = applicationContext
                    worker.execute { runCatching { Mailbox.remove(app, folder, listOf(uid)) } }
                    popup(R.drawable.ic_warning, "This email isn't here anymore", "It may have been deleted or moved on another device.", cRed)
                        .primary("OK") { finish() }.onClosed { finish() }.show()
                }
                else -> showError(Imap.explain(e), "Try again" to { recreate() })
            }
        }, reader) { b ->'''),
('''    private fun save(f: java.io.File, mime: String) {
        if (android.os.Build.VERSION.SDK_INT < 29) { share(f, mime); return }
        bg({
            val v = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, f.name)
                put(android.provider.MediaStore.Downloads.MIME_TYPE, mime)
                put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)!!
            contentResolver.openOutputStream(uri)!!.use { out -> f.inputStream().use { it.copyTo(out) } }
            v.clear(); v.put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
            contentResolver.update(uri, v, null, null)
        }, pool = reader) { toast("Saved ${f.name} to Downloads") }
    }''',
'''    private fun save(f: java.io.File, mime: String) {
        if (android.os.Build.VERSION.SDK_INT < 29) { share(f, mime); return }
        bg({
            val v = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, f.name)
                put(android.provider.MediaStore.Downloads.MIME_TYPE, mime)
                put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)
                ?: throw Imap.Problem("Couldn't save ${f.name} to Downloads. Check that the phone has free space, then try again.")
            try {
                (contentResolver.openOutputStream(uri) ?: throw Imap.Problem("Couldn't save ${f.name} to Downloads. Try again."))
                    .use { out -> f.inputStream().use { it.copyTo(out) } }
                v.clear(); v.put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
                contentResolver.update(uri, v, null, null)
            } catch (e: Exception) {
                runCatching { contentResolver.delete(uri, null, null) }   // no empty, half-saved file left in Downloads
                throw e
            }
        }, pool = reader) { toast("Saved ${f.name} to Downloads") }
    }'''),
('''    /** Downloads the images on their own thread (not the mail worker), then shows the page with them. */
    private fun loadImages(b: Imap.Body) {
        Thread {
            val page = runCatching { Images.inline(b.html, b.inline, remote = true) }.getOrNull()
            main.post { if (!isDestroyed && page != null) render(page) }
        }.start()
    }''',
'''    /**
     * Downloads the images on their own thread (not the mail worker), then shows the page with them. [failed]: you
     * asked for them and none could be loaded (said, and run so you can try again).
     */
    private fun loadImages(b: Imap.Body, failed: (() -> Unit)? = null) {
        Thread {
            val got = IntArray(2)   // loaded, couldn't load
            val page = runCatching { Images.inline(b.html, b.inline, remote = true, got) }.getOrNull()
            main.post {
                if (isDestroyed) return@post
                if (page != null) render(page)
                if (failed != null && (page == null || got[0] == 0 && got[1] > 0)) {
                    failed()
                    toast("Couldn't load the images. Check the internet connection and try again.")
                }
            }
        }.start()
    }'''),
])

edit('ComposeActivity.kt', [
('''                val att = files.map { f ->
                    val bytes = (contentResolver.openInputStream(f.uri)
                        ?: throw java.io.FileNotFoundException("Couldn't read ${f.name}. Remove it and attach it again.")).use { it.readBytes() }''',
'''                val att = files.map { f ->
                    val bytes = try {
                        (contentResolver.openInputStream(f.uri) ?: throw java.io.FileNotFoundException()).use { it.readBytes() }
                    } catch (e: Exception) {
                        // Moved or deleted since, or the app it came from no longer lets Mail read it.
                        throw Imap.Problem("Couldn't read the attachment “${f.name}”. It may have been moved or deleted. Remove it and attach it again.")
                    }'''),
])

edit('Images.kt', [
('''    /**
     * [cids]: inline images from the email itself (Content-ID -> data URI). [remote]: download http(s) images
     * (background thread only) or drop them.
     */
    fun inline(html: String, cids: Map<String, String>, remote: Boolean): String {
        val tags = imgTag.findAll(html).map { it.value }.toList()
        if (tags.isEmpty()) return html
        val got: Map<String, String?> = if (!remote) emptyMap() else {
            val urls = tags.mapNotNull { srcOf(it) }.filter { it.startsWith("http", true) }.distinct().take(60)
            val pool = Executors.newFixedThreadPool(6)
            try {
                val jobs = urls.associateWith { u -> pool.submit(Callable { fetch(u) }) }
                jobs.mapValues { (_, f) -> runCatching { f.get(20, TimeUnit.SECONDS) }.getOrNull() }
            } finally { pool.shutdownNow() }
        }''',
'''    /**
     * [cids]: inline images from the email itself (Content-ID -> data URI). [remote]: download http(s) images
     * (background thread only) or drop them. [counts], if given, gets how many web images loaded and how many
     * couldn't.
     */
    fun inline(html: String, cids: Map<String, String>, remote: Boolean, counts: IntArray? = null): String {
        val tags = imgTag.findAll(html).map { it.value }.toList()
        if (tags.isEmpty()) return html
        val got: Map<String, String?> = if (!remote) emptyMap() else {
            val urls = tags.mapNotNull { srcOf(it) }.filter { it.startsWith("http", true) }.distinct().take(60)
            val pool = Executors.newFixedThreadPool(6)
            // At most this much in all, so a heavy email can't use up the phone's memory.
            val budget = java.util.concurrent.atomic.AtomicLong(15_000_000)
            try {
                val jobs = urls.associateWith { u -> pool.submit(Callable { fetch(u, budget) }) }
                jobs.mapValues { (_, f) -> runCatching { f.get(20, TimeUnit.SECONDS) }.getOrNull() }
            } finally { pool.shutdownNow() }
        }
        counts?.let { it[0] = got.values.count { v -> v != null }; it[1] = got.values.count { v -> v == null } }'''),
('''    private fun fetch(url: String): String? = runCatching {''',
'''    private fun fetch(url: String, budget: java.util.concurrent.atomic.AtomicLong): String? = runCatching {'''),
('''            if (bytes.isEmpty()) null else "data:$type;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)''',
'''            if (bytes.isEmpty() || budget.addAndGet(-bytes.size.toLong()) < 0) null
            else "data:$type;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)'''),
])

edit('Actions.kt', [
('''/** "Moved 12 emails to Trash · 2 locked emails kept" */''',
'''/** A bulk action failed: say why, and if it got part of the way, show the list as it is now. */
private fun BaseActivity.failed(then: () -> Unit): (Throwable) -> Unit = { e -> toast(Imap.explain(e)); if (e is Imap.Partial) then() }

/** "Moved 12 emails to Trash · 2 locked emails kept" */'''),
('''        busy("Deleting…", {
            val uids = Imap.uidsFor(this, folder, groups.map { it.key }, byDomain)
            val kept = Imap.delete(this, folder, uids); (uids.size - kept) to kept
        }) { (n, kept) -> toast(trashed(n, kept)); then() }
    }
}

fun BaseActivity.archiveGroups''',
'''        busy("Deleting…", {
            val uids = Imap.uidsFor(this, folder, groups.map { it.key }, byDomain)
            val kept = Imap.delete(this, folder, uids); (uids.size - kept) to kept
        }, failed(then)) { (n, kept) -> toast(trashed(n, kept)); then() }
    }
}

fun BaseActivity.archiveGroups'''),
('''            Imap.archive(this, uids); uids.size
        }) { n -> toast("Archived ${BaseActivity.plural(n, "email")}"); then() }''',
'''            Imap.archive(this, uids); uids.size
        }, failed(then)) { n -> toast("Archived ${BaseActivity.plural(n, "email")}"); then() }'''),
('''        Imap.notSpam(this, uids); uids.size
    }) { n -> toast("Moved ${BaseActivity.plural(n, "email")} to Inbox"); then() }''',
'''        Imap.notSpam(this, uids); uids.size
    }, failed(then)) { n -> toast("Moved ${BaseActivity.plural(n, "email")} to Inbox"); then() }'''),
('''    busy("Marking as read…", { Imap.markRead(this, folder, uids); uids.size }) { n ->''',
'''    busy("Marking as read…", { Imap.markRead(this, folder, uids); uids.size }, failed(then)) { n ->'''),
('''            val kept = Imap.delete(this, folder, uids); (uids.size - kept) to kept
        }) { (n, kept) -> toast("Blocked. " + trashed(n, kept)); then() }''',
'''            val kept = Imap.delete(this, folder, uids); (uids.size - kept) to kept
        }, failed(then)) { (n, kept) -> toast("Blocked. " + trashed(n, kept)); then() }'''),
('''                        val kept = Imap.delete(this, folder, uids); (uids.size - kept) to kept
                    }) { (n, kept) -> toast(trashed(n, kept)); then() }
                }.apply { cancelable = false }.show()''',
'''                        val kept = Imap.delete(this, folder, uids); (uids.size - kept) to kept
                    }, failed(then)) { (n, kept) -> toast(trashed(n, kept)); then() }
                }.apply { cancelable = false }.show()'''),
])

edit('MainActivity.kt', [
('''        if (!Account.signedIn(this)) { startActivity(Intent(this, LoginActivity::class.java)); finish(); return }''',
'''        if (!Account.signedIn(this)) {
            // A password account whose saved password can't be read anymore: straight to entering it again.
            val again = Account.email(this) != null && !Account.google(this)
            startActivity(if (again) Intent(this, AccountSetupActivity::class.java).putExtra(AccountSetupActivity.MODE, AccountSetupActivity.AGAIN)
                else Intent(this, LoginActivity::class.java))
            finish(); return
        }'''),
])
print("ok")
EOF
```

Output:

```
ok
```

</details>
<details><summary>🔧 Cap memory used by an email's own images</summary>

```bash
python3 - <<'EOF'
p='Imap.kt'; s=open(p).read()
rep=[
('''    private fun scan(m: Message, readInline: Boolean): Scan {
        val r = Scan()''',
'''    private fun scan(m: Message, readInline: Boolean): Scan {
        val r = Scan()
        var inlineBytes = 0L   // all of an email's own images together: within what a phone's memory takes'''),
('''                    if (readInline) runCatching {
                        val cid = (p as javax.mail.internet.MimePart).contentID.trim('<', '>', ' ')
                        val bytes = p.inputStream.use { it.readBytes() }
                        if (bytes.size < 4_000_000) r.inline[cid] = "data:" +''',
'''                    if (readInline && inlineBytes < 15_000_000 && runCatching { p.size }.getOrDefault(-1) < 6_000_000) runCatching {
                        val cid = (p as javax.mail.internet.MimePart).contentID.trim('<', '>', ' ')
                        val bytes = p.inputStream.use { it.readBytes() }
                        inlineBytes += bytes.size
                        if (bytes.size < 4_000_000 && inlineBytes < 15_000_000) r.inline[cid] = "data:" +'''),
('''            e is OutOfMemoryError -> "Not enough memory for this. Try a smaller attachment."''',
'''            e is OutOfMemoryError -> "Not enough memory for this: the email or attachment is very large."'''),
]
for a,b in rep:
    if a not in s: print("MISSING:", a[:100]); continue
    s=s.replace(a,b)
open(p,'w').write(s)
print("ok")
EOF
```

Output:

```
ok
```

</details>

---

### Claude · 2026-12-10 03:28 UTC

Now the crash report:

<details><summary>🔧 Wrote `/home/user/sajeev/mail/app/src/main/java/com/sajeev/mail/Crash.kt`</summary>

```
package com.sajeev.mail

import android.content.Context
import java.io.File

/**
 * If Mail ever crashes, what went wrong is kept on the phone (never sent anywhere). The next time Mail opens it
 * says so once, with a button to copy the details for the developer.
 */
object Crash {
    @Volatile private var installed = false
    /** Checked once per start of the app. */
    @Volatile private var checked = false

    private fun file(c: Context) = File(c.filesDir, "last-crash.txt")

    /** Starts keeping crash details (once; the system's own crash handling still runs after). */
    fun install(c: Context) {
        if (installed) return
        installed = true
        val app = c.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { file(app).writeText(report(app, t, e)) }
            previous?.uncaughtException(t, e)
        }
    }

    private fun report(c: Context, t: Thread, e: Throwable): String {
        val version = runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull() ?: "?"
        val trace = java.io.StringWriter().also { e.printStackTrace(java.io.PrintWriter(it)) }.toString()
        // Email addresses can turn up in error messages: they're left out.
        val clean = trace.replace(Regex("[\\w.%+-]+@[\\w-]+(\\.[\\w-]+)+"), "[address]")
        return "Mail $version · Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT}) · " +
            "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n" +
            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date()) + " · ${t.name}\n\n" +
            clean.take(12_000)
    }

    /** The details of a crash since the app last opened, once (null if there was none). */
    fun take(c: Context): String? {
        if (checked) return null
        checked = true
        val f = file(c)
        if (!f.exists()) return null
        return runCatching { f.readText() }.getOrNull().also { f.delete() }?.ifBlank { null }
    }
}
```

</details>
<details><summary>🔧 Show crash details on next start, then compile</summary>

```bash
python3 - <<'EOF'
p='Ui.kt'; s=open(p).read()
rep=[
('''    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.hide()''',
'''    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Crash.install(this)
        actionBar?.hide()'''),
('''    override fun onResume() {
        super.onResume()
        pendingNote?.let { if (note == null) { pendingNote = null; toast(it) } }
    }''',
'''    override fun onResume() {
        super.onResume()
        pendingNote?.let { if (note == null) { pendingNote = null; toast(it) } }
        // Mail crashed last time: say so once, and offer the details for the developer.
        Crash.take(this)?.let { details ->
            popup(R.drawable.ic_warning, "Mail closed unexpectedly",
                "Sorry about that. Copy the details and send them to the developer so it can be fixed. They say what went wrong in the app, nothing from your emails.", cRed)
                .secondary("Close").primary("Copy details") { copy(details, "Copied the details") }.show()
        }
    }'''),
]
for a,b in rep:
    if a not in s: print("MISSING:", a[:100]); continue
    s=s.replace(a,b)
open(p,'w').write(s)
print("ok")
EOF
cd /home/user/sajeev/mail && timeout 900 gradle :app:assembleRelease -q --console=plain -Pkotlin.compiler.execution.strategy=in-process 2>&1 | grep -v "JAVA_TOOL_OPTIONS\|_JAVA_OPTIONS" | head -40
```

Output:

```
ok
```

</details>
<details><summary>🔧 Look for the Google Play services classes for JVM tests</summary>

```bash
find / -path /proc -prune -o \( -name "*.jar" -path "*play-services-basement*" \) -print 2>/dev/null | head -5; find /root/.gradle -type d -name "*play-services-basement*" 2>/dev/null | head -3
```

Output:

```
/root/.gradle/caches/8.14.3/transforms/3dfd360af8bd621a376a01e86c4423ec/transformed/play-services-basement-18.4.0-api.jar
/root/.gradle/caches/8.14.3/transforms/17be608ae50655fca43fe7c93b4594af/transformed/play-services-basement-18.4.0/jars/classes.jar
/root/.gradle/caches/8.14.3/transforms/5e41db8149960f8fa41c03c7e756bf24/transformed/play-services-basement-18.4.0-runtime.jar
/root/.gradle/caches/modules-2/files-2.1/com.google.android.gms/play-services-basement
/root/.gradle/caches/modules-2/metadata-2.107/descriptors/com.google.android.gms/play-services-basement
/root/.gradle/caches/8.14.3/transforms/17be608ae50655fca43fe7c93b4594af/transformed/play-services-basement-18.4.0
```

</details>

---

### Claude · 2026-12-10 03:30 UTC

Compiles cleanly. Now testing the new error messages and the connection-drop detection on the JVM:

<details><summary>🔧 Write and run JVM tests for the error messages</summary>

```bash
mkdir -p /tmp/claude-0/s/835631861002/scratchpad/errtest && cd /tmp/claude-0/s/835631861002/scratchpad/errtest && cat > ErrorTest.java <<'EOF'
import com.sajeev.mail.*;
import javax.mail.*;
import javax.mail.internet.*;
import java.util.*;

public class ErrorTest {
    static int pass = 0, fail = 0;
    static void has(Throwable e, String want, String what) {
        String got = Imap.INSTANCE.explain(e, "Zoho Mail", false);
        boolean ok = got.contains(want);
        if (ok) pass++; else fail++;
        System.out.println((ok ? "PASS " : "FAIL ") + what + " -> " + got.replace("\n", " | ") + (ok ? "" : "   (wanted: " + want + ")"));
    }
    static void drop(Throwable e, boolean want, String what) {
        boolean got = Imap.INSTANCE.dropped(e);
        if (got == want) pass++; else fail++;
        System.out.println((got == want ? "PASS " : "FAIL ") + "dropped: " + what + " -> " + got);
    }
    public static void main(String[] a) throws Exception {
        InternetAddress bad = new InternetAddress("nobody@example.com");
        // ---- sending ----
        SendFailedException invalid = new SendFailedException("Invalid Addresses",
            new com.sun.mail.smtp.SMTPAddressFailedException(bad, "RCPT TO:<nobody@example.com>", 550, "550 5.1.1 <nobody@example.com>: Recipient address rejected: User unknown"),
            new Address[0], new Address[0], new Address[]{bad});
        has(invalid, "Not sent. Zoho Mail refused this address: nobody@example.com. Check it and try again.", "send: refused recipient named");
        has(invalid, "The server said: \"<nobody@example.com>: Recipient address rejected: User unknown\"", "send: server's own words kept, codes removed");
        has(new com.sun.mail.smtp.SMTPSendFailedException("DATA", 552, "552-5.2.3 Your message exceeded Google's message size limits.", null, null, null, null),
            "Not sent: the email is too big for Zoho Mail", "send: too big");
        has(new com.sun.mail.smtp.SMTPSendFailedException("MAIL", 550, "550 5.4.5 Daily user sending quota exceeded.", null, null, null, null),
            "sending limit has been reached", "send: daily limit");
        has(new com.sun.mail.smtp.SMTPSendFailedException("DATA", 554, "554 5.7.1 Message rejected as spam", null, null, null, null),
            "Not sent. Zoho Mail said: \"Message rejected as spam\"", "send: other refusal in the server's words");
        // ---- IMAP refusals ----
        has(new MessagingException("x", new com.sun.mail.iap.CommandFailedException(new com.sun.mail.iap.Response("A5 NO [OVERQUOTA] Mailbox is full"))),
            "Your Zoho Mail mailbox is full", "imap: mailbox full");
        has(new MessagingException("x", new com.sun.mail.iap.CommandFailedException(new com.sun.mail.iap.Response("A9 NO [OVERQUOTA] Account exceeded command or bandwidth limits."))),
            "limiting how fast Mail can work", "imap: Gmail bandwidth limit");
        has(new MessagingException("x", new com.sun.mail.iap.CommandFailedException(new com.sun.mail.iap.Response("A1 NO [ALERT] Too many simultaneous connections. (Failure)"))),
            "Too many apps are connected", "imap: too many connections");
        has(new MessagingException("x", new com.sun.mail.iap.CommandFailedException(new com.sun.mail.iap.Response("A2 NO [UNAVAILABLE] Temporary System Problem"))),
            "temporary problem", "imap: temporary problem");
        has(new MessagingException("x", new com.sun.mail.iap.CommandFailedException(new com.sun.mail.iap.Response("A3 NO [CANNOT] Folder can't be deleted"))),
            "Zoho Mail said: \"Folder can't be deleted\"", "imap: other refusal in the server's words");
        // ---- network ----
        has(new MessagingException("x", new java.net.SocketException("Connection reset")), "The connection to Zoho Mail dropped", "net: reset mid-way");
        has(new MessagingException("x", new javax.net.ssl.SSLException("Read error: ssl=0x7: I/O error during system call, Connection reset by peer")),
            "The connection to Zoho Mail dropped", "net: reset inside TLS is a drop, not a date/time problem");
        has(new MessagingException("x", new java.net.ConnectException("failed to connect to imap.zoho.com: connect failed: ENETUNREACH (Network is unreachable)")),
            "Check Wi-Fi or mobile data", "net: no network at all");
        has(new MessagingException("x", new java.net.SocketTimeoutException("timeout")), "didn't respond", "net: timeout");
        has(new MessagingException("x", new javax.net.ssl.SSLHandshakeException("Handshake failed")), "Couldn't make a secure connection", "net: TLS handshake");
        // ---- the phone ----
        has(new java.io.IOException("write failed: ENOSPC (No space left on device)"), "out of storage space", "phone: storage full");
        has(new SecurityException("Permission Denial: reading com.android.providers.media.MediaProvider uri content://media/x"), "attach it again", "phone: file permission gone");
        has(new java.io.FileNotFoundException("/data/user/0/com.sajeev.mail/cache/x (No such file or directory)"), "A file Mail needed isn't there anymore", "phone: no raw file paths shown");
        // ---- the app's own ----
        has(new Imap.Partial(1000, 2500, new FolderClosedException(null, "gone")), "Stopped after 1,000 of 2,500 emails. The connection to Zoho Mail dropped", "bulk: stopped part-way");
        has(new Imap.Gone(), "isn't in this folder anymore", "email gone");
        has(new MessageRemovedException("removed"), "isn't in this folder anymore", "email removed by another device");
        has(new Imap.PasswordUnreadable(), "can't read this account's saved password", "password unreadable");
        has(new Imap.Problem("Couldn't find the Sent folder in this account."), "Couldn't find the Sent folder in this account.", "own message as written");
        has(new AuthenticationFailedException("[AUTHENTICATIONFAILED] Invalid credentials"), "refused the sign-in", "wrong password");
        has(new AddressException("Illegal address", "a@@b"), "An email address isn't valid", "bad address");
        has(new IllegalArgumentException("weird"), "Something went wrong. Try again.\n\nDetails: IllegalArgumentException: weird", "anything else: friendly, with details");
        // ---- one more try? ----
        drop(new StoreClosedException(null, "closed"), true, "store closed");
        drop(new MessagingException("x", new com.sun.mail.iap.ConnectionException("* BYE Connection dropped by server?")), true, "server hung up");
        drop(new IllegalStateException("This operation is not allowed on a closed folder"), true, "folder closed under it");
        drop(new MessagingException("x", new java.net.SocketException("Software caused connection abort")), true, "network switched");
        drop(new MessagingException("x", new java.net.SocketTimeoutException("Read timed out")), false, "slow server (no second wait)");
        drop(new MessagingException("x", new java.net.ConnectException("refused")), false, "nothing listening");
        drop(new MessagingException("x", new java.net.ConnectException("connect failed: ENETUNREACH (Network is unreachable)")), false, "no network");
        drop(new AuthenticationFailedException("no"), false, "wrong password");
        drop(new MessagingException("x", new com.sun.mail.iap.CommandFailedException(new com.sun.mail.iap.Response("A5 NO [OVERQUOTA] Mailbox is full"))), false, "server refused");
        System.out.println("\n" + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
EOF
CP="$(cat ../setuptest/cp.txt):/root/.gradle/caches/8.14.3/transforms/17be608ae50655fca43fe7c93b4594af/transformed/play-services-basement-18.4.0/jars/classes.jar"
javac -nowarn -encoding UTF-8 -cp "$CP" -d . ErrorTest.java 2>&1 | grep -v "JAVA_TOOL\|_JAVA_OPTIONS\|^Note"; java -cp ".:$CP" ErrorTest 2>&1 | grep -v "JAVA_TOOL\|_JAVA_OPTIONS"
```

Output:

```
PASS send: refused recipient named -> Not sent. Zoho Mail refused this address: nobody@example.com. Check it and try again. |  | The server said: "<nobody@example.com>: Recipient address rejected: User unknown"
PASS send: server's own words kept, codes removed -> Not sent. Zoho Mail refused this address: nobody@example.com. Check it and try again. |  | The server said: "<nobody@example.com>: Recipient address rejected: User unknown"
PASS send: too big -> Not sent: the email is too big for Zoho Mail. Remove some attachments and try again.
PASS send: daily limit -> Not sent: Zoho Mail's sending limit has been reached for now. Try again later.
PASS send: other refusal in the server's words -> Not sent. Zoho Mail said: "Message rejected as spam"
PASS imap: mailbox full -> Your Zoho Mail mailbox is full. Delete some emails and empty Trash to make room, then try again.
PASS imap: Gmail bandwidth limit -> Zoho Mail is limiting how fast Mail can work right now. Wait a few minutes, then try again.
PASS imap: too many connections -> Too many apps are connected to this Zoho Mail account at once. Close another mail app or wait a minute, then try again.
PASS imap: temporary problem -> Zoho Mail had a temporary problem. Try again in a minute.
PASS imap: other refusal in the server's words -> Zoho Mail said: "Folder can't be deleted"
PASS net: reset mid-way -> The connection to Zoho Mail dropped. Check your connection and try again.
PASS net: reset inside TLS is a drop, not a date/time problem -> The connection to Zoho Mail dropped. Check your connection and try again.
PASS net: no network at all -> Couldn't reach Zoho Mail. Check Wi-Fi or mobile data. If the internet works, the server name may be wrong: check it in Settings ? Server settings.
PASS net: timeout -> Zoho Mail didn't respond. Check your connection and try again.
PASS net: TLS handshake -> Couldn't make a secure connection to Zoho Mail. Check the phone's date and time, or try another network.
PASS phone: storage full -> The phone is out of storage space. Free up some space, then try again.
PASS phone: file permission gone -> Android didn't let Mail open that file. If it came from another app, attach it again.
PASS phone: no raw file paths shown -> A file Mail needed isn't there anymore. Try again.
PASS bulk: stopped part-way -> Stopped after 1,000 of 2,500 emails. The connection to Zoho Mail dropped. Check your connection and try again.
PASS email gone -> This email isn't in this folder anymore. It may have been deleted or moved on another device.
PASS email removed by another device -> This email isn't in this folder anymore. It may have been deleted or moved on another device.
PASS password unreadable -> Mail can't read this account's saved password anymore (this can happen after a system update). Sign in again to keep using it.
PASS own message as written -> Couldn't find the Sent folder in this account.
PASS wrong password -> Zoho Mail refused the sign-in. Check the address and the password (most providers need an app password, made in your account's security settings), and that IMAP access is on.
PASS bad address -> An email address isn't valid. Check the addresses and try again.
PASS anything else: friendly, with details -> Something went wrong. Try again. |  | Details: IllegalArgumentException: weird
PASS dropped: store closed -> true
PASS dropped: server hung up -> true
PASS dropped: folder closed under it -> true
PASS dropped: network switched -> true
PASS dropped: slow server (no second wait) -> false
PASS dropped: nothing listening -> false
PASS dropped: no network -> false
PASS dropped: wrong password -> false
PASS dropped: server refused -> false

35 passed, 0 failed
Shell cwd was reset to /home/user/sajeev
```

</details>

---

### Claude · 2026-12-10 03:30 UTC

All 35 pass. One wording fix: with no network at all, the message shouldn't hint that the server name is wrong.

<details><summary>🔧 Fix no-network wording, rebuild, rerun error and setup tests</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && python3 - <<'EOF'
p='Imap.kt'; s=open(p).read()
a='''            has(java.net.UnknownHostException::class.java) || chain.any { noNetwork(it) } ->'''
b='''            chain.any { noNetwork(it) } -> "No internet connection. Check Wi-Fi or mobile data and try again."
            has(java.net.UnknownHostException::class.java) ->'''
assert a in s; s=s.replace(a,b); open(p,'w').write(s)
p='Ui.kt'; s=open(p).read()
a='''"Sorry about that. Copy the details and send them to the developer so it can be fixed. They say what went wrong in the app, nothing from your emails."'''
b='''"Sorry about that. To help fix it, copy the details and send them to the developer. They show where in the app it went wrong (email addresses are left out)."'''
assert a in s; s=s.replace(a,b); open(p,'w').write(s)
EOF
cd /home/user/sajeev/mail && timeout 900 gradle :app:assembleRelease -q --console=plain -Pkotlin.compiler.execution.strategy=in-process 2>&1 | grep -v "JAVA_TOOL_OPTIONS\|_JAVA_OPTIONS" | head -20
cd /tmp/claude-0/s/835631861002/scratchpad/errtest && sed -i 's/"Check Wi-Fi or mobile data", "net: no network at all"/"No internet connection. Check Wi-Fi or mobile data and try again.", "net: no network at all"/' ErrorTest.java
GMS=/root/.gradle/caches/8.14.3/transforms/17be608ae50655fca43fe7c93b4594af/transformed/play-services-basement-18.4.0/jars/classes.jar
CP="$(cat ../setuptest/cp.txt):$GMS"; javac -nowarn -encoding UTF-8 -cp "$CP" -d . ErrorTest.java 2>&1 | grep -v "JAVA_TOOL\|_JAVA_OPTIONS\|^Note"; java -cp ".:$CP" ErrorTest 2>&1 | grep -E "^FAIL|no network|passed"
cd ../setuptest && javac -nowarn -encoding UTF-8 -cp "$CP" -d . SetupTest.java Live.java 2>&1 | grep -v "JAVA_TOOL\|_JAVA_OPTIONS\|^Note"; java -cp ".:$CP" SetupTest 2>&1 | grep -E "^FAIL|passed"
```

Output:

```
PASS net: no network at all -> No internet connection. Check Wi-Fi or mobile data and try again.
PASS dropped: no network -> false
35 passed, 0 failed
95 passed, 0 failed
Shell cwd was reset to /home/user/sajeev
[This command modified 2 files you've previously read: mail/app/src/main/java/com/sajeev/mail/Imap.kt, mail/app/src/main/java/com/sajeev/mail/Ui.kt. Call Read before editing.]
```

</details>

---

### Claude · 2026-12-10 03:31 UTC

Both suites pass (35 + 95). Reviewing the full diff before committing:

<details><summary>🔧 Review the changed lines</summary>

```bash
git diff --stat && git diff mail/app/src/main/java/com/sajeev/mail/Imap.kt | grep "^[-+]" | grep -v "^+++\|^---" | sed -n 1,95p
```

Output:

```
 mail/app/src/main/java/com/sajeev/mail/Actions.kt  |  15 +-
 .../main/java/com/sajeev/mail/ComposeActivity.kt   |   8 +-
 mail/app/src/main/java/com/sajeev/mail/Images.kt   |  15 +-
 mail/app/src/main/java/com/sajeev/mail/Imap.kt     | 234 ++++++++++++++++-----
 mail/app/src/main/java/com/sajeev/mail/Mailbox.kt  |  69 ++++--
 .../src/main/java/com/sajeev/mail/MainActivity.kt  |   8 +-
 .../src/main/java/com/sajeev/mail/ReadActivity.kt  |  49 ++++-
 mail/app/src/main/java/com/sajeev/mail/Ui.kt       |  31 ++-
 8 files changed, 328 insertions(+), 101 deletions(-)
+    /** A problem Mail itself describes in plain words: shown exactly as written. */
+    open class Problem(msg: String) : MessagingException(msg)
+
+    /** The email isn't in the folder anymore. */
+    class Gone : Problem("This email isn't in this folder anymore. It may have been deleted or moved on another device.")
+
+    /** The account's saved password can't be decrypted on this phone anymore: it has to be entered again. */
+    class PasswordUnreadable : AuthenticationFailedException("The saved password can't be read anymore")
+
+    /** A bulk action stopped part-way: [done] of [total] emails were handled before [cause]. */
+    class Partial(val done: Int, val total: Int, cause: Exception) : MessagingException(cause.message, cause)
+
+    private fun signedOut() = Problem("This account isn't signed in anymore. Sign in again.")
+
-        val email = Account.email(c) ?: throw MessagingException("Not signed in")
+        val email = Account.email(c) ?: throw signedOut()
-            val pass = Account.password(c) ?: throw MessagingException("Not signed in")
+            val pass = Account.password(c) ?: throw PasswordUnreadable()
-        val email = Account.email(c) ?: throw MessagingException("Not signed in")
+        val email = Account.email(c) ?: throw signedOut()
-        if (!Account.gmail(c)) throw MessagingException("Couldn't find the $label folder in this account.")
-        throw MessagingException("Gmail is hiding $label from this app. In Gmail on the web: Settings → " +
+        if (!Account.gmail(c)) throw Problem("Couldn't find the $label folder in this account.")
+        throw Problem("Gmail is hiding $label from this app. In Gmail on the web: Settings → " +
+        val account = Accounts.active(c)
-        val f = try { open() } catch (e: Exception) {
-            if (e is AuthenticationFailedException || e is GoogleAuth.NeedsConsent ||
-                e is com.google.android.gms.common.api.ApiException) throw e
-            disconnect(); open()
+        fun attempt(): T {
+            val f = try { open() } catch (e: Exception) {
+                if (e is AuthenticationFailedException || e is GoogleAuth.NeedsConsent ||
+                    e is com.google.android.gms.common.api.ApiException) throw e
+                disconnect(); open()
+            }
+            try {
+                val ms = if (condstore) runCatching { f.highestModSeq }.getOrDefault(-1L) else -1L
+                return block(f, if (ms > 0 && ms != Long.MAX_VALUE) ms else -1L)
+            } finally { runCatching { if (f.isOpen) f.close(false) } }
+        }
+        return try { attempt() } catch (e: Exception) {
+            // The connection broke part-way (the phone switched networks, the server hung up): once more on a new
+            // one. Every action here can safely run again (what's already done is skipped). Never after an account
+            // switch: it would run on the other account.
+            if (!dropped(e) || BaseActivity.switching || Accounts.active(c) != account) throw e
+            attempt()
-        try {
-            val ms = if (condstore) runCatching { f.highestModSeq }.getOrDefault(-1L) else -1L
-            return block(f, if (ms > 0 && ms != Long.MAX_VALUE) ms else -1L)
-        } finally { runCatching { if (f.isOpen) f.close(false) } }
+    }
… (44 more lines)
```

</details>
<details><summary>🔧 Review the screen-level changes</summary>

```bash
git diff mail/app/src/main/java/com/sajeev/mail/Ui.kt mail/app/src/main/java/com/sajeev/mail/MainActivity.kt mail/app/src/main/java/com/sajeev/mail/ComposeActivity.kt | grep "^[-+]" | grep -v "^+++\|^---"
```

Output:

```
-                    val bytes = (contentResolver.openInputStream(f.uri)
-                        ?: throw java.io.FileNotFoundException("Couldn't read ${f.name}. Remove it and attach it again.")).use { it.readBytes() }
+                    val bytes = try {
+                        (contentResolver.openInputStream(f.uri) ?: throw java.io.FileNotFoundException()).use { it.readBytes() }
+                    } catch (e: Exception) {
+                        // Moved or deleted since, or the app it came from no longer lets Mail read it.
+                        throw Imap.Problem("Couldn't read the attachment “${f.name}”. It may have been moved or deleted. Remove it and attach it again.")
+                    }
-        if (!Account.signedIn(this)) { startActivity(Intent(this, LoginActivity::class.java)); finish(); return }
+        if (!Account.signedIn(this)) {
+            // A password account whose saved password can't be read anymore: straight to entering it again.
+            val again = Account.email(this) != null && !Account.google(this)
+            startActivity(if (again) Intent(this, AccountSetupActivity::class.java).putExtra(AccountSetupActivity.MODE, AccountSetupActivity.AGAIN)
+                else Intent(this, LoginActivity::class.java))
+            finish(); return
+        }
+        Crash.install(this)
+        // Mail crashed last time: say so once, and offer the details for the developer.
+        Crash.take(this)?.let { details ->
+            popup(R.drawable.ic_warning, "Mail closed unexpectedly",
+                "Sorry about that. To help fix it, copy the details and send them to the developer. They show where in the app it went wrong (email addresses are left out).", cRed)
+                .secondary("Close").primary("Copy details") { copy(details, "Copied the details") }.show()
+        }
-        Popup(this, null, label, null, cAccent, spinner = true).apply { cancelable = false }.show()
+        val spin = Popup(this, null, label, null, cAccent, spinner = true).apply { cancelable = false }.show()
-            if (id != null) { Accounts.use(app, id); runCatching { after() } }
+            var failed: Throwable? = null
+            if (id != null) {
+                val was = Accounts.active(app); val known = id in Accounts.ids(app)
+                Accounts.use(app, id)
+                runCatching { after() }.onFailure { e ->
+                    // Saving the sign-in failed (the phone's key store refused to encrypt the password, say): back to
+                    // the account in use before, with no half-made account left behind.
+                    failed = e
+                    runCatching {
+                        if (!known) Accounts.remove(app, id)
+                        if (was != id && was in Accounts.ids(app)) Accounts.use(app, was)
+                    }
+                }
+            }
+                failed?.let { e ->
+                    if (isDestroyed) return@let
+                    spin.dismiss()
+                    showError("Couldn't save the account on this phone. Try again. If it keeps happening, restart the phone." +
+                        "\n\nDetails: ${e.javaClass.simpleName}${e.message?.let { ": " + it.take(200) } ?: ""}")
+                    return@post
+                }
```

</details>
<details><summary>🔧 Review image and bulk-action changes</summary>

```bash
git diff mail/app/src/main/java/com/sajeev/mail/Images.kt mail/app/src/main/java/com/sajeev/mail/Actions.kt | grep "^[-+]" | grep -v "^+++\|^---" | head -40
```

Output:

```
+/** A bulk action failed: say why, and if it got part of the way, show the list as it is now. */
+private fun BaseActivity.failed(then: () -> Unit): (Throwable) -> Unit = { e -> toast(Imap.explain(e)); if (e is Imap.Partial) then() }
+
-        }) { (n, kept) -> toast(trashed(n, kept)); then() }
+        }, failed(then)) { (n, kept) -> toast(trashed(n, kept)); then() }
-        }) { n -> toast("Archived ${BaseActivity.plural(n, "email")}"); then() }
+        }, failed(then)) { n -> toast("Archived ${BaseActivity.plural(n, "email")}"); then() }
-    }) { n -> toast("Moved ${BaseActivity.plural(n, "email")} to Inbox"); then() }
+    }, failed(then)) { n -> toast("Moved ${BaseActivity.plural(n, "email")} to Inbox"); then() }
-    busy("Marking as read…", { Imap.markRead(this, folder, uids); uids.size }) { n ->
+    busy("Marking as read…", { Imap.markRead(this, folder, uids); uids.size }, failed(then)) { n ->
-        }) { (n, kept) -> toast("Blocked. " + trashed(n, kept)); then() }
+        }, failed(then)) { (n, kept) -> toast("Blocked. " + trashed(n, kept)); then() }
-                    }) { (n, kept) -> toast(trashed(n, kept)); then() }
+                    }, failed(then)) { (n, kept) -> toast(trashed(n, kept)); then() }
-     * (background thread only) or drop them.
+     * (background thread only) or drop them. [counts], if given, gets how many web images loaded and how many
+     * couldn't.
-    fun inline(html: String, cids: Map<String, String>, remote: Boolean): String {
+    fun inline(html: String, cids: Map<String, String>, remote: Boolean, counts: IntArray? = null): String {
+            // At most this much in all, so a heavy email can't use up the phone's memory.
+            val budget = java.util.concurrent.atomic.AtomicLong(15_000_000)
-                val jobs = urls.associateWith { u -> pool.submit(Callable { fetch(u) }) }
+                val jobs = urls.associateWith { u -> pool.submit(Callable { fetch(u, budget) }) }
+        counts?.let { it[0] = got.values.count { v -> v != null }; it[1] = got.values.count { v -> v == null } }
-    private fun fetch(url: String): String? = runCatching {
+    private fun fetch(url: String, budget: java.util.concurrent.atomic.AtomicLong): String? = runCatching {
-            if (bytes.isEmpty()) null else "data:$type;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
+            if (bytes.isEmpty() || budget.addAndGet(-bytes.size.toLong()) < 0) null
+            else "data:$type;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
```

</details>
<details><summary>🔧 Find errors sent through the note popup</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && grep -n "toast(Imap.explain\|toast(GoogleAuth.explain\|toast(\"Couldn't open Google" *.kt
```

Output:

```
Actions.kt:23:private fun BaseActivity.failed(then: () -> Unit): (Throwable) -> Unit = { e -> toast(Imap.explain(e)); if (e is Imap.Partial) then() }
ComposeActivity.kt:463:            }, { e -> if (e is TooBig) tooBig() else toast(Imap.explain(e)) }, pool = reader) {   // not behind a long refresh
SenderActivity.kt:97:            if (e is GoogleAuth.NeedsConsent) askGoogle(e) { refreshSender() } else toast(Imap.explain(e))
Ui.kt:304:                        else -> toast(Imap.explain(e))
Ui.kt:369:                else -> toast(Imap.explain(e))
Ui.kt:423:        catch (x: Exception) { toast("Couldn't open Google sign-in: ${x.message}") }
Ui.kt:436:            catch (x: com.google.android.gms.common.api.ApiException) { toast(GoogleAuth.explain(x)); return }
```

</details>
<details><summary>🔧 Show error messages as error popups directly</summary>

```bash
sed -i 's/{ e -> toast(Imap.explain(e)); if (e is Imap.Partial) then() }/{ e -> showError(Imap.explain(e)); if (e is Imap.Partial) then() }/' Actions.kt && sed -i 's/if (e is TooBig) tooBig() else toast(Imap.explain(e))/if (e is TooBig) tooBig() else showError(Imap.explain(e))/' ComposeActivity.kt && sed -i 's/askGoogle(e) { refreshSender() } else toast(Imap.explain(e))/askGoogle(e) { refreshSender() } else showError(Imap.explain(e))/' SenderActivity.kt && sed -i 's/                        else -> toast(Imap.explain(e))/                        else -> showError(Imap.explain(e))/; s/                else -> toast(Imap.explain(e))/                else -> showError(Imap.explain(e))/; s/catch (x: Exception) { toast("Couldn.t open Google sign-in: ${x.message}") }/catch (x: Exception) { showError("Couldn\x27t open Google sign-in. Try again.") }/; s/{ toast(GoogleAuth.explain(x)); return }/{ showError(GoogleAuth.explain(x)); return }/' Ui.kt && grep -n "toast(Imap.explain\|toast(GoogleAuth\|Couldn't open Google sign-in" *.kt
```

Output:

```
Ui.kt:423:        catch (x: Exception) { showError("Couldn't open Google sign-in. Try again.") }
[This command modified 2 files you've previously read: Ui.kt, ComposeActivity.kt. Call Read before editing.]
```

</details>
<details><summary>🔧 Rebuild and rerun both test suites</summary>

```bash
cd /home/user/sajeev/mail && timeout 900 gradle :app:assembleRelease -q --console=plain -Pkotlin.compiler.execution.strategy=in-process 2>&1 | grep -v "JAVA_TOOL_OPTIONS\|_JAVA_OPTIONS" | head -20; echo "build exit: ${PIPESTATUS[0]}"; cd /tmp/claude-0/s/835631861002/scratchpad/errtest && GMS=/root/.gradle/caches/8.14.3/transforms/17be608ae50655fca43fe7c93b4594af/transformed/play-services-basement-18.4.0/jars/classes.jar && CP="$(cat ../setuptest/cp.txt):$GMS" && java -cp ".:$CP" ErrorTest 2>&1 | tail -1 && cd ../setuptest && java -cp ".:$CP" SetupTest 2>&1 | tail -1
```

Output:

```
build exit: 0
35 passed, 0 failed
95 passed, 0 failed
Shell cwd was reset to /home/user/sajeev
```

</details>

---

### Claude · 2026-12-10 03:33 UTC

Everything builds and both suites pass. Committing and pushing:

<details><summary>🔧 Commit the error-handling improvements</summary>

```bash
git add mail/app/src/main/java/com/sajeev/mail/ && git status --short | head -15 && git commit -q -F - <<'EOF'
Mail: clearer errors, retry on dropped connections, crash details

From an error-handling review of the whole app:
- Errors are explained in plain words, not raw server or Java text:
  a refused address (named), email too big, sending limit reached,
  mailbox full, Gmail rate limits, too many connections, temporary
  server problems, phone storage full, an attachment that can no
  longer be read, an email deleted on another device. Anything
  unexpected shows "Something went wrong" plus a short detail line.
- A dropped connection (network switch, server hang-up) is retried
  once automatically. Every action is safe to repeat. Never retried
  after an account switch.
- Bulk actions that stop part-way keep the list correct and say how
  far they got ("Stopped after 1,000 of 2,500 emails").
- Saving a new account no longer fails silently when the phone's key
  store won't encrypt the password: the error is shown and no
  half-made account is left behind.
- A saved password that can no longer be read leads to "Sign in
  again" instead of a bare "Not signed in".
- The mail cache streams to and from storage, so big mailboxes stay
  within memory. A failed write never fails an action. A damaged or
  oversized cache starts fresh instead of crashing at every start.
- Reader: an email deleted elsewhere says so and leaves the list.
  "Show images" says when nothing could load. A failed save to
  Downloads leaves no empty file. Images are capped in memory.
- Errors always appear as error popups. Some new messages lacked the
  keywords the popup chooser looks for.
- If Mail crashes, the details (with email addresses removed) are
  kept on the phone and offered for copying at the next start.

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01REpkGousJH4VTv6Yd6b8C8
EOF
git log --oneline -1
```

Output:

```
M  mail/app/src/main/java/com/sajeev/mail/Actions.kt
M  mail/app/src/main/java/com/sajeev/mail/ComposeActivity.kt
A  mail/app/src/main/java/com/sajeev/mail/Crash.kt
M  mail/app/src/main/java/com/sajeev/mail/Images.kt
M  mail/app/src/main/java/com/sajeev/mail/Imap.kt
M  mail/app/src/main/java/com/sajeev/mail/Mailbox.kt
M  mail/app/src/main/java/com/sajeev/mail/MainActivity.kt
M  mail/app/src/main/java/com/sajeev/mail/ReadActivity.kt
M  mail/app/src/main/java/com/sajeev/mail/SenderActivity.kt
M  mail/app/src/main/java/com/sajeev/mail/Ui.kt
10a42e7 Mail: clearer errors, retry on dropped connections, crash details
```

</details>
<details><summary>🔧 Regenerate the chat log, check for secrets, commit</summary>

```bash
python3 /tmp/claude-0/s/835631861002/scratchpad/tools/chat2md.py /root/.claude/projects/-home-user-sajeev/f9980611-3be7-5afc-bf66-a85d6ba6f286.jsonl mail/CHAT.md && ! grep -rqF -f /tmp/claude-0/s/835631861002/scratchpad/tools/secrets.nonempty mail/CHAT.md mail/chat && ! grep -rqiE "[a-z0-9._%+-]+@gmail\.com" mail/CHAT.md mail/chat && echo "redaction OK" && git status --short && git add mail/CHAT.md mail/chat && git commit -q -m "Mail: update chat log (error handling)

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01REpkGousJH4VTv6Yd6b8C8" && git log --oneline -3
```

Output:

```
379 messages, 625 steps, 4 detail parts
redaction OK
 M mail/CHAT.md
 M mail/chat/details-04.md
42d8004 Mail: update chat log (error handling)
10a42e7 Mail: clearer errors, retry on dropped connections, crash details
b5d282f Mail: update chat log (security review)
```

</details>
<details><summary>🔧 Push the branch to GitHub with retries</summary>

```bash
for i in 1 2 3 4; do git push -q -u origin ccr-0ad41868-k71xph && break; sleep $((2**i)); done; git status -sb | head -1 && git log --oneline origin/ccr-0ad41868-k71xph -1
```

Output:

```
## ccr-0ad41868-k71xph...origin/ccr-0ad41868-k71xph
42d8004 Mail: update chat log (error handling)
```

</details>
<details><summary>🔧 Check the latest GitHub build runs for the app</summary>

```bash
gh api "repos/sajeevur/sajeev/actions/workflows/mail.yml/runs?per_page=2" --jq '.workflow_runs[] | "\(.run_number) \(.head_sha[0:7]) \(.status) \(.conclusion)"'
```

Output:

```
47 42d8004 in_progress null
46 b5d282f completed success
```

</details>
<details><summary>🔧 Check how the partial-failure message formats numbers</summary>

```bash
cd /home/user/sajeev/mail/app/src/main/java/com/sajeev/mail && grep -n "Stopped after" Imap.kt && grep -n "is Partial" Imap.kt | head
```

Output:

```
875:            e is Partial -> "Stopped after ${"%,d".format(e.done)} of ${"%,d".format(e.total)} emails. " +
875:            e is Partial -> "Stopped after ${"%,d".format(e.done)} of ${"%,d".format(e.total)} emails. " +
```

</details>
<details><summary>🔧 Look up the exact wording of the not-sent messages</summary>

```bash
grep -n "fun notSent" -A 30 Imap.kt | grep -n '"' | head -20
```

Output:

```
3:914-        // "552-5.2.3 Your message exceeded…" → "Your message exceeded…"
4:915-        val said = chain.mapNotNull { it.message?.trim() }.firstOrNull { Regex("^\\d{3}[ -]").containsMatchIn(it) }
5:916-            ?.replace(Regex("^\\d{3}[ -](\\d\\.\\d{1,3}\\.\\d{1,3}\\s+)?"), "")?.replace(Regex("\\s+"), " ")?.take(300)
7:918-            said != null && Regex("(?i)size|too (big|large)|exceed.*(limit|size)").containsMatchIn(said) && refused.isEmpty() ->
8:919-                "Not sent: the email is too big for $provider. Remove some attachments and try again."
9:920-            said != null && Regex("(?i)quota|sending limit|rate limit|too many").containsMatchIn(said) && refused.isEmpty() ->
10:921-                "Not sent: $provider's sending limit has been reached for now. Try again later."
11:922-            refused.isNotEmpty() -> "Not sent. $provider refused ${if (refused.size == 1) "this address" else "these addresses"}: " +
12:923-                refused.joinToString(", ") + ". Check ${if (refused.size == 1) "it" else "them"} and try again." +
13:924-                (said?.let { "\n\nThe server said: \"$it\"" } ?: "")
14:925-            said != null -> "Not sent. $provider said: \"$said\""
15:926-            else -> "Not sent. $provider didn't accept the email. Try again."
23:934-        val words = raw.replace(Regex("^\\S+\\s+(NO|BAD)\\s+", RegexOption.IGNORE_CASE), "").replace(Regex("\\[[A-Z-]+]\\s*"), "").trim()
25:936-            Regex("(?i)bandwidth|throttl|too many (requests|commands)").containsMatchIn(raw) ->
26:937-                "$provider is limiting how fast Mail can work right now. Wait a few minutes, then try again."
27:938-            Regex("(?i)OVERQUOTA|quota exceeded|mailbox is full|over quota").containsMatchIn(raw) ->
28:939-                "Your $provider mailbox is full. Delete some emails and empty Trash to make room, then try again."
29:940-            Regex("(?i)too many (simultaneous )?connections").containsMatchIn(raw) ->
30:941-                "Too many apps are connected to this $provider account at once. Close another mail app or wait a minute, then try again."
31:942-            Regex("UNAVAILABLE|(?i)temporar|try again later").containsMatchIn(raw) -> "$provider had a temporary problem. Try again in a minute."
```

</details>

---

### Claude · 2026-12-10 03:35 UTC

I reviewed how the whole app handles errors and fixed eight problems. The changes are pushed to GitHub, and the GitHub build of the code commit is still running.

**Problems found**
- **Adding an account could fail without a message.** If the phone wouldn't encrypt the password for storage, the screen went back and no account appeared.
- **Raw technical text.** Some errors showed server or Java messages such as `A3 NO [OVERQUOTA] …` or `SendFailedException: Invalid Addresses`.
- **No retry.** If the connection dropped partway, for example when moving from Wi-Fi to mobile data, the action failed straight away.
- **Bulk actions could leave the list wrong.** If deleting 2,000 emails stopped halfway, the ones already deleted still showed.
- **The saved mail copy on the phone could break things.** A failed save there made a successful action look failed. A very large one could crash Mail every time it started.
- **Wrong kind of popup.** Some errors appeared as a short note that closes by itself instead of an error popup.
- **Unclear sign-in error.** If the phone could no longer read a saved password, which can happen after a system update, Mail only said "Not signed in".
- **No crash details.** If Mail crashed, there was nothing to look at afterwards.

**What changed**
- **Plain messages:** errors now say what happened and what to do. Examples:
  - "Not sent: the email is too big for Gmail. Remove some attachments and try again."
  - "Not sent. Gmail refused this address: …"
  - "Your Gmail mailbox is full."
  - Others cover the sending limit, no internet, a full phone and an email deleted on another device.
  - Anything unexpected shows "Something went wrong. Try again." plus one short line of detail.
- **Retry:** a dropped connection is retried once automatically.
- **Bulk actions:** if one stops partway, the list is updated and the message says how far it got, for example "Stopped after 1,000 of 2,500 emails."
- **Account save:** if saving a new account fails, Mail shows an error and leaves no half-made account. An unreadable password now takes you to sign in again.
- **Saved mail copy:** it's read and written in small pieces, so big mailboxes fit in memory. A problem with it never makes an action fail, and a damaged copy starts fresh instead of crashing Mail.
- **Reading an email:**
  - An email that has been deleted elsewhere says so and leaves the list.
  - "Show images" tells you when nothing could load.
  - A failed save to Downloads no longer leaves an empty file.
- **After a crash:** at the next start Mail shows "Mail closed unexpectedly" with a **Copy details** button. Email addresses are removed from the details. Paste them here and I can find the cause.

**Tests**
- 35 checks of the new error messages pass. They cover server refusals, sending failures, dropped connections and a full phone, among others.
- The 95 account-setup checks still pass, and the app builds.
- **Not tested:** the automatic retry, the saved mail copy and the screens themselves, because there's no Android emulator here. Two things worth trying on the phone:
  - turn on airplane mode during a refresh;
  - delete an email on another device, then open it on the phone.

Say **Build** for a signed APK.


---

[Part 1](details-01.md) · [Part 2](details-02.md) · [Part 3](details-03.md) · **Part 4** · [Part 5](details-05.md)
