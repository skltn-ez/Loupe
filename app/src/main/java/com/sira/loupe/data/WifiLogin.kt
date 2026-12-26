package com.sira.loupe.data

/** What a Wi-Fi QR code holds. [password] is null for an open network. */
data class WifiLogin(
    val name: String,
    val password: String?,
    val isWpa3: Boolean = false,
    val isHidden: Boolean = false,
) {
    /** Everything that matters, for the card. */
    val summary: String
        get() = "Wi-Fi: $name\n" + if (password == null) "No password" else "Password: $password"

    companion object {
        /** Null for anything Android can't join from a code: other texts, WEP and company logins. */
        fun parse(text: String): WifiLogin? {
            val code = text.trim()
            if (!code.startsWith("WIFI:", ignoreCase = true)) return null
            val fields = fieldsOf(code.substring(5))
            val name = fields["S"].orEmpty()
            // Android takes names of up to 32 bytes.
            if (name.isEmpty() || name.toByteArray().size > 32) return null
            val password = fields["P"].orEmpty()
            val isHidden = fields["H"].equals("true", ignoreCase = true)
            return when (fields["T"].orEmpty().uppercase()) {
                "", "NOPASS" -> WifiLogin(name, null, isHidden = isHidden).takeIf { password.isEmpty() }
                "WPA", "WPA2", "WPA3", "SAE" -> {
                    val isWpa3 = fields["T"].equals("SAE", true) || fields["T"].equals("WPA3", true)
                    WifiLogin(name, password, isWpa3, isHidden).takeIf {
                        password.length in 8..63 && password.all { it in ' '..'~' }
                    }
                }
                else -> null
            }
        }

        /** Splits "S:name;P:pass;;". A backslash makes the next character an ordinary one. */
        private fun fieldsOf(code: String): Map<String, String> {
            val fields = mutableMapOf<String, String>()
            var key: String? = null
            val part = StringBuilder()
            var i = 0
            while (i < code.length) {
                val char = code[i]
                when {
                    char == '\\' && i + 1 < code.length -> part.append(code[++i])
                    char == ':' && key == null -> {
                        key = part.toString().uppercase()
                        part.clear()
                    }
                    char == ';' -> {
                        key?.let { fields.putIfAbsent(it, part.toString()) }
                        key = null
                        part.clear()
                    }
                    else -> part.append(char)
                }
                i++
            }
            key?.let { fields.putIfAbsent(it, part.toString()) }
            return fields
        }
    }
}
