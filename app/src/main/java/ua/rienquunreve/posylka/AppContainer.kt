package ua.rienquunreve.posylka

import android.content.Context
import androidx.room.Room
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import ua.rienquunreve.posylka.data.db.PosylkaDatabase
import ua.rienquunreve.posylka.data.prefs.SettingsRepository
import ua.rienquunreve.posylka.data.provider.CainiaoProvider
import ua.rienquunreve.posylka.data.provider.CarrierProvider
import ua.rienquunreve.posylka.data.provider.MeestProvider
import ua.rienquunreve.posylka.data.provider.NovaPoshtaProvider
import ua.rienquunreve.posylka.data.provider.UkrposhtaProvider
import ua.rienquunreve.posylka.data.repo.ParcelsRepository
import ua.rienquunreve.posylka.domain.model.Carrier

/** Manual dependency container for Posylka. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "Posylka/${BuildConfig.VERSION_NAME} (Android; +https://rienquunreve.com)")
                .build()
            chain.proceed(request)
        }
        .build()

    val database: PosylkaDatabase = Room.databaseBuilder(
        appContext,
        PosylkaDatabase::class.java,
        "posylka.db",
    )
        .fallbackToDestructiveMigration()
        .build()

    val settings: SettingsRepository = SettingsRepository(appContext)

    val novaPoshtaProvider: NovaPoshtaProvider = NovaPoshtaProvider(httpClient)
    val ukrposhtaProvider: UkrposhtaProvider = UkrposhtaProvider(httpClient)
    val meestProvider: MeestProvider = MeestProvider(httpClient)
    val cainiaoProvider: CainiaoProvider = CainiaoProvider(httpClient)

    val providers: Map<Carrier, CarrierProvider> = mapOf(
        Carrier.NOVA_POSHTA to novaPoshtaProvider,
        Carrier.UKRPOSHTA to ukrposhtaProvider,
        Carrier.MEEST to meestProvider,
        Carrier.CHINA_INTL to cainiaoProvider,
    )

    val parcels: ParcelsRepository = ParcelsRepository(
        dao = database.parcelDao(),
        providers = providers,
    )
}
