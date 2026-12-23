package app.redacted.reader.data

import android.content.Context
import android.os.SystemClock
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import app.redacted.reader.model.ListedFile
import app.redacted.reader.model.Proposal
import coil3.ImageLoader
import dagger.Lazy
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

    /** One for everything that is read from the wiki, so after an error all of it waits. */
    @Provides
    @Singleton
    fun wiki(@ApplicationContext context: Context, base: WikiBase): WikiClient =
        WikiClient(wikiHttp(context.version(), encryptedOnly = base.url.startsWith("https:")), base, SystemClock::elapsedRealtime)

    @Provides
    @Singleton
    fun facts(): ShippedFacts = ShippedFacts()

    @Provides
    @Singleton
    fun articles(@ApplicationContext context: Context, facts: ShippedFacts, wiki: Lazy<WikiClient>): ArticleSource {
        val pages = KeptPages({ File(context.noBackupFilesDir, "pages") }, System::currentTimeMillis)
        return ArticleRepository(facts, pages, System::currentTimeMillis, connect = wiki::get)
    }

    @Provides
    @Singleton
    fun archive(@ApplicationContext context: Context, wiki: Lazy<WikiClient>): ArchiveSource =
        ArchiveLists({ File(context.noBackupFilesDir, "archive") }, System::currentTimeMillis, wiki::get)

    @Provides
    @Singleton
    fun proposals(@ApplicationContext context: Context, wiki: Lazy<WikiClient>): ListSource<Proposal> =
        KeptList(ProposalForm, { File(context.noBackupFilesDir, "archive/proposals.json") }, System::currentTimeMillis, wiki::get)

    @Provides
    @Singleton
    fun jokes(@ApplicationContext context: Context, wiki: Lazy<WikiClient>): ListSource<ListedFile> =
        KeptList(JokeForm, { File(context.noBackupFilesDir, "archive/jokes.json") }, System::currentTimeMillis, wiki::get)

    @Provides
    @Singleton
    fun record(@ApplicationContext context: Context): ReadingRecord = SavedRecord(
        settingsStore { recordFile(context.noBackupFilesDir) },
        KeptMarks { File(context.noBackupFilesDir, "places") },
        System::currentTimeMillis,
    )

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
