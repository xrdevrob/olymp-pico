package com.ambientintent.olymp.data.repository

import com.ambientintent.olymp.domain.model.CountryCatalogue
import com.ambientintent.olymp.domain.model.SoundCredit

interface CatalogueRepository {
    suspend fun load(): List<CountryCatalogue>

    /** Credits for the soundscapes' field recordings. */
    suspend fun loadSounds(): List<SoundCredit> = emptyList()
}

/** Reads the bundled `catalogue.json`; [readText] is supplied by the caller (e.g. Android assets). */
class AssetCatalogueRepository(
    private val readText: () -> String,
) : CatalogueRepository {
    override suspend fun load(): List<CountryCatalogue> = CatalogueParser.parse(readText())
    override suspend fun loadSounds(): List<SoundCredit> = CatalogueParser.parseSounds(readText())
}
