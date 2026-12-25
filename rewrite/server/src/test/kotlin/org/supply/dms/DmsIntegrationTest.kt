package org.supply.dms

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.exception.DataAccessException
import org.jooq.impl.DSL
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.multipart
import org.springframework.test.web.servlet.post
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.security.SubjectPrincipal
import java.nio.charset.StandardCharsets
import java.util.UUID

/**
 * Интеграционный тест вертикального среза DMS (F004–F005, F129–F139, F158–F159)
 * на изолированной БД supply_rewrite_test с полным откатом транзакции.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = ["supply.dms.storage-dir=\${java.io.tmpdir}/supply-rewrite-dms-test"])
class DmsIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var dsl: DSLContext

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    private fun seedUser(suffix: String): Long =
        dsl.insertInto(DSL.table(DSL.name("iam", "users")))
            .set(DSL.field(DSL.name("login"), String::class.java), "dms_${suffix}_${UUID.randomUUID().toString().take(8)}")
            .set(DSL.field(DSL.name("password_hash"), String::class.java), "synthetic-hash-not-for-login")
            .set(DSL.field(DSL.name("full_name"), String::class.java), "Тестовый пользователь $suffix")
            .set(DSL.field(DSL.name("active"), Boolean::class.javaObjectType), true)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun seedProject(ownerId: Long): Long =
        dsl.insertInto(DSL.table(DSL.name("planning", "projects")))
            .set(DSL.field(DSL.name("number"), String::class.java), "PRJ-DMS-${UUID.randomUUID().toString().take(6)}")
            .set(DSL.field(DSL.name("name"), String::class.java), "Проект для связи DMS")
            .set(DSL.field(DSL.name("owner_id"), Long::class.javaObjectType), ownerId)
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), ownerId)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun seedNomenclature(userId: Long): Long =
        dsl.insertInto(DSL.table(DSL.name("catalog", "nomenclature")))
            .set(DSL.field(DSL.name("code"), String::class.java), "DMS-NOM-${UUID.randomUUID().toString().take(6)}")
            .set(DSL.field(DSL.name("name"), String::class.java), "Корпус прибора")
            .set(DSL.field(DSL.name("type"), String::class.java), "ASSEMBLY")
            .set(DSL.field(DSL.name("unit"), String::class.java), "шт")
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), userId)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun auth(userId: Long, permissions: Set<String>): UsernamePasswordAuthenticationToken {
        val principal = SubjectPrincipal(
            userId = userId,
            login = "dms_user_$userId",
            fullName = "DMS User $userId",
            email = null,
            departmentId = null,
            active = true,
            version = 0L,
            roleIds = emptySet(),
            permissions = permissions,
            sessionId = UUID.randomUUID(),
            csrfToken = "csrf-dms-it"
        )
        return UsernamePasswordAuthenticationToken(
            principal,
            null,
            permissions.map { SimpleGrantedAuthority("PERM_$it") }
        )
    }

    @Test
    fun `full document lifecycle versions files links downloads and templates work`() {
        val ownerId = seedUser("owner")
        val otherId = seedUser("other")
        val projectId = seedProject(ownerId)
        val nomId = seedNomenclature(ownerId)

        val ownerAuth = auth(
            ownerId,
            setOf("documents:manage", "documents:approve", "documents:activate", "documents:download", "wms:manage")
        )
        val viewerAuth = auth(otherId, emptySet())
        val readerAllAuth = auth(otherId, setOf("documents:read_any", "documents:download"))

        // F129: Unauthenticated request is rejected
        mockMvc.post("/api/v1/documents") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("name" to "Без входа", "docType" to "OTHER"))
        }.andExpect { status { isUnauthorized() } }

        // F129: Create with Idempotency-Key + replay + conflict
        val idemKey = UUID.randomUUID().toString()
        val createBody = mapOf(
            "name" to "ТЗ на изделие А",
            "docType" to "TECHNICAL_SPECIFICATION",
            "description" to "Исходное ТЗ",
            "confidentiality" to "INTERNAL",
            "retentionUntil" to "2030-12-31"
        )
        val createRes1 = mockMvc.post("/api/v1/documents") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            header("Idempotency-Key", idemKey)
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(createBody)
        }.andExpect {
            status { isCreated() }
            jsonPath("$.success") { value(true) }
            jsonPath("$.data.status") { value("DRAFT") }
            jsonPath("$.data.name") { value("ТЗ на изделие А") }
            jsonPath("$.data.version") { value("0") }
        }.andReturn()

        val docJson = objectMapper.readTree(createRes1.response.contentAsString).path("data")
        val docId = docJson.path("id").asText()
        val docNumber = docJson.path("number").asText()
        assertTrue(docNumber.startsWith("D-"))

        // Same key + same body -> replay returns exact same doc ID
        val replayRes = mockMvc.post("/api/v1/documents") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            header("Idempotency-Key", idemKey)
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(createBody)
        }.andExpect { status { isCreated() } }.andReturn()
        assertEquals(docId, objectMapper.readTree(replayRes.response.contentAsString).path("data").path("id").asText())

        // Same key + different body -> 409 IDEMPOTENCY_CONFLICT
        mockMvc.post("/api/v1/documents") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            header("Idempotency-Key", idemKey)
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(createBody + ("name" to "Другое имя"))
        }.andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("IDEMPOTENCY_CONFLICT") }
        }

        // Create a SECRET document to verify visibility rules
        val secretRes = mockMvc.post("/api/v1/documents") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("name" to "Секретный протокол", "docType" to "TEST_PROTOCOL", "confidentiality" to "SECRET")
            )
        }.andExpect { status { isCreated() } }.andReturn()
        val secretId = objectMapper.readTree(secretRes.response.contentAsString).path("data").path("id").asText()

        // F131: SECRET document returns 404 to unauthorized user, 200 to read_any
        mockMvc.get("/api/v1/documents/$secretId") {
            with(authentication(viewerAuth))
        }.andExpect { status { isNotFound() } }

        mockMvc.get("/api/v1/documents/$secretId") {
            with(authentication(readerAllAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.id") { value(secretId) }
        }

        // F130: List + cursor pagination (limit=1 returns nextCursor, secret hidden from viewer)
        val page1Res = mockMvc.get("/api/v1/documents?limit=1&sort=-id") {
            with(authentication(ownerAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.items.length()") { value(1) }
        }.andReturn()
        val page1Data = objectMapper.readTree(page1Res.response.contentAsString).path("data")
        val nextCursor = page1Data.path("nextCursor").asText()
        assertTrue(nextCursor.isNotBlank())

        mockMvc.get("/api/v1/documents?limit=1&sort=-id&cursor=$nextCursor") {
            with(authentication(ownerAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.items.length()") { value(1) }
        }

        // F132: Update document + stale version conflict
        val updRes = mockMvc.post("/api/v1/documents/$docId/update") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to "0", "name" to "ТЗ на изделие А (ред. 2)"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.version") { value("1") }
            jsonPath("$.data.name") { value("ТЗ на изделие А (ред. 2)") }
        }.andReturn()
        assertNotNull(updRes)

        mockMvc.post("/api/v1/documents/$docId/update") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to "0", "name" to "Устаревшее обновление"))
        }.andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("VERSION_CONFLICT") }
        }

        // F133: Upload v1 (no changeReason required)
        val v1Bytes = "Содержимое первой версии PDF".toByteArray(StandardCharsets.UTF_8)
        val v1File = MockMultipartFile("file", "tz_v1.pdf", "application/pdf", v1Bytes)
        val v1Res = mockMvc.multipart("/api/v1/documents/$docId/versions") {
            file(v1File)
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
        }.andExpect {
            status { isCreated() }
            jsonPath("$.data.versionNumber") { value(1) }
            jsonPath("$.data.status") { value("DRAFT") }
        }.andReturn()
        val v1Id = objectMapper.readTree(v1Res.response.contentAsString).path("data").path("id").asText()

        // F133: Upload executable -> 415
        val badFile = MockMultipartFile("file", "virus.exe", "application/octet-stream", "MZ".toByteArray())
        mockMvc.multipart("/api/v1/documents/$docId/versions") {
            file(badFile)
            param("changeReason", "Плохой файл")
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
        }.andExpect { status { isUnsupportedMediaType() } }

        // F133: Upload v2 without changeReason -> 400
        val v2Bytes = "Содержимое второй версии PDF".toByteArray(StandardCharsets.UTF_8)
        val v2FileNoReason = MockMultipartFile("file", "tz_v2.pdf", "application/pdf", v2Bytes)
        mockMvc.multipart("/api/v1/documents/$docId/versions") {
            file(v2FileNoReason)
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
        }.andExpect { status { isBadRequest() } }

        // F133: Upload v2 with changeReason -> 201
        val v2File = MockMultipartFile("file", "tz_v2.pdf", "application/pdf", v2Bytes)
        val v2Res = mockMvc.multipart("/api/v1/documents/$docId/versions") {
            file(v2File)
            param("changeReason", "Уточнены допуски")
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
        }.andExpect {
            status { isCreated() }
            jsonPath("$.data.versionNumber") { value(2) }
            jsonPath("$.data.status") { value("DRAFT") }
        }.andReturn()
        val v2Id = objectMapper.readTree(v2Res.response.contentAsString).path("data").path("id").asText()

        // F133: Upload v3 to test cancel
        val v3File = MockMultipartFile("file", "tz_v3.pdf", "application/pdf", "черновик".toByteArray())
        val v3Res = mockMvc.multipart("/api/v1/documents/$docId/versions") {
            file(v3File)
            param("changeReason", "Тест отмены")
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
        }.andExpect { status { isCreated() } }.andReturn()
        val v3Id = objectMapper.readTree(v3Res.response.contentAsString).path("data").path("id").asText()

        // F134: Approve without permission -> 403
        mockMvc.post("/api/v1/documents/$docId/versions/$v1Id/approve") {
            with(authentication(viewerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to "0"))
        }.andExpect { status { isForbidden() } }

        // F134: Approve v1 & v2
        mockMvc.post("/api/v1/documents/$docId/versions/$v1Id/approve") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to "0", "reason" to "Согласовано"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("APPROVED") }
        }

        mockMvc.post("/api/v1/documents/$docId/versions/$v2Id/approve") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to "0", "reason" to "Согласовано v2"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("APPROVED") }
        }

        // F135: Activate v1 then v2 -> v1 becomes REPLACED, v2 ACTIVE, doc.currentVersionId = v2
        mockMvc.post("/api/v1/documents/$docId/versions/$v1Id/activate") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to "1", "reason" to "Ввод в действие v1"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("ACTIVE") }
        }

        mockMvc.post("/api/v1/documents/$docId/versions/$v2Id/activate") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to "1", "reason" to "Ввод в действие v2"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("ACTIVE") }
        }

        mockMvc.get("/api/v1/documents/$docId") {
            with(authentication(ownerAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("ACTIVE") }
            jsonPath("$.data.currentVersionId") { value(v2Id) }
            jsonPath("$.data.versions[0].status") { value("REPLACED") }
            jsonPath("$.data.versions[1].status") { value("ACTIVE") }
        }

        // F136: Cancel v3 DRAFT -> CANCELLED; cancel v2 ACTIVE -> 409
        mockMvc.post("/api/v1/documents/$docId/versions/$v3Id/cancel") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to "0", "reason" to "Ошибочная загрузка"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("CANCELLED") }
        }

        mockMvc.post("/api/v1/documents/$docId/versions/$v2Id/cancel") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to "2"))
        }.andExpect { status { isConflict() } }

        // F137: Add links (PROJECT & NOMENCLATURE) + duplicate link 409
        val projLinkRes = mockMvc.post("/api/v1/documents/$docId/links") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("linkType" to "PROJECT", "targetId" to projectId.toString()))
        }.andExpect {
            status { isCreated() }
            jsonPath("$.data.linkType") { value("PROJECT") }
            jsonPath("$.data.targetId") { value(projectId.toString()) }
        }.andReturn()
        val linkId = objectMapper.readTree(projLinkRes.response.contentAsString).path("data").path("id").asText()

        mockMvc.post("/api/v1/documents/$docId/links") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("linkType" to "PROJECT", "targetId" to projectId.toString()))
        }.andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("LINK_ALREADY_EXISTS") }
        }

        mockMvc.post("/api/v1/documents/$docId/links") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("linkType" to "NOMENCLATURE", "targetId" to nomId.toString()))
        }.andExpect { status { isCreated() } }

        // F138: Remove link without deleting document or file
        mockMvc.delete("/api/v1/documents/$docId/links/$linkId") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
        }.andExpect { status { isOk() } }

        // F139: Download v1 (replaced) & v2 (active) with permission checks + audit log
        mockMvc.get("/api/v1/document-versions/$v2Id/download") {
            with(authentication(viewerAuth))
        }.andExpect { status { isForbidden() } }

        val dlRes = mockMvc.get("/api/v1/document-versions/$v2Id/download") {
            with(authentication(ownerAuth))
        }.andExpect {
            status { isOk() }
            header { exists(HttpHeaders.CONTENT_DISPOSITION) }
            header { string("X-Content-Type-Options", "nosniff") }
        }.andReturn()
        assertArrayEquals(v2Bytes, dlRes.response.contentAsByteArray)

        mockMvc.get("/api/v1/documents/$docId/downloads") {
            with(authentication(ownerAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.length()") { value(1) }
        }

        // Version history check
        mockMvc.get("/api/v1/documents/$docId/versions/$v2Id/history") {
            with(authentication(ownerAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.length()") { value(3) }
        }

        // F004 / F005 / F158 / F159: Templates
        val tplCode = "TPL_${UUID.randomUUID().toString().take(6).uppercase()}"
        mockMvc.post("/api/v1/document-templates") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "code" to tplCode,
                    "name" to "Шаблон ТЗ",
                    "docType" to "TECHNICAL_SPECIFICATION",
                    "confidentiality" to "INTERNAL"
                )
            )
        }.andExpect {
            status { isCreated() }
            jsonPath("$.data.code") { value(tplCode) }
        }

        mockMvc.post("/api/v1/documents/templates") {
            with(authentication(ownerAuth))
            header("X-CSRF-Token", "csrf-dms-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("code" to tplCode, "name" to "Дубль", "docType" to "OTHER")
            )
        }.andExpect { status { isConflict() } }

        mockMvc.get("/api/v1/document-templates") {
            with(authentication(ownerAuth))
        }.andExpect { status { isOk() } }

        mockMvc.get("/api/v1/documents/templates") {
            with(authentication(ownerAuth))
        }.andExpect { status { isOk() } }

        // DB immutability triggers
        assertThrows(DataAccessException::class.java) {
            dsl.execute("DELETE FROM dms.document_version_history WHERE version_id = ?", v2Id.toLong())
        }
        assertThrows(DataAccessException::class.java) {
            dsl.execute("DELETE FROM dms.document_download_log WHERE version_id = ?", v2Id.toLong())
        }
        assertThrows(DataAccessException::class.java) {
            dsl.execute("UPDATE dms.document_versions SET file_name = 'hacked.pdf' WHERE id = ?", v2Id.toLong())
        }
    }
}
