package com.ambientintent.olymp.data.repository

import com.ambientintent.olymp.domain.model.CountryCatalogue

interface CatalogueRepository {
    suspend fun load(): List<CountryCatalogue>
}

/** Reads the bundled `catalogue.json`; [readText] is supplied by the caller (e.g. Android assets). */
class AssetCatalogueRepository(
    private val readText: () -> String,
) : CatalogueRepository {
    override suspend fun load(): List<CountryCatalogue> = CatalogueParser.parse(readText())
}
