package com.example.domain.model

/**
 * Mirrors `src/utils/passwordRules.ts` and `server/passwords.ts`.
 */
object PasswordRules {
    const val MIN_LENGTH = 6
    const val MAX_LENGTH = 200
    const val LENGTH_MESSAGE = "Password must be at least $MIN_LENGTH characters."

    private val COMMON_PASSWORDS = setOf(
        "password", "password1", "password12", "password123", "passw0rd",
        "1234567890", "12345678", "123456789", "0123456789",
        "qwertyuiop", "qwerty123", "qwerty1234", "1q2w3e4r5t", "iloveyou",
        "admin", "admin123", "admin1234", "admin12345",
        "welcome123", "letmein123", "paceit", "paceit123", "paceit1234", "pace_it",
        "abc1234567", "1111111111", "0000000000", "123456", "1234567",
        "654321", "111111", "000000", "123123", "112233", "121212",
        "abc123", "abcdef", "qwerty", "qwerty1", "asdfgh", "zxcvbn",
        "pass1234", "admin1", "admin12", "pace123", "pace1234", "paceit1", "paceit12",
    )

    private val USERNAME_REGEX = Regex("^[a-z0-9_.-]{3,32}$")

    fun normalizeUsername(raw: String): String =
        raw.trim().lowercase().replace(Regex("\\s+"), "_")

    fun validateUsername(raw: String): String? {
        val norm = normalizeUsername(raw)
        if (!USERNAME_REGEX.matches(norm)) {
            return "Username must be 3–32 characters using letters, digits, _, ., or -."
        }
        return null
    }

    fun passwordProblem(password: String, username: String? = null): String? {
        if (password.length < MIN_LENGTH) return LENGTH_MESSAGE
        if (password.length > MAX_LENGTH) return "Password is too long (200 characters at most)."
        val lower = password.lowercase()
        if (COMMON_PASSWORDS.contains(lower) || password.all { it == password.first() }) {
            return "That password is too common. Choose a less guessable one."
        }
        val normUser = username?.let { normalizeUsername(it) }.orEmpty()
        if (normUser.isNotEmpty() && (lower == normUser || (normUser.length >= 4 && lower.contains(normUser)))) {
            return "The password must not contain the username."
        }
        return null
    }
}
