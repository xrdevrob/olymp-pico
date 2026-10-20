package com.ambientintent.olymp

import com.ambientintent.olymp.data.repository.CatalogueParser
import com.ambientintent.olymp.data.repository.CatalogueRepository
import com.ambientintent.olymp.domain.model.CountryCatalogue
import java.io.File

/** The real bundled catalogue; unit tests run with the module directory as working dir. */
val bundledCatalogueText: String by lazy { File("src/main/assets/catalogue.json").readText() }

val bundledCatalogue: List<CountryCatalogue> by lazy { CatalogueParser.parse(bundledCatalogueText) }

class FakeCatalogueRepository(
    private val result: () -> List<CountryCatalogue> = { bundledCatalogue },
) : CatalogueRepository {
    var loads = 0
        private set

    override suspend fun load(): List<CountryCatalogue> {
        loads++
        return result()
    }
}
