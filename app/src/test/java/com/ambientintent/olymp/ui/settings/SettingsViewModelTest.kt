package com.ambientintent.olymp.ui.settings

import com.ambientintent.olymp.data.repository.InMemorySettingsRepository
import com.ambientintent.olymp.domain.model.AppLanguage
import com.ambientintent.olymp.domain.model.TourStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsViewModelTest {

    @Test
    fun `first launch starts the tour`() {
        val vm = SettingsViewModel(InMemorySettingsRepository())
        assertEquals(TourStep.Welcome, vm.state.value.tourStep)
        assertEquals(1, vm.state.value.tourNumber)
        assertEquals(TourStep.entries.size, vm.state.value.tourCount)
    }

    @Test
    fun `a seen tour does not start again`() {
        val vm = SettingsViewModel(InMemorySettingsRepository(tourSeen = true))
        assertNull(vm.state.value.tourStep)
    }

    @Test
    fun `finishing the tour marks it seen`() {
        val repo = InMemorySettingsRepository()
        val vm = SettingsViewModel(repo)
        repeat(TourStep.entries.size - 1) { vm.onEvent(SettingsEvent.TourNext) }
        assertTrue(vm.state.value.tourLast)
        assertFalse(repo.tourSeen)
        vm.onEvent(SettingsEvent.TourNext)
        assertNull(vm.state.value.tourStep)
        assertTrue(repo.tourSeen)
    }

    @Test
    fun `skipping marks the tour seen and back steps back`() {
        val repo = InMemorySettingsRepository()
        val vm = SettingsViewModel(repo)
        vm.onEvent(SettingsEvent.TourNext)
        vm.onEvent(SettingsEvent.TourBack)
        assertEquals(TourStep.Welcome, vm.state.value.tourStep)
        vm.onEvent(SettingsEvent.TourSkip)
        assertNull(vm.state.value.tourStep)
        assertTrue(repo.tourSeen)
    }

    @Test
    fun `replay closes settings and starts from the first step`() {
        val vm = SettingsViewModel(InMemorySettingsRepository(tourSeen = true))
        vm.onEvent(SettingsEvent.OpenSettings)
        assertTrue(vm.state.value.settingsOpen)
        vm.onEvent(SettingsEvent.ReplayTour)
        assertFalse(vm.state.value.settingsOpen)
        assertEquals(TourStep.Welcome, vm.state.value.tourStep)
    }

    @Test
    fun `the picked language is kept`() {
        val repo = InMemorySettingsRepository()
        val vm = SettingsViewModel(repo)
        vm.onEvent(SettingsEvent.SelectLanguage(AppLanguage.Chinese))
        assertEquals(AppLanguage.Chinese, vm.state.value.language)
        assertEquals(AppLanguage.Chinese, repo.language)
        assertEquals(AppLanguage.Chinese, SettingsViewModel(repo).state.value.language)
    }
}
