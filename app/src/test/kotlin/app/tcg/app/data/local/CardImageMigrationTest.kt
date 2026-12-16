package app.tcg.app.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CardImageMigrationTest {
    @Test
    fun migration_11_12_keeps_cards_and_adds_nullable_fallback_image() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """CREATE TABLE cards (
                                id TEXT NOT NULL, name TEXT NOT NULL, setId TEXT NOT NULL,
                                setName TEXT NOT NULL, collectorNumber TEXT NOT NULL, rarity TEXT,
                                hp INTEGER, imageUrl TEXT, types TEXT NOT NULL, attacks TEXT NOT NULL,
                                variants TEXT NOT NULL, setTotal INTEGER, PRIMARY KEY(id))""".trimIndent(),
                        )
                        db.execSQL(
                            """INSERT INTO cards
                                (id, name, setId, setName, collectorNumber, imageUrl, types, attacks, variants)
                                VALUES ('swsh3-136', 'Furret', 'swsh3', 'Escuridão Incandescente', '136',
                                'https://assets.tcgdex.net/pt/swsh/swsh3/136/high.webp', '', '', '')""".trimIndent(),
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                }).build(),
        )
        try {
            val db = helper.writableDatabase
            TcgDatabase.MIGRATION_11_12.migrate(db)
            db.query("SELECT id, imageUrl, fallbackImageUrl FROM cards").use {
                check(it.moveToFirst())
                assertEquals("swsh3-136", it.getString(0))
                assertEquals("https://assets.tcgdex.net/pt/swsh/swsh3/136/high.webp", it.getString(1))
                assertTrue(it.isNull(2))
            }
        } finally {
            helper.close()
        }
    }
}
