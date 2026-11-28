package com.sudutcorp.sudutbulat.data.model

import com.google.firebase.firestore.PropertyName

enum class Role(val firestoreValue: String, val displayName: String) {
    @PropertyName("owner")
    OWNER("owner", "Owner"),

    @PropertyName("warehouse")
    WAREHOUSE("warehouse", "Admin Gudang"),

    @PropertyName("outlet")
    OUTLET("outlet", "Staf Outlet");

    companion object {
        val GUDANG: Role get() = WAREHOUSE

        fun fromString(raw: String?): Role? {
            return when (raw?.trim()?.lowercase()) {
                "owner" -> OWNER
                "warehouse", "gudang", "admin" -> WAREHOUSE
                "outlet", "staff" -> OUTLET
                else -> null
            }
        }
    }
}
