package com.example.fitlocket.util

/**
 * Định dạng số với dấu chấm phân cách hàng nghìn.
 * Ví dụ: 12345 → "12.345"
 */
fun formatNumber(number: Number): String {
    return number.toLong().toString().reversed().chunked(3).joinToString(".").reversed()
}
