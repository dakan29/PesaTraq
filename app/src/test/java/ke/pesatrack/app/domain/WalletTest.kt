package ke.pesatrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class WalletTest {
    @Test
    fun mpesaTransactionsStayInMpesaEvenWhenTheyMentionOtherWallets() {
        val wallet = walletOf(
            sender = "MPESA",
            source = TxSource.MPESA,
            counterparty = "Equitel",
            body = "QK12ABC34D Confirmed. Ksh 100.00 sent to Equitel via PesaLink."
        )

        assertEquals(Wallet.MPESA, wallet)
    }

    @Test
    fun airtelAlertsMapToAirtelMoney() {
        assertEquals(
            Wallet.AIRTEL_MONEY,
            walletOf("AIRTEL MONEY", TxSource.AIRTEL, "JOHN DOE", "You received Ksh 500 from JOHN DOE")
        )
    }

    @Test
    fun pesalinkNoticesSentByBanksAreDetected() {
        assertEquals(
            Wallet.PESALINK,
            walletOf(
                sender = "KCB",
                source = TxSource.BANK,
                counterparty = "JOHN DOE",
                body = "You have received Ksh 1,000.00 from JOHN DOE via PesaLink."
            )
        )
    }

    @Test
    fun pesalinkSpacingAndCaseDoNotMatter() {
        assertEquals(
            Wallet.PESALINK,
            walletOf("Equity Bank", TxSource.BANK, "MARY", "Debited Ksh 250 through PESA LINK transfer")
        )
    }

    @Test
    fun equitelSenderMapsToEquitel() {
        assertEquals(
            Wallet.EQUITEL,
            walletOf("Equitel", TxSource.BANK, "JOHN DOE", "Ksh 100.00 sent to JOHN DOE")
        )
    }

    @Test
    fun ordinaryBankAlertsStayInTheBankWallet() {
        assertEquals(
            Wallet.BANK,
            walletOf("Equity Bank", TxSource.BANK, "SUPERMARKET", "Debited Ksh 500.00")
        )
    }

    @Test
    fun utilityAndTelecomAlertsAreNotCountedAsBankWallets() {
        assertEquals(
            Wallet.OTHER,
            walletOf("KENYA POWER", TxSource.BANK, "KPLC", "Token 1234 Amt:1000.00")
        )
        assertEquals(
            Wallet.OTHER,
            walletOf("SAFARICOM", TxSource.OTHER, "Safaricom Airtime", "You bought Ksh 100 of airtime")
        )
    }
}
