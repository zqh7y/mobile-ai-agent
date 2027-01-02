package com.zqh7y.showonce.service

import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.MediaStore
import androidx.core.net.toUri
import com.zqh7y.showonce.brain.run.StartProblem
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import java.security.MessageDigest

/** Questions about the phone itself: is it locked, is somebody calling, which apps are there. */
class Phone(private val context: Context) {
    private val packages: PackageManager = context.packageManager

    fun isLocked(): Boolean = isDark() || context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked ?: false

    /** The light is off, so nobody can see what happens. */
    fun isDark(): Boolean = context.getSystemService(PowerManager::class.java)?.isInteractive == false

    /** Ringing counts too. This way of asking needs no permission. */
    fun inCall(): Boolean = when (context.getSystemService(AudioManager::class.java)?.mode) {
        AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION, AudioManager.MODE_RINGTONE -> true
        else -> false
    }

    /** Home screens. Presses there only open apps. The manifest has to name them, or Android doesn't show them to us. */
    @Volatile
    var launchers: Set<String> = homes()
        private set

    /** Somebody may have put another home screen on the phone. */
    fun looksAround() {
        launchers = homes()
    }

    private fun homes(): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packages.queryIntentActivities(home, 0).map { it.activityInfo.packageName }.toSet() - context.packageName - "com.android.settings"
    }

    /** The camera and maps. Whoever has one of them in front is doing something that shouldn't be disturbed. */
    private val busyApps: Set<String> by lazy {
        val intents = listOf(
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA),
            Intent(Intent.ACTION_VIEW, "google.navigation:q=0,0".toUri()),
            Intent(Intent.ACTION_VIEW, "geo:0,0".toUri()),
        )
        intents.flatMap { packages.queryIntentActivities(it, 0) }.map { it.activityInfo.packageName }.toSet() - context.packageName
    }

    fun keepsBusy(packageName: String): Boolean = packageName in busyApps

    fun name(packageName: String): String = try {
        packages.getApplicationLabel(packages.getApplicationInfo(packageName, 0)).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        packageName.substringAfterLast('.')
    }

    fun isThere(packageName: String): Boolean = packages.getLaunchIntentForPackage(packageName) != null

    /** Opens an app where it was left, or at its beginning. */
    fun open(packageName: String, atStart: Boolean): Boolean {
        val i = packages.getLaunchIntentForPackage(packageName) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        if (atStart) i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        return try {
            context.startActivity(i)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    /** Fingerprint of the certificate an app was signed with. A fake with the same name has another one. */
    fun signer(packageName: String): String? = try {
        val first = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = packages.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo
            // The oldest certificate stays the same when the maker of the app changes to a new one.
            if (info ==
                null
            ) {
                null
            } else if (info.hasMultipleSigners()) {
                info.apkContentsSigners?.minByOrNull { it.toCharsString() }
            } else {
                info.signingCertificateHistory?.firstOrNull()
            }
        } else {
            old(packageName)
        }
        first?.let { s -> MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) } }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    @Suppress("DEPRECATION")
    @android.annotation.SuppressLint("PackageManagerGetSignatures")
    private fun old(packageName: String): Signature? = packages.getPackageInfo(packageName, PackageManager.GET_SIGNATURES).signatures?.firstOrNull()

    /** Why a run can't start right now. Tokens are counted by the app before it asks us. */
    fun problem(t: Task, split: Boolean): StartProblem? {
        if (isLocked()) return StartProblem.LOCKED
        if (inCall()) return StartProblem.IN_CALL
        if (split) return StartProblem.SPLIT_SCREEN
        val apps = t.steps.filter { it.kind == StepKind.OPEN_APP }.mapNotNull { it.values.appPackage }.distinct()
        if (apps.any { !isThere(it) }) return StartProblem.NOT_INSTALLED
        val known = signers(t)
        if (known.any { (app, by) -> signer(app)?.let { it != by } == true }) return StartProblem.CHANGED_APP
        return null
    }

    /** Every certificate that the task knows, from its first opening of an app to its last button. */
    private fun signers(t: Task): Set<Pair<String, String>> {
        val opened = t.steps.map { it.values.appPackage to it.values.signer }
        val marks = t.steps.flatMap { s -> listOfNotNull(s.mark, s.onto) + s.learned.map { it.mark } }.map { it.packageName to it.signer }
        return (opened + marks).mapNotNull { (app, by) -> if (app != null && by != null) app to by else null }.toSet()
    }

    /**
     * A task from an earlier version or out of a file may not know the certificates of its apps. From its first run on, it
     * does: then a fake that comes later is noticed.
     */
    fun signed(t: Task): Task {
        val steps = t.steps.map { s ->
            if (s.kind != StepKind.OPEN_APP || s.values.signer != null) s else s.copy(values = s.values.copy(signer = s.values.appPackage?.let(::signer)))
        }
        return if (steps == t.steps) t else t.copy(steps = steps)
    }
}

/** Short signs for the hand. */
class Buzz(context: Context, private val on: Boolean) {
    @Suppress("DEPRECATION")
    private val vibrator = context.getSystemService(Vibrator::class.java)

    /** One step more. */
    fun tick() = go(VibrationEffect.createOneShot(14, 90))

    /** "I missed that." */
    fun missed() = go(VibrationEffect.createWaveform(longArrayOf(0, 35, 90, 35), -1))

    /** "Done", or "I need you". */
    fun clear() = go(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))

    private fun go(e: VibrationEffect) {
        if (on && vibrator?.hasVibrator() == true) vibrator.vibrate(e)
    }
}
