package app.redacted.reader.data

import android.content.Context
import android.os.SystemClock
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import coil3.ImageLoader
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object DataModule {
    @Provides
    @Singleton
    fun readerSettings(@ApplicationContext context: Context): DataStore<Preferences> =
        settingsStore { context.preferencesDataStoreFile("reader_settings") }

    @Provides
    fun settings(repository: ReaderSettingsRepository): SettingsSource = repository

    @Provides
    @Singleton
    fun articles(@ApplicationContext context: Context, base: WikiBase): ArticleSource {
        return ArticleRepository {
            WikiClient(wikiHttp(context.version(), encryptedOnly = base.url.startsWith("https:")), base, SystemClock::elapsedRealtime)
        }
    }

    @Provides
    @Singleton
    fun pictures(@ApplicationContext context: Context, base: WikiBase): ImageLoader = pictureLoader(context) {
        pictureHttp(context.version(), SystemClock::elapsedRealtime, standIn = base.pictures?.toHttpUrl())
    }

    private fun Context.version() = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
}

/** A damaged file is replaced by the defaults: losing settings is better than an app that won't open. */
internal fun settingsStore(
    scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
    file: () -> File,
): DataStore<Preferences> = PreferenceDataStoreFactory.create(
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
    scope = scope,
    produceFile = file,
)
