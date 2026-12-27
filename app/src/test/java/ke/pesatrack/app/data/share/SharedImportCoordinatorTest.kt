package ke.pesatrack.app.data.share

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.db.SeedDatabaseCallback
import ke.pesatrack.app.data.parser.ParserPipeline
import ke.pesatrack.app.domain.TxType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class SharedImportCoordinatorTest {
    private lateinit var database: AppDatabase
    private lateinit var coordinator: SharedImportCoordinator
    private val now = 1_800_000_000_000L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(SeedDatabaseCallback())
            .allowMainThreadQueries()
            .build()
        coordinator = SharedImportCoordinator(database, ParserPipeline())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun previewResolvesMerchantRuleCategoryAndUsesSmsSender() = runBlocking {
        val text = "SHK1A2B3C52 Confirmed. Ksh350.00 paid to NAIVAS SUPERMARKET. " +
            "on 5/11/26 at 2:15 PM. New M-PESA balance is Ksh1,200.50. " +
            "Transaction cost, Ksh0.00."

        val preview = coordinator.preview(text, now = now) as SharedImportPreview.Ready

        assertEquals("MPESA", preview.draft.sender)
        assertEquals(1L, preview.draft.categoryId)
        assertEquals("Groceries", preview.draft.categoryName)
        assertEquals("Vyakula", preview.draft.categoryNameSw)
        assertEquals(TxType.TILL, preview.draft.parsed.type)
        assertEquals(35_000L, preview.draft.parsed.amountCents)
    }

    @Test
    fun savingPreservesForeignCurrencyAndPreviewDetectsDuplicate() = runBlocking {
        val text = "CONFIRMED. USD 2.75, Auth for card 4478..1489 at Google CLOUD ZZ25xJ " +
            "on 2026-12-01 23:45:03 Ref:633520348701."

        val preview = coordinator.preview(text, now = now) as SharedImportPreview.Ready
        assertEquals("USD", preview.draft.parsed.currency)
        assertEquals(275L, preview.draft.parsed.amountCents)

        val saved = coordinator.save(preview.draft, now = now)
        assertTrue(saved is SharedImportSaveResult.Saved)

        val stored = database.transactionDao().byDedupeKey(preview.draft.dedupeKey)
        assertNotNull(stored)
        assertEquals("USD", stored?.currency)
        assertEquals(275L, stored?.amountCents)
        assertEquals(TxType.BANK_DEBIT, stored?.type)
        assertEquals(null, stored?.smsId)

        assertEquals(
            SharedImportPreview.Rejected(SharedImportRejection.Duplicate),
            coordinator.preview(text, now = now)
        )
        assertEquals(
            SharedImportSaveResult.Duplicate,
            coordinator.save(preview.draft, now = now)
        )
    }

    @Test
    fun rejectedSharedTextIsNeverStored() = runBlocking {
        val preview = coordinator.preview(
            "Your OTP verification code is 123456. Do not share it.",
            now = now
        )

        assertEquals(SharedImportPreview.Rejected(SharedImportRejection.Ignored), preview)
        assertTrue(database.transactionDao().visibleForUi().isEmpty())
    }
}
