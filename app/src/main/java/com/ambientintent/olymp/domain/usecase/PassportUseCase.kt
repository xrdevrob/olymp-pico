package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.domain.model.CountryCatalogue

/** The summit passport's tally: which of the catalogue's summits are stamped, out of how many. */
class PassportUseCase {
    data class Tally(val stamped: Int, val total: Int)

    /** Only mountains with a walkable hike count; stamps for mountains no longer listed are ignored. */
    operator fun invoke(catalogues: List<CountryCatalogue>, stamps: Set<String>): Tally {
        val walkable = catalogues.flatMap { it.mountains }.filter { it.hike != null }.map { it.id }
        return Tally(stamped = walkable.count { it in stamps }, total = walkable.size)
    }
}
