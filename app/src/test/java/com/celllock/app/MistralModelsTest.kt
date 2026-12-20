package com.celllock.app

import com.celllock.app.ai.MistralModels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MistralModelsTest {

    @Test
    fun oldOrEmptyModelsResolveToMistral5Flash() {
        assertEquals("mistral-5-flash", MistralModels.resolve("deepseek-v4.1-flash-1017"))
        assertEquals("mistral-5-flash", MistralModels.resolve("  "))
        assertEquals("mistral-large-latest", MistralModels.resolve("mistral-large-latest"))
    }

    @Test
    fun invalidModelRetriesEndAtFallback() {
        assertEquals("mistral-small-latest", MistralModels.retryAfterInvalid("mistral-5-flash"))
        assertEquals("mistral-5-flash", MistralModels.retryAfterInvalid("my-typo-model"))
        assertNull(MistralModels.retryAfterInvalid("mistral-small-latest"))
        assertTrue(MistralModels.isInvalidModelError(400, "{\"message\":\"Invalid model: x\"}"))
    }

    @Test
    fun cutAnswersEndOnAFullSentence() {
        val cut = "Vas muy bien con el agua. Te faltan dos tareas. Además deberías pesar"
        assertEquals("Vas muy bien con el agua. Te faltan dos tareas.", MistralModels.finishSentences(cut, "length"))
        assertEquals(cut, MistralModels.finishSentences(cut, "stop"))
        assertEquals("Hola sin punto…", MistralModels.finishSentences("Hola sin punto", "length"))
    }
}
