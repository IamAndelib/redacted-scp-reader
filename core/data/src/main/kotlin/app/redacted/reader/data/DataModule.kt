package app.redacted.reader.data

import android.content.Context
import android.os.SystemClock
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
    @Singleton
    fun articles(@ApplicationContext context: Context, base: WikiBase): ArticleSource {
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        return ArticleRepository {
            WikiClient(wikiHttp(version, encryptedOnly = base.url.startsWith("https:")), base, SystemClock::elapsedRealtime)
        }
    }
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
