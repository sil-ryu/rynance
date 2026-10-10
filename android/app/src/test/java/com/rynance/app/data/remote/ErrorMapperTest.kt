package com.rynance.app.data.remote

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ErrorMapperTest {
    private val mapper = ErrorMapper(Json { ignoreUnknownKeys = true })

    @Test
    fun `reads the error envelope`() {
        val e = mapper.fromHttp(
            422,
            """{"error":{"code":"RULE_VIOLATION","message":"Trip needs 7 days notice"}}""",
        )
        assertEquals(ApiErrorCode.RULE_VIOLATION, e.code)
        assertEquals("Trip needs 7 days notice", e.message)
        assertEquals(422, e.httpStatus)
        assertTrue(e.isRuleViolation)
    }

    @Test
    fun `falls back to status code and default message`() {
        val html = mapper.fromHttp(500, "<html>oops</html>")
        assertEquals(ApiErrorCode.INTERNAL, html.code)
        assertEquals(ErrorMapper.defaultMessage(ApiErrorCode.INTERNAL), html.message)

        assertEquals(ApiErrorCode.NOT_FOUND, mapper.fromHttp(404, null).code)

        val unknownCode = mapper.fromHttp(409, """{"error":{"code":"WEIRD","message":""}}""")
        assertEquals(ApiErrorCode.CONFLICT, unknownCode.code)
        assertEquals(ErrorMapper.defaultMessage(ApiErrorCode.CONFLICT), unknownCode.message)
    }

    @Test
    fun `maps network failures`() {
        assertEquals(ApiErrorCode.NETWORK, mapper.map(UnknownHostException("x")).code)
        val timeout = mapper.map(SocketTimeoutException())
        assertEquals(ApiErrorCode.NETWORK, timeout.code)
        assertTrue(timeout.message.contains("too long"))
    }
}
