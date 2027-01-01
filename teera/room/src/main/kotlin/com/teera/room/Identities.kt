package com.teera.room

import com.teera.core.ServerMessage

/**
 * Signing in with Google or Facebook: the server, not the phone, asks Google or Facebook
 * whether a token is real and whose it is. The cloud server does that over the internet
 * (server/SocialIdentities); a phone hosting a table on the Wi-Fi checks nothing and
 * offers nothing.
 */
interface Identities {
    /** What phones need to offer these sign-ins; null when none can be checked. */
    val keys: ServerMessage.SignInKeys? get() = null

    /** Whose [token] from [provider] is, or null when it is not a real one for this game. */
    suspend fun check(provider: String, token: String): Identity? = null

    companion object {
        val NONE = object : Identities {}
    }
}

/**
 * A person Google or Facebook vouched for. [key] is what their account is kept under: the
 * email when the provider confirmed one, so the same person by Google, Facebook or a
 * password is one player; otherwise "facebook:<id>".
 *
 * [profile] is what else the provider said, for the developer's page only (for Facebook:
 * gender, age range and home town, when the player allowed them); blank when nothing.
 */
data class Identity(val key: String, val name: String = "", val shown: String = key, val profile: String = "")
