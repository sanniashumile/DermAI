package com.skinai.app.util

/** Pakistani CNIC: 13 digits, written 12345-1234567-1. */
object Cnic {
    fun digits(input: String): String = input.filter { it.isDigit() }.take(13)

    fun isValid(digits: String): Boolean = digits.length == 13

    /** 1234512345671 -> 12345-1234567-1 (partial input is formatted as far as it goes). */
    fun format(digits: String): String = buildString {
        digits.forEachIndexed { i, c ->
            if (i == 5 || i == 12) append('-')
            append(c)
        }
    }

    /** For showing on screen: only the last 4 digits, e.g. •••••-•••4567-1 */
    fun masked(digits: String): String =
        format(digits.mapIndexed { i, c -> if (i < digits.length - 4) '•' else c }.joinToString(""))
}
