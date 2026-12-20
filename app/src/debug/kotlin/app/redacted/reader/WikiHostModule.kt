package app.redacted.reader

import android.content.Context
import android.provider.Settings
import app.redacted.reader.data.WikiBase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

/**
 * Test builds can read a copy of the wiki on this computer instead:
 * `adb shell settings put global redacted_wiki http://10.0.2.2:8080/`
 */
@Module
@InstallIn(SingletonComponent::class)
object WikiHostModule {
    @Provides
    fun wiki(@ApplicationContext context: Context): WikiBase {
        val copy = Settings.Global.getString(context.contentResolver, "redacted_wiki")
        return WikiBase(copy ?: "https://scp-wiki.wikidot.com/", pictures = copy)
    }
}
