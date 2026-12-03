package com.gridlock.app

import android.util.AtomicFile
import com.gridlock.domain.Profile
import com.gridlock.domain.SaveCodec
import java.io.File

/**
 * App-private files only (no external storage, no shared prefs readable by others).
 * AtomicFile writes to a temp file and renames, so a crash mid-write keeps the old save.
 * Every failure is swallowed: worst case the player sees a fresh state, never a crash.
 */
class Storage(dir: File) {
    private val runFile = AtomicFile(File(dir, "run.sav"))
    private val profileFile = AtomicFile(File(dir, "profile.sav"))

    fun readRun(): SaveCodec.Decoded? = read(runFile)?.let(SaveCodec::decode)

    fun readProfile(): Profile = read(profileFile)?.let(Profile::decode) ?: Profile()

    /** null deletes the saved run. */
    fun writeRun(text: String?) = if (text == null) delete(runFile) else write(runFile, text)

    fun writeProfile(p: Profile) = write(profileFile, Profile.encode(p))

    private fun read(f: AtomicFile): String? = try {
        if (!f.baseFile.exists()) null
        else f.readFully().takeIf { it.size <= SaveCodec.MAX_BYTES }?.toString(Charsets.UTF_8)
    } catch (e: Exception) {
        null
    }

    private fun write(f: AtomicFile, text: String) {
        try {
            val out = f.startWrite()
            try {
                out.write(text.toByteArray(Charsets.UTF_8))
                f.finishWrite(out)
            } catch (e: Exception) {
                f.failWrite(out)
            }
        } catch (e: Exception) {
            // Disk full or similar: keep playing from memory.
        }
    }

    private fun delete(f: AtomicFile) {
        try { f.delete() } catch (e: Exception) { }
    }
}
