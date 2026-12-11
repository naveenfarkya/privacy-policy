package com.example.domain

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.util.Log
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import com.example.BuildConfig
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Generates Play Store Referral Links & QR Codes for every Library Owner and automatically
 * captures referring Library IDs from Google Play Install Referrer API or app deep links so
 * newly installed students map directly under that Library Owner.
 */
object LibraryReferralManager {
    private const val PREFS_NAME = "studyspace_library_referral_prefs"
    private const val KEY_PENDING_LIBRARY_ID = "pending_referred_library_id"
    private const val KEY_INSTALL_REFERRER_CHECKED = "install_referrer_checked_v1"

    fun buildPlayStoreReferralUrl(libraryId: String): String {
        val cleanId = libraryId.trim()
        val pkg = BuildConfig.APPLICATION_ID
        if (cleanId.isBlank()) {
            return "https://play.google.com/store/apps/details?id=$pkg"
        }
        val encodedReferrer = URLEncoder.encode("library_id=$cleanId", "UTF-8")
        return "https://play.google.com/store/apps/details?id=$pkg&referrer=$encodedReferrer"
    }

    fun buildDirectAppDeepLink(libraryId: String): String {
        return "studyspace://join?library_id=${libraryId.trim()}"
    }

    fun buildShareInviteMessage(libraryName: String, libraryId: String, city: String): String {
        val playUrl = buildPlayStoreReferralUrl(libraryId)
        val locationText = if (city.isNotBlank()) " ($city)" else ""
        return "Join $libraryName$locationText on StudySpace!\n\n" +
            "Download StudySpace from Google Play using our library link — you will be mapped directly to $libraryName to view seats, plans, Exam Prep quizzes & free StudySpace AI:\n$playUrl"
    }

    fun buildStudentLoginInviteMessage(
        studentName: String,
        libraryName: String,
        libraryId: String,
        planName: String,
        studentEmail: String
    ): String {
        val playUrl = buildPlayStoreReferralUrl(libraryId)
        val safeName = studentName.trim().ifBlank { "Student" }
        val safeLib = libraryName.trim().ifBlank { "our library" }
        val planPart = if (planName.isNotBlank()) " ($planName)" else ""
        val emailHint = if (studentEmail.isNotBlank()) {
            "apne email ($studentEmail) se Continue with Google par Student login karein!"
        } else {
            "Continue with Google par Student login karein!"
        }
        return "Namaste $safeName! Aapki seat $safeLib$planPart me StudySpace app par ready hai.\n\n" +
            "StudySpace App Download Link:\n$playUrl\n\n" +
            "App install karke $emailHint"
    }

    /**
     * Generates a crisp high-contrast QR Bitmap offline using ZXing Core for any referral URL.
     */
    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bitmap = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(matrix.width * matrix.height)
            for (y in 0 until matrix.height) {
                val offset = y * matrix.width
                for (x in 0 until matrix.width) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            bitmap.setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
            bitmap
        }.getOrNull()
    }

    /**
     * Extracts `library_id` from a Play Store referrer string (`library_id=abc123&...`),
     * URL query string, or deep link path (`studyspace://join/abc123` or `https://studyspace.app/join/abc123`).
     */
    fun parseLibraryIdFromReferrer(rawReferrer: String?): String? {
        val raw = rawReferrer?.trim().orEmpty()
        if (raw.isBlank()) return null
        val decoded = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
        decoded.split('&').forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val key = pair.substring(0, idx).trim().lowercase()
                val value = pair.substring(idx + 1).trim()
                if ((key == "library_id" || key == "lib" || key == "libraryid") && isValidLibraryId(value)) {
                    return value
                }
            }
        }
        return null
    }

    fun parseLibraryIdFromUri(uri: Uri?): String? {
        if (uri == null) return null
        val fromQuery = uri.getQueryParameter("library_id")
            ?: uri.getQueryParameter("lib")
            ?: uri.getQueryParameter("libraryId")
        if (isValidLibraryId(fromQuery)) return fromQuery!!.trim()

        val referrerParam = uri.getQueryParameter("referrer")
        parseLibraryIdFromReferrer(referrerParam)?.let { return it }

        val segments = uri.pathSegments.orEmpty()
        if (segments.size >= 2 && segments[0].equals("join", ignoreCase = true)) {
            val candidate = segments[1].trim()
            if (isValidLibraryId(candidate)) return candidate
        }
        if (uri.scheme.equals("studyspace", ignoreCase = true) &&
            uri.host.equals("join", ignoreCase = true) &&
            segments.size == 1
        ) {
            val candidate = segments[0].trim()
            if (isValidLibraryId(candidate)) return candidate
        }
        return null
    }

    fun captureFromIntent(context: Context, intent: Intent?): String? {
        val libId = parseLibraryIdFromUri(intent?.data)
        if (!libId.isNullOrBlank()) {
            savePendingReferredLibraryId(context, libId)
        }
        return libId
    }

    fun savePendingReferredLibraryId(context: Context, libraryId: String) {
        val clean = libraryId.trim()
        if (!isValidLibraryId(clean)) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_LIBRARY_ID, clean)
            .apply()
    }

    fun getPendingReferredLibraryId(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PENDING_LIBRARY_ID, "")
            .orEmpty()
            .trim()
    }

    fun clearPendingReferredLibraryId(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PENDING_LIBRARY_ID)
            .apply()
    }

    /**
     * Queries Google Play Install Referrer API once on fresh install to capture `library_id`
     * passed via the Library Owner's Play Store referral URL.
     */
    fun fetchPlayInstallReferrerIfNeeded(context: Context, onCaptured: (String) -> Unit = {}) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_INSTALL_REFERRER_CHECKED, false)) return

        runCatching {
            val client = InstallReferrerClient.newBuilder(appCtx).build()
            client.startConnection(object : InstallReferrerStateListener {
                override fun onInstallReferrerSetupFinished(responseCode: Int) {
                    try {
                        if (responseCode == InstallReferrerClient.InstallReferrerResponse.OK) {
                            val details = client.installReferrer
                            val raw = details?.installReferrer
                            val parsedId = parseLibraryIdFromReferrer(raw)
                            if (!parsedId.isNullOrBlank()) {
                                savePendingReferredLibraryId(appCtx, parsedId)
                                onCaptured(parsedId)
                            }
                            prefs.edit().putBoolean(KEY_INSTALL_REFERRER_CHECKED, true).apply()
                        } else if (responseCode == InstallReferrerClient.InstallReferrerResponse.FEATURE_NOT_SUPPORTED) {
                            prefs.edit().putBoolean(KEY_INSTALL_REFERRER_CHECKED, true).apply()
                        }
                    } catch (e: Exception) {
                        Log.d("LibraryReferral", "Play Install Referrer unavailable: ${e.localizedMessage}")
                    } finally {
                        runCatching { client.endConnection() }
                    }
                }

                override fun onInstallReferrerServiceDisconnected() {
                    // Will retry automatically on next app launch if not yet checked
                }
            })
        }
    }

    private fun isValidLibraryId(raw: String?): Boolean {
        val v = raw?.trim().orEmpty()
        return v.length in 4..80 && v.all { it.isLetterOrDigit() || it == '_' || it == '-' }
    }
}
