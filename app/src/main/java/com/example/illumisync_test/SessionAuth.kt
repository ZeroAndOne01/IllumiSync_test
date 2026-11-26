
package com.example.illumisync_test

object SessionAuth {

    var loggedInUser: String? = null
        private set

    val isLoggedIn: Boolean
        get() = loggedInUser != null

    val isAdmin: Boolean
        get() = loggedInUser.equals("admin", ignoreCase = true)

    fun login(username: String) {
        loggedInUser = username.trim()
    }

    fun logout() {
        loggedInUser = null
    }
}
