package com.example.data

/**
 * Matches incoming caller numbers or caller ID display names against the user's
 * Room-stored lock-bypass whitelist without requiring CALL_LOG permissions.
 */
object PhoneNumberMatcher {

    private val emergencyCodes = setOf("911", "112", "999", "000", "110", "119")
    private val phoneCandidateRegex = Regex("""\+?\d[\d\s\-().]{2,}\d""")

    fun normalizeDigits(raw: String): String = raw.filter { it.isDigit() }

    fun isEmergencyNumber(raw: String): Boolean {
        val digits = normalizeDigits(raw)
        return digits in emergencyCodes
    }

    fun matchesNumber(candidateRaw: String, whitelistedRaw: String): Boolean {
        val a = normalizeDigits(candidateRaw)
        val b = normalizeDigits(whitelistedRaw)
        if (a.length < 3 || b.length < 3) return false
        if (a == b) return true
        // Match trailing local digits when country codes differ (e.g. +1 555-123-4567 vs 5551234567)
        val suffixLen = minOf(a.length, b.length)
        if (suffixLen >= 7) {
            val checkLen = minOf(suffixLen, 10)
            if (a.takeLast(checkLen) == b.takeLast(checkLen)) return true
            if (a.takeLast(7) == b.takeLast(7)) return true
        }
        return false
    }

    /**
     * Checks incoming call notification metadata strings (caller title, text, tel: URIs)
     * against all active [TrustedContactEntity] entries. Returns the matched contact if
     * the caller is allowed to bypass the lock.
     */
    fun findMatchingWhitelistedContact(
        callerSignals: List<String>,
        contacts: List<TrustedContactEntity>
    ): TrustedContactEntity? {
        val activeContacts = contacts.filter { it.bypassEnabled }
        if (activeContacts.isEmpty() || callerSignals.isEmpty()) return null

        val extractedNumbers = callerSignals.flatMap { text ->
            val cleanUri = text.removePrefix("tel:")
            val regexMatches = phoneCandidateRegex.findAll(cleanUri).map { it.value }.toList()
            if (regexMatches.isNotEmpty()) regexMatches else listOf(cleanUri)
        }

        // 1. Match by normalized phone number first (most accurate)
        for (contact in activeContacts) {
            for (candidate in extractedNumbers) {
                if (matchesNumber(candidate, contact.phoneNumber)) {
                    return contact
                }
            }
        }

        // 2. Fallback: match saved contact name against caller ID display title
        for (contact in activeContacts) {
            val trimmedName = contact.name.trim()
            if (trimmedName.length < 2) continue
            for (signal in callerSignals) {
                val trimmedSignal = signal.trim()
                if (trimmedSignal.equals(trimmedName, ignoreCase = true) ||
                    trimmedSignal.contains(trimmedName, ignoreCase = true)
                ) {
                    return contact
                }
            }
        }

        return null
    }

    fun containsEmergencySignal(callerSignals: List<String>): Boolean {
        return callerSignals.any { signal ->
            val clean = signal.removePrefix("tel:")
            isEmergencyNumber(clean) ||
                phoneCandidateRegex.findAll(clean).any { isEmergencyNumber(it.value) }
        }
    }
}
