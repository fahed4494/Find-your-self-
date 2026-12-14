package com.findyourself.app

import android.app.NotificationManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.random.Random

/**
 * Strict-mode unlock methods (original implementation):
 *  - timer:    no early unlock; wait for expiry.
 *  - pin:      the app PIN unlocks early.
 *  - longtext: type a long random phrase exactly (friction by effort).
 *  - friend:   a code shown once at activation; give it to a trusted
 *              person/accountability partner who can release you.
 *  - qr:       same accountability code rendered as a QR-style card to
 *              hand to a friend; scanning is a placeholder for now, the
 *              code can be typed manually (honest limitation).
 * Codes are stored only as SHA-256 hashes.
 */
object StrictUnlock {

    val METHODS = listOf(
        "timer" to "⏳ المؤقت فقط",
        "pin" to "🔢 الرقم السري",
        "longtext" to "✍️ نص طويل",
        "friend" to "🤝 كود صديق",
        "qr" to "▦ رمز QR لصديق"
    )

    fun label(method: String): String =
        METHODS.firstOrNull { it.first == method }?.second ?: method

    private val WORDS = listOf(
        "نور", "ثبات", "صبر", "عزم", "هدى", "قوة", "سلام", "يقين",
        "حكمة", "رجاء", "عفة", "طهر", "إيمان", "توكل", "رضا", "سكينة"
    )

    /** Deterministic long phrase from the stored seed. */
    fun longPhrase(seed: String): String {
        val rnd = Random(seed.hashCode().toLong())
        return (1..14).joinToString(" ") { WORDS[rnd.nextInt(WORDS.size)] } +
            " " + (1000 + rnd.nextInt(9000))
    }

    fun newSeed(): String {
        val bytes = ByteArray(12).also { SecureRandom().nextBytes(it) }
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /** Human-friendly accountability code, e.g. FYS-4839-2716. */
    fun newFriendCode(): String {
        val rnd = SecureRandom()
        return "FYS-%04d-%04d".format(rnd.nextInt(10000), rnd.nextInt(10000))
    }

    fun hash(code: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(code.trim().uppercase().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    fun verify(store: Store, entered: String): Boolean =
        store.strictUnlockHash.isNotEmpty() &&
            MessageDigest.isEqual(
                hash(entered).toByteArray(Charsets.UTF_8),
                store.strictUnlockHash.toByteArray(Charsets.UTF_8)
            )
}

/**
 * QR-style accountability card: finder squares + modules derived from
 * the code hash. This is a visual placeholder (not yet a scannable QR
 * payload); the friend reads/types the code printed under it.
 */
class QrCardView(context: Context, private val code: String) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = Ui.dp(context, 190)
        setMeasuredDimension(size, size)
    }

    override fun onDraw(canvas: Canvas) {
        val modules = 25
        val cell = width.toFloat() / modules
        paint.color = Color.WHITE
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(code.toByteArray(Charsets.UTF_8))
        paint.color = Color.BLACK
        fun finder(cx: Int, cy: Int) {
            canvas.drawRect(cx * cell, cy * cell, (cx + 7) * cell, (cy + 7) * cell, paint)
            paint.color = Color.WHITE
            canvas.drawRect((cx + 1) * cell, (cy + 1) * cell, (cx + 6) * cell, (cy + 6) * cell, paint)
            paint.color = Color.BLACK
            canvas.drawRect((cx + 2) * cell, (cy + 2) * cell, (cx + 5) * cell, (cy + 5) * cell, paint)
        }
        finder(1, 1); finder(modules - 8, 1); finder(1, modules - 8)
        var bit = 0
        for (y in 0 until modules) {
            for (x in 0 until modules) {
                val inFinder = (x < 9 && y < 9) || (x > modules - 10 && y < 9) ||
                    (x < 9 && y > modules - 10)
                if (inFinder) continue
                val byte = digest[(bit / 8) % digest.size].toInt()
                if ((byte shr (bit % 8)) and 1 == 1) {
                    canvas.drawRect(x * cell, y * cell, (x + 1) * cell, (y + 1) * cell, paint)
                }
                bit++
            }
        }
    }
}

/**
 * Notification silencing via Do Not Disturb policy access — no
 * notification listener, contents are never read. The previous filter
 * is saved and restored when the profile/focus session ends.
 */
object NotificationSilence {

    fun policyAccessGranted(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE)
            as? NotificationManager ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    /** Apply or restore silencing according to the effective profile. */
    fun sync(context: Context, store: Store) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE)
            as? NotificationManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        val wantSilence = Profiles.effective(store).silenceNotifications &&
            (Profiles.effective(store).focusSessionActive ||
                Profiles.NIGHT in Profiles.effective(store).activeProfiles)
        try {
            if (wantSilence) {
                if (store.savedDndFilter < 0) {
                    store.savedDndFilter = nm.currentInterruptionFilter
                }
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            } else if (store.savedDndFilter >= 0) {
                nm.setInterruptionFilter(store.savedDndFilter)
                store.savedDndFilter = -1
            }
        } catch (_: Exception) {
            // Policy access can be revoked at any time; never crash.
        }
    }
}
