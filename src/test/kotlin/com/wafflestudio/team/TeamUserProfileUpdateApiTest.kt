package com.wafflestudio.spring2026.team

import com.wafflestudio.spring2026.support.ApiIntegrationTest
import kotlin.test.Test
import kotlin.test.assertEquals

class TeamUserProfileUpdateApiTest : ApiIntegrationTest() {
    @Test
    fun `가입 승인 전 사용자도 자기 정보를 수정할 수 있다`() {
        val rookie = pendingRookie()

        patchAs(rookie.token, "/users/me", mapOf("name" to "대기중이름")).andExpect {
            status { isOk() }
            jsonPath("$.name") { value("대기중이름") }
            jsonPath("$.status") { value("PENDING") }
        }
    }

    @Test
    fun `빈 요청은 아무것도 바꾸지 않고 현재 정보를 응답한다`() {
        val rookie = approvedRookie()
        val before = me(rookie.token)

        patchAs(rookie.token, "/users/me", emptyMap<String, Any>()).andExpect {
            status { isOk() }
            jsonPath("$.name") { value(before.path("name").asString()) }
            jsonPath("$.githubUsername") { value(before.path("githubUsername").asString()) }
        }
    }

    @Test
    fun `null 이나 255자를 넘는 값은 400이고 수정하지 않는다`() {
        val rookie = approvedRookie()
        val before = me(rookie.token)

        patchAs(rookie.token, "/users/me", mapOf("name" to null)).andExpect { status { isBadRequest() } }
        patchAs(rookie.token, "/users/me", mapOf("githubUsername" to null)).andExpect { status { isBadRequest() } }
        patchAs(rookie.token, "/users/me", mapOf("name" to "가".repeat(256))).andExpect { status { isBadRequest() } }

        val after = me(rookie.token)
        assertEquals(before.path("name").asString(), after.path("name").asString())
        assertEquals(before.path("githubUsername").asString(), after.path("githubUsername").asString())
    }

    @Test
    fun `로그인하지 않으면 401이다`() {
        patchAs(null, "/users/me", mapOf("name" to "익명")).andExpect { status { isUnauthorized() } }
    }

    private fun me(token: String) = responseJson(getAs(token, "/users/me").andExpect { status { isOk() } })
}
