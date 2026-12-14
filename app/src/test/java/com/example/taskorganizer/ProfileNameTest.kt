package com.example.taskorganizer

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileNameTest {
    private val account = SignedInAccount(displayName = "Ada Rossi", email = "test@example.com")

    @Test fun googleNameIsUsedWhenThereIsNoNickname() {
        assertEquals("Ada Rossi", profileGreetingName("", account))
        assertEquals("Ada Rossi", profileGreetingName(readProfileNickname("Utente", false), account))
    }

    @Test fun customNicknameTakesPrecedenceAndCanBeCleared() {
        assertEquals("Ada", profileGreetingName(" Ada ", account))
        assertEquals("Utente", profileGreetingName(readProfileNickname("Utente", true), account))
        assertEquals("Ada Rossi", profileGreetingName(" ", account))
    }

    @Test fun guestAndMissingGoogleNameUseTheLocalizedFallbackInTheUi() {
        assertEquals("", profileGreetingName("", null))
        assertEquals("", profileGreetingName("", account.copy(displayName = "")))
        assertEquals("Ada", profileGreetingName("Ada", null))
    }
}
