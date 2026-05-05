package com.dango.common.models

import kotlinx.serialization.Serializable

@Serializable
enum class InvitationStatus {
    PENDING,
    ACCEPTED,
    DECLINED,
}
