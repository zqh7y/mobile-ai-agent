package com.zqh7y.showonce

import android.Manifest
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.core.view.WindowCompat

/** The one window of the app. The only part that other apps can start, so nothing they send along is ever looked at. */
class MainActivity : ComponentActivity() {
    private val graph: AppGraph get() = (application as App).graph
    private val keyguard: KeyguardManager get() = getSystemService(KeyguardManager::class.java)

    // Whatever the user answers: the conversation asks the phone itself, when it matters.
    private val permission = registerForActivityResult(RequestPermission()) {}
    private val unlock = registerForActivityResult(StartActivityForResult()) { if (it.resultCode == RESULT_OK) graph.lock.opened() }

    private val place = registerForActivityResult(CreateDocument("application/octet-stream")) { graph.files.put(it) }
    private val file = registerForActivityResult(OpenDocument()) { graph.files.picked(it) }

    /** The phone has a screen lock that can be asked for. */
    val canLock: Boolean get() = keyguard.isDeviceSecure

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        savedInstanceState?.getStringArrayList(PLACES)?.let(graph.places::restore)
        setContent { Front(graph, this) }
    }

    override fun onStart() {
        super.onStart()
        graph.hands.front = this
        graph.opened()
    }

    override fun onStop() {
        super.onStop()
        if (graph.hands.front === this) graph.hands.front = null
        if (!isChangingConfigurations) graph.left()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(PLACES, graph.places.save())
    }

    fun askNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    /** The phone's own page asks for the screen lock. The newer way of Android can't do that on every phone we support. */
    fun askLock(title: String) {
        @Suppress("DEPRECATION")
        val ask: Intent? = keyguard.createConfirmDeviceCredentialIntent(title, null)
        // Without a screen lock there is nothing to ask for, and nobody should be locked out of his own app.
        if (ask == null) graph.lock.opened() else unlock.launch(ask)
    }

    /** Where the file with the tasks goes. Its name says what is in it, and since when. */
    fun pickPlace() = start(place, "${getString(R.string.app_name)} ${graph.clock.here().toLocalDate()}.tasks") { graph.files.put(null) }

    fun pickFile() = start(file, arrayOf("*/*")) {}

    /** A few phones have no window for files. */
    private fun <T> start(window: ActivityResultLauncher<T>, with: T, otherwise: () -> Unit) = try {
        window.launch(with)
    } catch (_: ActivityNotFoundException) {
        otherwise()
    }

    /** The user picks where a text goes. */
    fun share(text: String) = go(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))

    fun go(what: Intent) = try {
        startActivity(what)
    } catch (_: ActivityNotFoundException) {
        // No app for it on this phone. The text stays on the page.
    }

    /** Black signs of the phone on a white page, white ones on a black page. */
    fun bars(dark: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView).run {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    /** With the app lock on, the list of recent apps doesn't show what is in here either. */
    fun hide(yes: Boolean) {
        if (yes) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private companion object {
        const val PLACES = "places"
    }
}
