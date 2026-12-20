package app.redacted.reader

import app.redacted.reader.data.WikiBase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object WikiHostModule {
    @Provides
    fun wiki() = WikiBase("https://scp-wiki.wikidot.com/")
}
