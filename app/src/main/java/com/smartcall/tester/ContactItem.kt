package com.smartcall.tester

data class ContactItem(
    val id: Long,
    val name: String,
    val rawNumber: String,
    val normalizedNumber: String,
    var isSelected: Boolean = false,
    val photoUri: String? = null,
    val isCustom: Boolean = false,
    val lookupKey: String? = null
)
