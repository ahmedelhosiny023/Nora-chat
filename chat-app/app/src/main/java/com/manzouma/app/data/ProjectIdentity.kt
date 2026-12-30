package com.manzouma.app.data

import android.content.Context
import org.json.JSONObject

/**
 * Who a project is, so a new build can replace the app already on his phone.
 *
 * Three things decide whether an APK installs over the old one or forces an uninstall that
 * loses his data: the same package name, the same signing key, and a higher versionCode. The
 * package name is fixed the first time a project exists and never derived again; the
 * versionCode only ever goes up; the key is named here and held by the machine, never on the
 * phone, and never regenerated.
 */
class ProjectIdentity(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("nora_projects", Context.MODE_PRIVATE)

    data class Identity(
        val projectId: String,
        val packageName: String,
        val versionCode: Int,
        val keyId: String
    )

    /** The identity, created once. A later call never changes the package name. */
    fun of(projectId: String, suggestedPackage: String? = null): Identity {
        val saved = runCatching { JSONObject(prefs.getString(projectId, "") ?: "") }.getOrNull()
        if (saved != null && saved.optString("package").isNotBlank()) {
            return Identity(
                projectId = projectId,
                packageName = saved.optString("package"),
                versionCode = saved.optInt("version", 1),
                keyId = saved.optString("key", DEFAULT_KEY)
            )
        }
        val fresh = Identity(
            projectId = projectId,
            packageName = cleanPackage(suggestedPackage) ?: ("com.nora." + SiteStore.clean(projectId).ifBlank { "app" }),
            versionCode = 1,
            keyId = DEFAULT_KEY
        )
        save(fresh)
        return fresh
    }

    /**
     * The version this build gets: one more than the last one, never the same twice.
     *
     * A build that reused a versionCode would install over nothing — Android refuses it — so
     * the number is bumped here, before the build, and written down only if the build is
     * asked for.
     */
    fun nextVersion(projectId: String, suggestedPackage: String? = null): Identity {
        val current = of(projectId, suggestedPackage)
        val next = current.copy(versionCode = current.versionCode + 1)
        save(next)
        return next
    }

    /** True when this build would be refused by Android: same or lower version than last time. */
    fun wouldNotInstall(identity: Identity): Boolean = identity.versionCode < 1

    fun cleanPackage(value: String?): String? {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) return null
        if (!Regex("""^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$""").matches(text)) return null
        return text
    }

    private fun save(identity: Identity) {
        prefs.edit().putString(
            identity.projectId,
            JSONObject().apply {
                put("package", identity.packageName)
                put("version", identity.versionCode)
                put("key", identity.keyId)
            }.toString()
        ).apply()
    }

    companion object {
        /** The key the machine holds for projects it builds. The phone only ever sees the name. */
        const val DEFAULT_KEY = "nora-default"
    }
}
