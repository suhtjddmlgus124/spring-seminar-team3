package com.wafflestudio.spring2026.auth

import com.wafflestudio.spring2026.support.ApiIntegrationTest
import org.springframework.http.HttpHeaders
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.options
import kotlin.test.Test
import kotlin.test.assertEquals

private const val FRONTEND = "https://waggle-team3.wafflestudio.com"
private const val SECOND_ORIGIN = "https://second.example"

@TestPropertySource(properties = ["waggle.cors.allowed-origins=$FRONTEND, $SECOND_ORIGIN"])
class CorsApiTest : ApiIntegrationTest() {
    private fun preflight(
        origin: String = FRONTEND,
        method: String = "PATCH",
        headers: String = "Authorization, Content-Type",
    ) = mockMvc.options("/users/1/approval") {
        header(HttpHeaders.ORIGIN, origin)
        header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
        header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, headers)
    }

    @Test
    fun `허용된 출처의 사전 요청은 토큰 없이 허용 메서드와 헤더를 받는다`() {
        val response = preflight().andExpect {
            status { isOk() }
            header { string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND) }
        }.andReturn().response

        fun headerValues(name: String) = response.getHeader(name).orEmpty().split(',').map(String::trim).toSet()
        assertEquals(
            setOf("GET", "POST", "PATCH", "DELETE", "OPTIONS"),
            headerValues(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS),
        )
        assertEquals(
            setOf("Authorization", "Content-Type"),
            headerValues(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS),
        )
    }

    @Test
    fun `등록하지 않은 출처나 메서드 또는 헤더의 사전 요청은 거절한다`() {
        listOf(
            preflight(origin = "https://other.example"),
            preflight(method = "PUT"),
            preflight(headers = "X-Other"),
        ).forEach { result ->
            result.andExpect {
                status { isForbidden() }
                header { doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN) }
            }
        }
    }

    @Test
    fun `허용된 출처도 실제 내 정보 조회에는 유효한 토큰이 필요하다`() {
        mockMvc.get("/users/me") {
            header(HttpHeaders.ORIGIN, SECOND_ORIGIN)
        }.andExpect {
            status { isUnauthorized() }
            header { string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, SECOND_ORIGIN) }
        }

        val token = adminToken()
        mockMvc.get("/users/me") {
            header(HttpHeaders.ORIGIN, FRONTEND)
            bearer(token)
        }.andExpect {
            status { isOk() }
            header { string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND) }
        }
    }
}
