package com.sudutcorp.sudutbulat.data.model

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName

/**
 * Data model for users in Firestore collection `users`.
 * Document ID is the user's login code / username (e.g., "owner", "gudang", "staff_dimas").
 */
data class User(
    @DocumentId
    val id: String = "",

    val name: String = "",

    val email: String = "",

    val phone: String? = null,

    val role: Role = Role.OUTLET,

    @get:PropertyName("outlet_id")
    @set:PropertyName("outlet_id")
    var outletId: String? = null,

    @get:PropertyName("is_active")
    @set:PropertyName("is_active")
    var isActive: Boolean = true,

    val authUid: String? = null,

    @get:PropertyName("photo_url")
    @set:PropertyName("photo_url")
    var photoUrl: String? = null
) {
    // Backwards-compatibility getter for uid
    @get:Exclude
    val uid: String get() = authUid ?: id
}
