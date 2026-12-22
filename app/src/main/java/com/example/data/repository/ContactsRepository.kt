package com.example.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.example.domain.model.ContactPreviewItem
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Observes device contacts for the Windows 10 Mobile People Live Tile when optional
 * [Manifest.permission.READ_CONTACTS] is granted. Zero polling: updates exclusively
 * via a [ContentObserver] and explicit refresh on resume/permission grant.
 */
@Singleton
class ContactsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _hasPermission = MutableStateFlow(checkPermission())
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    private val _contacts = MutableStateFlow<List<ContactPreviewItem>>(emptyList())
    val contacts: StateFlow<List<ContactPreviewItem>> = _contacts.asStateFlow()

    private var observerRegistered = false

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refreshContactsAsync()
        }
    }

    init {
        refresh()
    }

    fun refresh() {
        val granted = checkPermission()
        _hasPermission.value = granted
        if (granted) {
            registerObserverIfNeeded()
            refreshContactsAsync()
        } else {
            unregisterObserverIfNeeded()
            _contacts.value = emptyList()
        }
    }

    private fun checkPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

    private fun registerObserverIfNeeded() {
        if (observerRegistered) return
        runCatching {
            context.contentResolver.registerContentObserver(
                ContactsContract.Contacts.CONTENT_URI,
                true,
                observer
            )
            observerRegistered = true
        }
    }

    private fun unregisterObserverIfNeeded() {
        if (!observerRegistered) return
        runCatching {
            context.contentResolver.unregisterContentObserver(observer)
            observerRegistered = false
        }
    }

    private fun refreshContactsAsync() {
        scope.launch {
            _contacts.value = queryContactsSafe()
        }
    }

    private fun queryContactsSafe(): List<ContactPreviewItem> {
        if (!checkPermission()) return emptyList()
        return runCatching {
            val result = mutableListOf<ContactPreviewItem>()
            val projection = arrayOf(
                ContactsContract.Contacts._ID,
                ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                ContactsContract.Contacts.PHOTO_THUMBNAIL_URI,
                ContactsContract.Contacts.LOOKUP_KEY,
                ContactsContract.Contacts.STARRED
            )
            val sortOrder = "${ContactsContract.Contacts.STARRED} DESC, " +
                "${ContactsContract.Contacts.PHOTO_THUMBNAIL_URI} DESC, " +
                "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} ASC"

            context.contentResolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                projection,
                "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} IS NOT NULL",
                null,
                sortOrder
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                val photoIdx = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)
                val lookupIdx = cursor.getColumnIndex(ContactsContract.Contacts.LOOKUP_KEY)

                while (cursor.moveToNext() && result.size < MAX_PREVIEW_CONTACTS) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                    if (name.isEmpty()) continue
                    result.add(
                        ContactPreviewItem(
                            id = if (idIdx >= 0) cursor.getLong(idIdx) else result.size.toLong(),
                            displayName = name,
                            photoThumbUri = if (photoIdx >= 0) cursor.getString(photoIdx) else null,
                            lookupKey = if (lookupIdx >= 0) cursor.getString(lookupIdx).orEmpty() else ""
                        )
                    )
                }
            }
            result
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val MAX_PREVIEW_CONTACTS = 24
    }
}
