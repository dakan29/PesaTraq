package ke.pesatrack.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import ke.pesatrack.app.domain.CategoryKind

@Entity(tableName = "categories", indices = [Index(value = ["name"], unique = true)])
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val nameSw: String,
    val icon: String,
    val colorHex: String,
    val kind: CategoryKind,
    val isDefault: Boolean,
    val sortOrder: Int
)
