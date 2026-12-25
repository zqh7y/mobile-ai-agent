package com.zqh7y.showonce.talk

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.MemorySafe
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.data.Store
import com.zqh7y.showonce.data.TaskFile
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.pages.Loading
import com.zqh7y.showonce.pages.Saving
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.LooperMode
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

/** Another app keeps the files: a cloud, a card, the phone itself. Whatever it does, nobody loses anything. */
class OtherApp : ContentProvider() {
    override fun onCreate() = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val f = File(place, uri.lastPathSegment.orEmpty())
        if ('w' in mode) {
            cantWrite?.let { throw it }
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.parseMode(mode) or ParcelFileDescriptor.MODE_CREATE)
        }
        cantRead?.let { throw it }
        if (keepsHalf) f.writeBytes(f.readBytes().let { it.copyOf(it.size / 2) })
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        @Suppress("DEPRECATION")
        val uri = checkNotNull(extras?.getParcelable<Uri>("uri"))
        File(place, uri.lastPathSegment.orEmpty()).delete()
        return Bundle()
    }

    override fun getType(uri: Uri): String? = null
    override fun query(uri: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?) = null
    override fun insert(uri: Uri, values: ContentValues?) = null
    override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<String>?) = 0

    companion object {
        lateinit var place: File
        var cantWrite: Exception? = null
        var cantRead: Exception? = null
        var keepsHalf = false
    }
}

@RunWith(AndroidJUnit4::class)
@LooperMode(LooperMode.Mode.INSTRUMENTATION_TEST)
class FilesTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val heard = CopyOnWriteArrayList<Event>()
    private val store = Store(app, MemorySafe(), Dispatchers.IO)
    private val where: Uri = Uri.parse("content://$AUTHORITY/document/my.tasks")
    private val onDisk get() = File(OtherApp.place, "my.tasks")
    private var asked = 0

    private fun files() = Files(app, CoroutineScope(Dispatchers.Default), store, TaskFile(app.packageName) { "Notes" }, { NOW }, tell = heard::add)

    private val task = Task(
        "t1",
        "Hello",
        listOf(
            Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = "com.notes", appName = "Notes")),
            Step("s2", StepKind.PRESS, Mark("com.notes", role = Role.BUTTON, text = "Hello", place = Place(0f, 0f, 1f, 0.1f))),
        ),
        salt = "salt",
    )

    @Before
    fun begin() = runBlocking {
        OtherApp.place = File(app.cacheDir, "other").apply { mkdirs() }
        OtherApp.cantWrite = null
        OtherApp.cantRead = null
        OtherApp.keepsHalf = false
        Robolectric.setupContentProvider(OtherApp::class.java, AUTHORITY)
        store.open()
        check(
            store.change {
                keep(task)
                keep(TimePlan("t1", Repeat.DAILY, 8 * 60))
            },
        )
    }

    @After
    fun end() {
        OtherApp.place.deleteRecursively()
    }

    private fun lock(f: Files) = runBlocking {
        val before = asked
        f.save("long enough") { asked++ }
        withTimeout(20_000) { while (asked == before) Thread.sleep(10) }
    }

    private fun put(f: Files, uri: Uri?): Saving = runBlocking {
        f.put(uri)
        withTimeout(20_000) { f.saving.first { it != Saving.BUSY } }
    }

    private fun open(f: Files, password: String): Files.Found = runBlocking {
        f.picked(where)
        f.open(password)
        withTimeout(20_000) { f.found.first { it.state != Loading.BUSY } }
    }

    @Test
    fun `what was saved comes back, with its times`() {
        val f = files()
        lock(f)
        assertThat(put(f, where)).isEqualTo(Saving.ASKS)
        assertThat(heard).containsExactly(Event.FileSaved(0))
        assertThat(open(f, "something else").state).isEqualTo(Loading.WRONG_PASSWORD)
        val found = open(f, "long enough")
        assertThat(found.state).isEqualTo(Loading.READY)
        assertThat(found.tasks.map { it.name }).containsExactly("Hello")
        f.take()
        val e = heard.last() as Event.Loaded
        assertThat(e.tasks.map { it.name }).containsExactly("Hello")
        assertThat(e.plans.map { it.minute to it.on }).containsExactly(8 * 60 to false)
        assertThat(f.found.value.state).isEqualTo(Loading.PICK)
    }

    @Test
    fun `whoever goes back without a place has saved nothing and hears nothing`() {
        val f = files()
        lock(f)
        assertThat(put(f, null)).isEqualTo(Saving.ASKS)
        assertThat(heard).isEmpty()
    }

    @Test
    fun `a place that keeps only half of it is found out, and the half is taken away`() {
        val f = files()
        lock(f)
        OtherApp.keepsHalf = true
        assertThat(put(f, where)).isEqualTo(Saving.FAILED)
        assertThat(heard).isEmpty()
        assertThat(onDisk.exists()).isFalse()
    }

    @Test
    fun `an older file stays when nothing could be written`() {
        onDisk.writeText("the tasks of last year")
        val f = files()
        for (e in listOf(SecurityException("no"), java.io.FileNotFoundException("no"), NullPointerException("oh"))) {
            lock(f)
            OtherApp.cantWrite = e
            assertThat(put(f, where)).isEqualTo(Saving.FAILED)
        }
        assertThat(onDisk.readText()).isEqualTo("the tasks of last year")
        assertThat(heard).isEmpty()
    }

    @Test
    fun `when Android ended the app meanwhile, no empty file is left, and an older one stays`() {
        onDisk.writeText("")
        assertThat(put(files(), where)).isEqualTo(Saving.FAILED)
        assertThat(onDisk.exists()).isFalse()
        onDisk.writeText("the tasks of last year")
        assertThat(put(files(), where)).isEqualTo(Saving.FAILED)
        assertThat(onDisk.readText()).isEqualTo("the tasks of last year")
    }

    @Test
    fun `whatever the other app does, reading ends with an answer`() {
        val f = files()
        onDisk.writeText("a poem")
        assertThat(open(f, "long enough").state).isEqualTo(Loading.BROKEN)
        for (e in listOf(SecurityException("no"), java.io.FileNotFoundException("gone"), IllegalStateException("oh"))) {
            OtherApp.cantRead = e
            assertThat(open(f, "long enough").state).isEqualTo(Loading.BROKEN)
        }
        f.take()
        assertThat(heard).isEmpty()
    }

    private companion object {
        const val AUTHORITY = "com.other.files"
        const val NOW = 1_800_000_000_000L
    }
}
