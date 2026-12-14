package ke.pesatrack.app.data.db

import androidx.room.TypeConverter
import ke.pesatrack.app.domain.CategoryKind
import ke.pesatrack.app.domain.IncomeCategory
import ke.pesatrack.app.domain.MatchType
import ke.pesatrack.app.domain.RuleOrigin
import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType

class Converters {
    @TypeConverter
    fun sourceFromString(value: String): TxSource = enumValueOf(value)

    @TypeConverter
    fun sourceToString(value: TxSource): String = value.name

    @TypeConverter
    fun typeFromString(value: String): TxType = enumValueOf(value)

    @TypeConverter
    fun typeToString(value: TxType): String = value.name

    @TypeConverter
    fun kindFromString(value: String): CategoryKind = enumValueOf(value)

    @TypeConverter
    fun kindToString(value: CategoryKind): String = value.name

    @TypeConverter
    fun incomeCategoryFromString(value: String): IncomeCategory = enumValueOf(value)

    @TypeConverter
    fun incomeCategoryToString(value: IncomeCategory): String = value.name

    @TypeConverter
    fun matchTypeFromString(value: String): MatchType = enumValueOf(value)

    @TypeConverter
    fun matchTypeToString(value: MatchType): String = value.name

    @TypeConverter
    fun ruleOriginFromString(value: String): RuleOrigin = enumValueOf(value)

    @TypeConverter
    fun ruleOriginToString(value: RuleOrigin): String = value.name
}
