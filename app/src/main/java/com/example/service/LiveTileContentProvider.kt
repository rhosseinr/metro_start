package com.example.service

import android.content.BroadcastReceiver
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.util.Xml
import androidx.room.Room
import com.example.data.local.LiveTileCacheEntity
import com.example.data.local.MetroDatabase
import com.example.domain.model.LiveTileAnimationType
import com.example.domain.model.LiveTileSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

/**
 * Public third-party Live Tile ContentProvider API.
 *
 * Authority: `<applicationId>.livetile`
 * Endpoint: `content://<applicationId>.livetile/tile`
 *
 * Supported columns in [ContentValues]:
 * - `package_name` (String, required): target tile package key
 * - `xml_payload` (String, optional): Windows-style XML `<tile><title>...</title><text>...</text><badge>3</badge><image>uri</image><animation>FLIP_3D</animation></tile>`
 * - Or direct fields: `title`, `text`, `subtitle`, `badge` (Int), `image_uri`, `animation`
 */
class LiveTileContentProvider : ContentProvider() {

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate(): Boolean = true

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        val ctx = context ?: return null
        val cv = values ?: return null
        val pkg = cv.getAsString("package_name")?.takeIf { it.isNotBlank() } ?: return null

        val xml = cv.getAsString("xml_payload")
        val entity = if (!xml.isNullOrBlank()) {
            LiveTileXmlParser.parse(pkg, xml)
        } else {
            LiveTileCacheEntity(
                key = pkg,
                title = cv.getAsString("title").orEmpty(),
                body = cv.getAsString("text").orEmpty(),
                subtitle = cv.getAsString("subtitle").orEmpty(),
                badgeCount = cv.getAsInteger("badge") ?: 0,
                imageUri = cv.getAsString("image_uri"),
                animationType = cv.getAsString("animation") ?: LiveTileAnimationType.FLIP_3D.name,
                source = LiveTileSource.THIRD_PARTY.name,
                timestampMillis = System.currentTimeMillis()
            )
        }

        ioScope.launch {
            LiveTileDatabaseHolder.get(ctx).liveTileDao().upsert(entity)
        }
        return Uri.withAppendedPath(uri, pkg)
    }

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int {
        return if (insert(uri, values) != null) 1 else 0
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        val ctx = context ?: return 0
        val pkg = selectionArgs?.firstOrNull() ?: uri.lastPathSegment ?: return 0
        ioScope.launch {
            LiveTileDatabaseHolder.get(ctx).liveTileDao().deleteByKey(pkg)
        }
        return 1
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor = MatrixCursor(arrayOf("status")).apply { addRow(arrayOf("ok")) }

    override fun getType(uri: Uri): String = "vnd.android.cursor.item/vnd.metrostart.livetile"
}

/**
 * Public BroadcastReceiver allowing external apps to push Live Tile updates via:
 * Action: `com.metrostart.action.UPDATE_LIVE_TILE`
 * Extras: `package_name`, `xml_payload` OR `title`, `text`, `subtitle`, `badge`, `image_uri`, `animation`.
 */
class LiveTileBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_UPDATE_LIVE_TILE) return
        val pkg = intent.getStringExtra("package_name")?.takeIf { it.isNotBlank() } ?: return
        val xml = intent.getStringExtra("xml_payload")

        val entity = if (!xml.isNullOrBlank()) {
            LiveTileXmlParser.parse(pkg, xml)
        } else {
            LiveTileCacheEntity(
                key = pkg,
                title = intent.getStringExtra("title").orEmpty(),
                body = intent.getStringExtra("text").orEmpty(),
                subtitle = intent.getStringExtra("subtitle").orEmpty(),
                badgeCount = intent.getIntExtra("badge", 0),
                imageUri = intent.getStringExtra("image_uri"),
                animationType = intent.getStringExtra("animation") ?: LiveTileAnimationType.FLIP_3D.name,
                source = LiveTileSource.THIRD_PARTY.name,
                timestampMillis = System.currentTimeMillis()
            )
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                LiveTileDatabaseHolder.get(context).liveTileDao().upsert(entity)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_UPDATE_LIVE_TILE = "com.metrostart.action.UPDATE_LIVE_TILE"
    }
}

/**
 * Safe XML pull parser for third-party Windows-style Live Tile XML payloads.
 */
object LiveTileXmlParser {
    fun parse(packageName: String, xml: String): LiveTileCacheEntity {
        var title = ""
        var text = ""
        var subtitle = ""
        var badge = 0
        var imageUri: String? = null
        var animation = LiveTileAnimationType.FLIP_3D.name

        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(xml))
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name.lowercase()) {
                        "title" -> title = parser.nextText().orEmpty()
                        "text", "body" -> text = parser.nextText().orEmpty()
                        "subtitle" -> subtitle = parser.nextText().orEmpty()
                        "badge" -> badge = parser.nextText()?.toIntOrNull() ?: 0
                        "image" -> imageUri = parser.nextText()?.takeIf { it.isNotBlank() }
                        "animation" -> animation = parser.nextText()?.uppercase() ?: animation
                    }
                }
                event = parser.next()
            }
        }

        return LiveTileCacheEntity(
            key = packageName,
            title = title,
            body = text,
            subtitle = subtitle,
            badgeCount = badge.coerceAtLeast(0),
            imageUri = imageUri,
            animationType = animation,
            source = LiveTileSource.THIRD_PARTY.name,
            timestampMillis = System.currentTimeMillis()
        )
    }
}

internal object LiveTileDatabaseHolder {
    @Volatile private var instance: MetroDatabase? = null

    fun get(context: Context): MetroDatabase {
        return instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                MetroDatabase::class.java,
                "metro_start.db"
            ).build().also { instance = it }
        }
    }
}
