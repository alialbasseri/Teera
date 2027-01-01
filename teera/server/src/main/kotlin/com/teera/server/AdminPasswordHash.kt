package com.teera.server

/**
 * Prints the hash Render's ADMIN_PASSWORD_HASH wants, for a password typed at the prompt:
 *
 *     gradlew -q :server:adminPasswordHash
 *
 * The password is read without echo where there is a console, and is never printed or saved.
 */
fun main() {
    val console = System.console()
    val password = if (console != null) {
        String(console.readPassword("Admin password: ") ?: CharArray(0))
    } else {
        print("Admin password: ")
        readLine().orEmpty()
    }
    if (password.length < 10) {
        System.err.println("Use at least 10 characters.")
        kotlin.system.exitProcess(1)
    }
    println(com.teera.room.PasswordHash.make(password))
}
