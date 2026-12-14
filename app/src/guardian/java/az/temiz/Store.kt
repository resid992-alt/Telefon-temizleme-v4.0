package az.temiz

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

internal class Store private constructor(c: Context) : SQLiteOpenHelper(c, "guardian.db", null, 2) {
    companion object {
        @Volatile private var instance: Store? = null
        fun db(c: Context) = (instance ?: synchronized(this) {
            instance ?: Store(c.applicationContext).also { it.setWriteAheadLoggingEnabled(true); instance = it }
        }).writableDatabase
    }
    override fun onCreate(db: SQLiteDatabase) {
        listOf(
            """CREATE TABLE runs(id INTEGER PRIMARY KEY, started INTEGER, ended INTEGER, phase TEXT,
                state TEXT, seen INTEGER DEFAULT 0, errors INTEGER DEFAULT 0, free INTEGER, scope TEXT)""",
            """CREATE TABLE queue(id INTEGER PRIMARY KEY, uri TEXT UNIQUE, path TEXT, pos INTEGER DEFAULT 0)""",
            """CREATE TABLE files(id INTEGER PRIMARY KEY AUTOINCREMENT, physical TEXT UNIQUE, uri TEXT, path TEXT,
                parent TEXT, name TEXT, mime TEXT, bytes INTEGER, modified INTEGER, generation INTEGER, version TEXT, tags TEXT, run INTEGER,
                digest TEXT, visual INTEGER, evaluated INTEGER DEFAULT 0, original INTEGER DEFAULT 0)""",
            "CREATE INDEX sized ON files(run,bytes)",
            "CREATE INDEX hashes ON files(run,digest)",
            "CREATE INDEX todo ON files(run,evaluated,id)",
            "CREATE TABLE bands(file INTEGER, band INTEGER, value INTEGER, PRIMARY KEY(file,band))",
            "CREATE INDEX matches ON bands(band,value)",
            "CREATE TABLE similar(a INTEGER,b INTEGER,distance INTEGER,PRIMARY KEY(a,b))",
            """CREATE TABLE recovery(id INTEGER PRIMARY KEY AUTOINCREMENT, uri TEXT UNIQUE, path TEXT, parent TEXT,
                name TEXT, mime TEXT, bytes INTEGER, tags TEXT, at INTEGER, state TEXT, digest TEXT, expires INTEGER)""",
            """CREATE TABLE events(id INTEGER PRIMARY KEY, at INTEGER, op TEXT, path TEXT, bytes INTEGER,
                tags TEXT, result TEXT)""",
            "CREATE TABLE exclusions(path TEXT PRIMARY KEY, folder INTEGER)"
        ).forEach { db.execSQL(it) }
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE files ADD COLUMN version TEXT")
    }
}

internal fun SQLiteDatabase.queryRows(sql: String, vararg args: Any): JSONArray =
    rawQuery(sql, args.map { it.toString() }.toTypedArray()).use { cur ->
        val out = JSONArray()
        while (cur.moveToNext()) out.put(JSONObject().apply {
            for (i in 0 until cur.columnCount) field(cur.getColumnName(i), when(cur.getType(i)) {
                Cursor.FIELD_TYPE_INTEGER -> cur.getLong(i)
                Cursor.FIELD_TYPE_STRING -> cur.getString(i)
                Cursor.FIELD_TYPE_FLOAT -> cur.getDouble(i)
                else -> null
            })
        })
        out
    }
internal fun SQLiteDatabase.row(sql: String, vararg args: Any): JSONObject? = queryRows(sql,*args).optJSONObject(0)
internal fun SQLiteDatabase.change(sql: String, vararg args: Any?) = execSQL(sql,args)
internal inline fun SQLiteDatabase.atomic(block: () -> Unit) {
    beginTransactionNonExclusive()
    try { block(); setTransactionSuccessful() } finally { endTransaction() }
}
internal fun SQLiteDatabase.event(f: JSONObject, op: String, status: String) =
    change("INSERT INTO events(at,op,path,bytes,tags,result) VALUES(?,?,?,?,?,?)",
        System.currentTimeMillis(),op,f.getString("path"),f.optional("bytes"),f.getString("tags"),status)
internal fun JSONObject.optional(key: String): Any? = if (isNull(key)) null else get(key)
internal fun SQLiteDatabase.latest() = row("SELECT * FROM runs ORDER BY id DESC LIMIT 1")
