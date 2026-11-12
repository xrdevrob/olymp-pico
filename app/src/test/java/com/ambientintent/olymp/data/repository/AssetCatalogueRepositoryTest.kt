package com.ambientintent.olymp.data.repository

import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetCatalogueRepositoryTest {

    @Test
    fun `the catalogue is read and parsed on the given dispatcher, not the caller's thread`() {
        val executor = Executors.newSingleThreadExecutor { Thread(it, "catalogue-test") }
        try {
            var readOn: String? = null
            val repository = AssetCatalogueRepository(executor.asCoroutineDispatcher()) {
                readOn = Thread.currentThread().name
                File("src/main/assets/catalogue.json").readText()
            }
            val catalogues = runBlocking { repository.load() }
            assertEquals("catalogue-test", readOn?.substringBefore(" @"))
            assertTrue(catalogues.isNotEmpty())
        } finally {
            executor.shutdown()
        }
    }
}
