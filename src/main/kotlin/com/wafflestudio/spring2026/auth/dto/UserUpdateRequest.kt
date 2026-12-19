package com.wafflestudio.spring2026.auth.dto

import org.openapitools.jackson.nullable.JsonNullable
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

/**
 * 내 정보 수정 요청. 보낸 항목만 바꾸므로 "안 보냄"과 "보냄"을 JsonNullable 로 구분한다.
 * 이메일·역할·가입 상태 같은 다른 필드는 받지 않는다. 요청에 섞여 와도 무시된다.
 */
data class UserUpdateRequest(
    val name: JsonNullable<
        @NotNull(message = "비어있을 수 없습니다.")
        @NotBlank(message = "비어있을 수 없습니다.")
        @Size(max = 255, message = "255자를 넘을 수 없습니다.")
        String
    > = JsonNullable.undefined(),

    val githubUsername: JsonNullable<
        @NotNull(message = "비어있을 수 없습니다.")
        @NotBlank(message = "비어있을 수 없습니다.")
        @Size(max = 255, message = "255자를 넘을 수 없습니다.")
        String
    > = JsonNullable.undefined(),
)
