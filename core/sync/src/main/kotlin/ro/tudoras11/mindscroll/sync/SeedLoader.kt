package ro.tudoras11.mindscroll.sync

import kotlinx.coroutines.flow.first
import ro.tudoras11.mindscroll.data.TopicImporter
import ro.tudoras11.mindscroll.data.db.ContentDao
import ro.tudoras11.mindscroll.model.ContentParser
import ro.tudoras11.mindscroll.model.ParseResult

/** Conținutul din `assets/seed/`, ca aplicația să aibă topicuri și fără rețea la prima pornire. */
class SeedLoader(
    private val readAsset: (String) -> String,
    private val importer: TopicImporter,
    private val contentDao: ContentDao,
) {
    suspend fun loadIfEmpty() {
        if (contentDao.topics().first().isNotEmpty()) return
        val index = (ContentParser.parseIndex(readAsset("seed/index.json")) as? ParseResult.Ok)?.value ?: return
        importer.importDomains(index.domains)
        for (entry in index.topics) {
            val bundle = ContentParser.parseBundle(readAsset("seed/" + entry.path))
            if (bundle is ParseResult.Ok) importer.import(bundle.value, entry.hash)
        }
    }
}
