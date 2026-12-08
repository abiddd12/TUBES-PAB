package com.ruangboga.app.data.remote

/**
 * Bentuk respons yang sama untuk semua endpoint API:
 * { "success": true, "message": "...", "data": ..., "errors": { "field": "pesan" } }
 */
data class ApiResponse<T>(
    val success: Boolean,
    val message: String,
    val data: T?,
    val errors: Map<String, String>? = null,
)
