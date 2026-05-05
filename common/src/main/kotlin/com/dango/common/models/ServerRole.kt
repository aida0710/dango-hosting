package com.dango.common.models

import kotlinx.serialization.Serializable

@Serializable
enum class ServerRole {
    OWNER,
    ADMIN,
    MEMBER,
    GUEST,
    ;

    fun canManage(): Boolean = this == OWNER || this == ADMIN

    fun canInvite(): Boolean = this == OWNER || this == ADMIN

    fun canDelete(): Boolean = this == OWNER
}
