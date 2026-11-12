package com.ambientintent.olymp.data.repository

import com.ambientintent.olymp.domain.model.CountryCatalogue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface CatalogueRepository {
    suspend fun load(): List<CountryCatalogue>
}

/**
 * Reads the bundled `catalogue.json`; [readText] is supplied by the caller (e.g. Android assets).
 * Reading and parsing its 640 KB took 150-190 ms on the main thread at launch (emulator), so both run
 * on [dispatcher].
 */
class AssetCatalogueRepository(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val readText: () -> String,
) : CatalogueRepository {
    override suspend fun load(): List<CountryCatalogue> = withContext(dispatcher) { CatalogueParser.parse(readText()) }
}
