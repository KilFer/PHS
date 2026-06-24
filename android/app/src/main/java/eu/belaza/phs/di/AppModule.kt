package eu.belaza.phs.di

import android.content.Context
import androidx.room.Room
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import eu.belaza.phs.data.local.AppDatabase
import eu.belaza.phs.data.local.dao.DailySummaryDao
import eu.belaza.phs.data.local.dao.HealthSessionDao
import eu.belaza.phs.data.local.dao.RawMinuteDao
import eu.belaza.phs.sync.DashboardApi
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun provideDatabase(@ApplicationContext ctx: Context): AppDatabase =
        Room.databaseBuilder(ctx, AppDatabase::class.java, "phs.db")
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .build()

    @Provides fun provideRawMinuteDao(db: AppDatabase): RawMinuteDao         = db.rawMinuteDao()
    @Provides fun provideHealthSessionDao(db: AppDatabase): HealthSessionDao = db.healthSessionDao()
    @Provides fun provideDailySummaryDao(db: AppDatabase): DailySummaryDao   = db.dailySummaryDao()

    @Provides @Singleton
    fun provideOkHttpClient(@ApplicationContext ctx: Context): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                val prefs = EncryptedSharedPreferences.create(
                    ctx, "phs_prefs",
                    MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
                val key = prefs.getString("phs_api_key", "") ?: ""
                val request = chain.request().newBuilder()
                    .addHeader("X-PHS-API-Key", key)
                    .build()
                chain.proceed(request)
            }
            .build()

    @Provides @Singleton
    fun provideDashboardApi(client: OkHttpClient): DashboardApi =
        Retrofit.Builder()
            .baseUrl("https://dashboard.belaza.me/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(DashboardApi::class.java)
}
