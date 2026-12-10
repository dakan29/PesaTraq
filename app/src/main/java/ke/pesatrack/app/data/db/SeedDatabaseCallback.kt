package ke.pesatrack.app.data.db

import android.content.ContentValues
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

class SeedDatabaseCallback : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        insertCategories(db)
        DefaultSeedData.rules.forEach { rule ->
            db.insert("merchant_rules", 4, ContentValues().apply {
                put("pattern", rule.pattern)
                put("matchType", rule.matchType.name)
                put("categoryId", rule.categoryId)
                put("origin", rule.origin.name)
                put("priority", rule.priority)
            })
        }
    }

    override fun onOpen(db: SupportSQLiteDatabase) {
        super.onOpen(db)
        insertCategories(db)
    }

    private fun insertCategories(db: SupportSQLiteDatabase) {
        DefaultSeedData.categories.forEach { category ->
            db.insert("categories", 4, ContentValues().apply {
                put("id", category.id)
                put("name", category.name)
                put("nameSw", category.nameSw)
                put("icon", category.icon)
                put("colorHex", category.colorHex)
                put("kind", category.kind.name)
                put("isDefault", category.isDefault)
                put("sortOrder", category.sortOrder)
            })
        }
    }
}
