package com.wafflestudio.spring2026.auth.dto

import com.wafflestudio.spring2026.auth.model.UserStatus
import jakarta.validation.constraints.AssertTrue

data class UserApprovalRequest(
    val status: UserStatus
) {
    @get:AssertTrue(message = "가입 심사의 status는 APPROVED 또는 REJECTED여야 합니다.")
    val isStatus: Boolean
        get() = status == UserStatus.APPROVED || status == UserStatus.REJECTED
}
