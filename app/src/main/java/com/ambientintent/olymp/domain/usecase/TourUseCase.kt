package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.domain.model.TourStep

/** Moves through the first-run tour's steps. */
class TourUseCase(private val steps: List<TourStep> = TourStep.entries) {
    val count: Int get() = steps.size

    fun first(): TourStep = steps.first()

    /** The step after [step], or null when [step] is the last (the tour ends). */
    fun next(step: TourStep): TourStep? = steps.getOrNull(steps.indexOf(step) + 1)

    /** The step before [step]; the first step stays put. */
    fun previous(step: TourStep): TourStep = steps.getOrNull(steps.indexOf(step) - 1) ?: step

    /** [step]'s position, counting from 1. */
    fun number(step: TourStep): Int = steps.indexOf(step) + 1

    fun isLast(step: TourStep): Boolean = step == steps.last()
}
