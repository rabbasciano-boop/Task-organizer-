package com.example.taskorganizer

internal const val NICKNAME_KEY = "nickname"
internal const val NICKNAME_EXPLICIT_KEY = "nickname_explicit"
internal const val NICKNAME_TIP_SEEN_KEY = "nickname_tip_seen"

internal fun readProfileNickname(saved: String?, explicitlyChosen: Boolean): String {
    val nickname = saved.orEmpty().trim()
    // Older versions saved the Italian default even when the field was empty.
    return if (!explicitlyChosen && nickname == "Utente") "" else nickname
}

internal fun profileGreetingName(nickname: String, account: SignedInAccount?): String =
    nickname.trim().ifBlank { account?.displayName.orEmpty().trim() }
