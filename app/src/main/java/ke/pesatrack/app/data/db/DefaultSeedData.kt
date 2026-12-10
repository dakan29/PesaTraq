package ke.pesatrack.app.data.db

import ke.pesatrack.app.domain.CategoryKind
import ke.pesatrack.app.domain.MatchType
import ke.pesatrack.app.domain.RuleOrigin

object DefaultSeedData {
    val categories = listOf(
        category(1, "Groceries", "Vyakula", "shopping_cart", "#4CAF50", CategoryKind.EXPENSE),
        category(2, "Food and Dining", "Chakula na Migahawa", "restaurant", "#FF7043", CategoryKind.EXPENSE),
        category(3, "Transport", "Usafiri", "directions_car", "#42A5F5", CategoryKind.EXPENSE),
        category(4, "Fuel", "Mafuta", "local_gas_station", "#FFA726", CategoryKind.EXPENSE),
        category(5, "Utilities", "Huduma", "bolt", "#AB47BC", CategoryKind.EXPENSE),
        category(6, "Rent", "Kodi ya Nyumba", "home", "#8D6E63", CategoryKind.EXPENSE),
        category(7, "Airtime and Data", "Muda wa Maongezi na Data", "phone_android", "#26A69A", CategoryKind.EXPENSE),
        category(8, "Education", "Elimu", "school", "#5C6BC0", CategoryKind.EXPENSE),
        category(9, "Health", "Afya", "medical_services", "#EF5350", CategoryKind.EXPENSE),
        category(10, "Insurance", "Bima", "security", "#78909C", CategoryKind.EXPENSE),
        category(11, "Entertainment", "Burudani", "movie", "#EC407A", CategoryKind.EXPENSE),
        category(12, "Subscriptions", "Usajili", "subscriptions", "#7E57C2", CategoryKind.EXPENSE),
        category(13, "Shopping", "Manunuzi", "shopping_bag", "#29B6F6", CategoryKind.EXPENSE),
        category(14, "Savings and Investments", "Akiba na Uwekezaji", "savings", "#66BB6A", CategoryKind.EXPENSE),
        category(15, "Family and Friends", "Familia na Marafiki", "people", "#FFA726", CategoryKind.EXPENSE),
        category(16, "Cash Withdrawal", "Kutoa Pesa Taslimu", "local_atm", "#8D6E63", CategoryKind.EXPENSE),
        category(17, "Fees and Charges", "Ada na Gharama", "receipt", "#BDBDBD", CategoryKind.EXPENSE),
        category(18, "Other", "Nyingine", "category", "#90A4AE", CategoryKind.EXPENSE),
        category(19, "Salary", "Mshahara", "work", "#43A047", CategoryKind.INCOME),
        category(20, "Business Income", "Mapato ya Biashara", "store", "#00897B", CategoryKind.INCOME),
        category(21, "Received from People", "Pesa Zilizopokelewa", "call_received", "#039BE5", CategoryKind.INCOME),
        category(22, "Interest", "Riba", "trending_up", "#7CB342", CategoryKind.INCOME),
        category(23, "Refunds", "Marejesho", "replay", "#26A69A", CategoryKind.INCOME),
        category(24, "Other Income", "Mapato Mengine", "add_circle", "#9CCC65", CategoryKind.INCOME),
        category(25, "Transfers", "Uhamisho", "swap_horiz", "#78909C", CategoryKind.TRANSFER),
        category(26, "Loan to", "Mkopo uliotolewa", "call_made", "#5C6BC0", CategoryKind.TRANSFER),
        category(27, "Loan from", "Mkopo uliopokelewa", "call_received", "#42A5F5", CategoryKind.TRANSFER),
        category(28, "Gift to", "Zawadi iliyotolewa", "card_giftcard", "#EC407A", CategoryKind.EXPENSE),
        category(29, "Gift from", "Zawadi iliyopokelewa", "redeem", "#66BB6A", CategoryKind.INCOME)
    )

    val rules = buildList {
        addPatterns(1, "NAIVAS|QUICKMART|CARREFOUR|CHANDARANA|TUSKYS|EASTMATT|CLEANSHELF")
        addPatterns(2, "KFC|JAVA HOUSE|ARTCAFFE|DOMINOS|PIZZA INN|CHICKEN INN|GLOVO|UBER EATS")
        addPatterns(3, "UBER|BOLT|LITTLE CAB|SWVL|MATATU")
        addPatterns(4, "SHELL|TOTAL|RUBIS|OILIBYA|KOBIL|ENGEN")
        addPatterns(5, "KENYA POWER|KPLC|NAIROBI WATER|NAIROBI CITY WATER|ZUKU|SAFARICOM HOME|FAIBA|STARTIMES|DSTV|GOTV")
        addPatterns(12, "NETFLIX|SHOWMAX|SPOTIFY|YOUTUBE|APPLE|GOOGLE")
        addPatterns(9, "SHA|NHIF|AAR|JUBILEE HEALTH|PHARMACY|HOSPITAL")
        addPatterns(10, "JUBILEE|BRITAM|CIC|MADISON|APA")
        addPatterns(8, "SCHOOL|UNIVERSITY|COLLEGE|HELB|KUCCPS")
        addPatterns(6, "RENT|LANDLORD")
        addPatterns(14, "M-SHWARI|KCB M-PESA SAVINGS|SACCO|NCBA LOOP|ABSA MONEY MARKET|ICEA LION|SANLAM")
        addPatterns(19, "SALARY|PAYROLL")
    }

    private fun category(
        id: Long,
        name: String,
        nameSw: String,
        icon: String,
        color: String,
        kind: CategoryKind
    ) = CategoryEntity(id, name, nameSw, icon, color, kind, true, id.toInt())

    private fun MutableList<MerchantRuleEntity>.addPatterns(categoryId: Long, patterns: String) {
        patterns.split('|').filter(String::isNotBlank).forEach { pattern ->
            add(
                MerchantRuleEntity(
                    pattern = pattern,
                    matchType = MatchType.CONTAINS,
                    categoryId = categoryId,
                    origin = RuleOrigin.DEFAULT,
                    priority = 0
                )
            )
        }
    }
}
