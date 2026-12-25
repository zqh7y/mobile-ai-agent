package com.zqh7y.showonce.brain

/**
 * Apps the app never watches and never works in.
 *
 * The names below were checked one by one against Google Play or RuStore on 25 December 2026. The parts catch the
 * thousands of others.
 */
object OffLimits {
    private val parts = listOf(
        "bank", "wallet", "crypto", "bitcoin", "broker", "trading", "authenticator", "password", "passwd", "keepass",
        "payments", "fintech", "2fa", "otp", "securid",
    )

    /** Well-known ones whose package name doesn't always say what they are. */
    private val known = setOf(
        // Israel
        "com.ideomobile.hapoalim", "com.ideomobile.mercantile", "com.ideomobile.discount", "com.ideomobile.leumicard",
        "com.leumi.leumiwallet", "com.mizrahitefahot.nh", "com.mizrahitefahot.mj", "com.mizrahitefahot.cm",
        "com.fibi.nativeapp", "com.pepper.ldb", "com.bnhp.payments.paymentsapp", "com.payboxapp", "com.onoapps.cal4u",
        "com.isracard.hatavot", "il.co.firstdigitalbank",
        // Russia
        "ru.sberbankmobile", "com.idamob.tinkoff.android", "ru.tinkoff.investing", "ru.vtb24.mobilebanking.android",
        "ru.alfabank.mobile.android", "ru.raiffeisennews", "ru.gazprombank.android.mobilebank.app", "ru.nspk.sbpay",
        "ru.nspk.mirpay", "ru.yoo.money", "com.yandex.bank", "ru.ozon.fintech.finance", "ru.sovcomcard.halva.v1",
        "ru.rshb.dbo", "com.openbank",
        // Ukraine
        "ua.privatbank.ap24", "com.ftband.mono", "ua.oschadbank.flumo", "ua.raiffeisen.myraif",
        "com.ukrsibbank.uso.android", "com.fuib.android.spot.online", "ua.com.abank",
        // USA
        "com.chase.sig.android", "com.infonow.bofa", "com.wf.wellsfargomobile", "com.citi.citimobile",
        "com.usaa.mobile.android.usaa", "com.konylabs.capitalone", "com.americanexpress.android.acctsvcs.us",
        "com.discoverfinancial.mobile", "com.venmo", "com.squareup.cash", "com.paypal.android.p2pmobile",
        "com.robinhood.android", "com.schwab.mobile", "com.fidelity.android", "com.coinbase.android", "com.sofi.mobile",
        "com.xoom.android.app", "com.affirm.central", "com.afterpaymobile.us",
        // Europe and worldwide
        "de.number26.android", "com.revolut.revolut", "com.transferwise.android", "com.starlingbank.android",
        "co.uk.getmondo", "com.barclays.android.barclaysmobilebanking", "uk.co.hsbc.hsbcukmobilebanking",
        "com.ing.mobile", "com.starfinanz.smob.android.sfinanzstatus", "de.commerzbanking.mobil",
        "com.db.pwcc.dbmobile", "fr.creditagricole.androidapp", "net.bnpparibas.mescomptes", "com.bbva.bbvacontigo",
        "es.lacaixa.mobile.android.newwapicon", "com.latuabancaperandroid", "pl.pkobp.iko", "com.pozitron.iscep",
        "com.garanti.cepsubesi", "com.myklarnamobile", "com.moneybookers.skrillpayments",
        "com.moneybookers.skrillpayments.neteller", "com.google.android.apps.walletnfcrel", "com.samsung.android.spay",
        "com.binance.dev", "com.kraken.trade", "com.bybit.app", "com.okinc.okex.gp", "io.metamask",
        "com.wallet.crypto.trustapp", "app.phantom", "com.etoro.openbook", "com.avuscapital.trading212",
        "net.metaquotes.metatrader4", "net.metaquotes.metatrader5",
        // Australia and India
        "com.anz.android.gomoney", "au.com.nab.mobile", "net.one97.paytm", "com.phonepe.app",
        // Passwords and codes
        "com.google.android.apps.authenticator2", "com.azure.authenticator", "com.authy.authy",
        "com.beemdevelopment.aegis", "com.duosecurity.duomobile", "com.okta.android.auth", "com.x8bit.bitwarden",
        "com.onepassword.android", "com.lastpass.lpandroid", "com.dashlane",
        "com.nordpass.android.app.password.manager", "com.callpod.android_apps.keeper",
        "keepass2android.keepass2android", "com.kunzisoft.keepass.free", "proton.android.pass",
    )

    fun isOffLimits(packageName: String): Boolean {
        val p = packageName.lowercase()
        if (p in known) return true
        return p.split('.').any { part -> parts.any { it in part } }
    }
}
