package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.data.repository.CatalogueRepository
import com.ambientintent.olymp.domain.model.CountryCatalogue
import com.ambientintent.olymp.domain.model.SoundCredit

/** Loads the catalogue and keeps each country to the five mountains the carousel shows. */
class LoadCatalogueUseCase(private val repository: CatalogueRepository) {
    suspend operator fun invoke(): List<CountryCatalogue> =
        repository.load().map { it.copy(mountains = it.mountains.take(CAROUSEL_SIZE)) }

    suspend fun sounds(): List<SoundCredit> = repository.loadSounds()

    companion object {
        const val CAROUSEL_SIZE = 5
    }
}
