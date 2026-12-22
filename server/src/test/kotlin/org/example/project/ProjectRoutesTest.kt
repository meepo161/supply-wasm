package org.example.project

import com.typesafe.config.ConfigFactory
import io.ktor.client.plugins.cookies.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.config.*
import io.ktor.server.testing.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import org.example.project.dto.*
import org.jooq.DSLContext
import org.koin.ktor.ext.getKoin
import org.junit.AfterClass
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ProjectRoutesTest {

    @Before
    fun reset() {
        TestDatabase.reset()
    }

    @Test
    fun `analytics CSV protects project names and requires global read`() = testApp {
        val admin = jsonClient()
        val owner = createUserWithRole(admin, "owner", "password", "Owner User",
            listOf(CreatePermissionRequest("projects", "create")))
        val client = loginClient("owner", "password")
        val created = client.post("/api/projects") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateProjectRequest(
                name = "=1+1, \"проект\"", projectType = ProjectType.ORDER_DEVELOPMENT,
                ownerId = owner.id, priority = ProjectPriority.HIGH,
                plannedStartAt = "2026-01-01T00:00:00Z", plannedEndAt = "2026-12-31T00:00:00Z"
            )))
        }
        assertEquals(HttpStatusCode.Created, created.status, created.bodyAsText())
        val url = "/api/analytics/export/projects.csv"
        assertEquals(HttpStatusCode.Forbidden, client.get(url).status)
        val export = admin.get(url)
        assertEquals(HttpStatusCode.OK, export.status)
        assertTrue(export.contentType()?.match(ContentType.Text.CSV) == true)
        assertTrue(export.bodyAsText().contains("\"'=1+1, \"\"проект\"\"\""))
        assertEquals(HttpStatusCode.BadRequest, admin.get("/api/analytics/export/unknown.csv").status)
    }

    @Test
    fun `create project draft and open it`() = testApp {
        val admin = jsonClient()
        val opener = createUserWithRole(
            admin,
            "opener",
            "password",
            "Opener User",
            listOf(CreatePermissionRequest("projects", "create"), CreatePermissionRequest("projects", "open"))
        )
        val openerClient = loginClient("opener", "password")

        val createRequest = CreateProjectRequest(
            name = "New Project",
            projectType = ProjectType.ORDER_DEVELOPMENT,
            ownerId = opener.id,
            priority = ProjectPriority.HIGH,
            plannedStartAt = "2026-01-01T00:00:00Z",
            plannedEndAt = "2026-12-31T00:00:00Z"
        )
        val createResponse = openerClient.post("/api/projects") {
            contentType(ContentType.Application.Json)
            setBody(stringify(createRequest))
        }
        assertEquals(HttpStatusCode.Created, createResponse.status)
        val created = createResponse.bodyAs<ApiResponse<ProjectDto>>().data!!
        assertTrue(created.number.startsWith("P-"))
        assertEquals(ProjectStatus.DRAFT, created.status)
        assertEquals(0, created.version)
        assertEquals(opener.id, created.createdBy)
        assertEquals(1, created.members.size)

        val openResponse = openerClient.post("/api/projects/${created.id}/open") {
            contentType(ContentType.Application.Json)
            setBody(stringify(OpenProjectRequest("Contract signed", created.version)))
        }
        assertEquals(HttpStatusCode.OK, openResponse.status)
        val opened = openResponse.bodyAs<ApiResponse<ProjectDto>>().data!!
        assertEquals(ProjectStatus.PLANNED, opened.status)
        assertEquals("Contract signed", opened.openingReason)
        assertEquals(opener.id, opened.openedBy)
        assertNotNull(opened.openedAt)
        assertNotEquals(created.version, opened.version)
    }


    @Test
    fun `opening requires valid dates and saves them with the status change`() = testApp {
        val admin = jsonClient()
        val opener = createUserWithRole(
            admin,
            "opener",
            "password",
            "Opener User",
            listOf(CreatePermissionRequest("projects", "create"), CreatePermissionRequest("projects", "open"))
        )
        val openerClient = loginClient("opener", "password")

        val createRequest = CreateProjectRequest(
            name = "Incomplete Project",
            projectType = ProjectType.INTERNAL,
            ownerId = opener.id
        )
        val createResponse = openerClient.post("/api/projects") {
            contentType(ContentType.Application.Json)
            setBody(stringify(createRequest))
        }
        assertEquals(HttpStatusCode.Created, createResponse.status)
        val created = createResponse.bodyAs<ApiResponse<ProjectDto>>().data!!

        val openResponse = openerClient.post("/api/projects/${created.id}/open") {
            contentType(ContentType.Application.Json)
            setBody(stringify(OpenProjectRequest("Reason", created.version)))
        }
        assertEquals(HttpStatusCode.BadRequest, openResponse.status)

        val start = "2026-01-02T00:00:00Z"
        val end = "2026-01-31T00:00:00Z"
        suspend fun openWithDates(from: String, to: String?) = openerClient.post("/api/projects/${created.id}/open") {
            contentType(ContentType.Application.Json)
            setBody(stringify(OpenProjectRequest("Reason", created.version, from, to)))
        }
        assertEquals(HttpStatusCode.BadRequest, openWithDates(start, null).status)
        assertEquals(HttpStatusCode.BadRequest, openWithDates("invalid", end).status)
        assertEquals(HttpStatusCode.BadRequest, openWithDates(end, start).status)
        val opened = openWithDates(start, end).bodyAs<ApiResponse<ProjectDto>>().data!!
        assertEquals(ProjectStatus.PLANNED, opened.status)
        assertEquals(java.time.Instant.parse(start), java.time.OffsetDateTime.parse(opened.plannedStartAt).toInstant())
        assertEquals(java.time.Instant.parse(end), java.time.OffsetDateTime.parse(opened.plannedEndAt).toInstant())
    }

    @Test
    fun `non member cannot see project`() = testApp {
        val admin = jsonClient()
        val opener = createUserWithRole(
            admin,
            "opener",
            "password",
            "Opener User",
            listOf(CreatePermissionRequest("projects", "create"))
        )
        createUserWithRole(
            admin,
            "stranger",
            "password",
            "Stranger User",
            emptyList()
        )
        val openerClient = loginClient("opener", "password")
        val strangerClient = loginClient("stranger", "password")

        val project = createProject(openerClient, opener.id)

        val response = strangerClient.get("/api/projects/${project.id}")
        assertEquals(HttpStatusCode.Forbidden, response.status)
    }

    @Test
    fun `adding member grants read access`() = testApp {
        val admin = jsonClient()
        val opener = createUserWithRole(
            admin,
            "opener",
            "password",
            "Opener User",
            listOf(CreatePermissionRequest("projects", "create"))
        )
        val member = createUserWithRole(
            admin,
            "member",
            "password",
            "Member User",
            emptyList()
        )
        val openerClient = loginClient("opener", "password")
        val memberClient = loginClient("member", "password")

        val project = createProject(openerClient, opener.id)

        val beforeAdd = memberClient.get("/api/projects/${project.id}")
        assertEquals(HttpStatusCode.Forbidden, beforeAdd.status)

        repeat(2) {
            val addResponse = openerClient.post("/api/projects/${project.id}/members") {
                contentType(ContentType.Application.Json)
                setBody(stringify(AddProjectMemberRequest(member.id)))
            }
            assertEquals(HttpStatusCode.OK, addResponse.status)
        }
        val history = openerClient.get("/api/projects/${project.id}/history")
            .bodyAs<ApiResponse<List<ProjectHistoryEntryDto>>>().data!!
        assertEquals(1, history.count { it.action == "ADD_MEMBER" })

        val afterAdd = memberClient.get("/api/projects/${project.id}")
        assertEquals(HttpStatusCode.OK, afterAdd.status)
    }

    @Test
    fun `removing member revokes read access`() = testApp {
        val admin = jsonClient()
        val opener = createUserWithRole(
            admin,
            "opener",
            "password",
            "Opener User",
            listOf(CreatePermissionRequest("projects", "create"))
        )
        val member = createUserWithRole(
            admin,
            "member",
            "password",
            "Member User",
            emptyList()
        )
        val openerClient = loginClient("opener", "password")
        val memberClient = loginClient("member", "password")

        val project = createProject(openerClient, opener.id)
        openerClient.post("/api/projects/${project.id}/members") {
            contentType(ContentType.Application.Json)
            setBody(stringify(AddProjectMemberRequest(member.id)))
        }

        val asMember = memberClient.get("/api/projects/${project.id}")
        assertEquals(HttpStatusCode.OK, asMember.status)

        val removeResponse = openerClient.delete("/api/projects/${project.id}/members/${member.id}")
        assertEquals(HttpStatusCode.OK, removeResponse.status)

        val afterRemove = memberClient.get("/api/projects/${project.id}")
        assertEquals(HttpStatusCode.Forbidden, afterRemove.status)
    }

    @Test
    fun `regular member cannot open project`() = testApp {
        val admin = jsonClient()
        val opener = createUserWithRole(
            admin,
            "opener",
            "password",
            "Opener User",
            listOf(CreatePermissionRequest("projects", "create"))
        )
        val member = createUserWithRole(
            admin,
            "member",
            "password",
            "Member User",
            emptyList()
        )
        val openerClient = loginClient("opener", "password")
        val memberClient = loginClient("member", "password")

        val project = createProject(
            openerClient,
            opener.id,
            plannedStartAt = "2026-01-01T00:00:00Z",
            plannedEndAt = "2026-12-31T00:00:00Z"
        )
        openerClient.post("/api/projects/${project.id}/members") {
            contentType(ContentType.Application.Json)
            setBody(stringify(AddProjectMemberRequest(member.id)))
        }

        val openResponse = memberClient.post("/api/projects/${project.id}/open") {
            contentType(ContentType.Application.Json)
            setBody(stringify(OpenProjectRequest("Reason", project.version)))
        }
        assertEquals(HttpStatusCode.Forbidden, openResponse.status)
    }

    @Test
    fun `close checks version writes audit and forbids new project tasks`() = testApp {
        val admin = jsonClient()
        val closer = createUserWithRole(
            admin,
            "closer",
            "password",
            "Closer User",
            listOf(
                CreatePermissionRequest("projects", "create"),
                CreatePermissionRequest("projects", "open"),
                CreatePermissionRequest("projects", "close"),
                CreatePermissionRequest("tasks", "create")
            )
        )
        val client = loginClient("closer", "password")
        val project = createProject(
            client,
            closer.id,
            plannedStartAt = "2026-01-01T00:00:00Z",
            plannedEndAt = "2026-12-31T00:00:00Z"
        )
        val openedResponse = client.post("/api/projects/${project.id}/open") {
            contentType(ContentType.Application.Json)
            setBody(stringify(OpenProjectRequest("Ready to execute", project.version)))
        }
        assertEquals(HttpStatusCode.OK, openedResponse.status, openedResponse.bodyAsText())
        val opened = openedResponse.bodyAs<ApiResponse<ProjectDto>>().data!!

        val stale = client.post("/api/projects/${project.id}/close") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CloseProjectRequest(version = -1, reason = "Stale version")))
        }
        assertEquals(HttpStatusCode.Conflict, stale.status)

        val closedResponse = client.post("/api/projects/${project.id}/close") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CloseProjectRequest(version = opened.version, reason = "Work completed")))
        }
        assertEquals(HttpStatusCode.OK, closedResponse.status, closedResponse.bodyAsText())
        val closed = closedResponse.bodyAs<ApiResponse<ProjectDto>>().data!!
        assertEquals(ProjectStatus.CLOSED, closed.status)
        assertNotEquals(opened.version, closed.version)
        val audit = application.getKoin().get<DSLContext>().fetchOne(
            "SELECT id FROM audit_log WHERE action = 'CLOSE' AND entity_type = 'PROJECT' AND entity_id = ?",
            project.id
        )
        assertNotNull(audit)

        val newTask = client.post("/api/tasks") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateTaskRequest(
                title = "Work after close",
                area = TaskArea.PROJECT,
                type = TaskWorkType.GENERAL,
                projectId = project.id,
                assigneeId = closer.id
            )))
        }
        assertEquals(HttpStatusCode.Conflict, newTask.status, newTask.bodyAsText())
    }

    @Test
    fun `project with unfinished task cannot be closed`() = testApp {
        val admin = jsonClient()
        val closer = createUserWithRole(
            admin,
            "closer",
            "password",
            "Closer User",
            listOf(
                CreatePermissionRequest("projects", "create"),
                CreatePermissionRequest("projects", "open"),
                CreatePermissionRequest("projects", "close")
            )
        )
        val client = loginClient("closer", "password")
        val project = createProject(
            client,
            closer.id,
            plannedStartAt = "2026-01-01T00:00:00Z",
            plannedEndAt = "2026-12-31T00:00:00Z"
        )
        client.post("/api/projects/${project.id}/open") {
            contentType(ContentType.Application.Json)
            setBody(stringify(OpenProjectRequest("Ready to execute", project.version)))
        }
        application.getKoin().get<DSLContext>().execute(
            """
            INSERT INTO tasks (number, area, status, type, title, initiator_id, project_id, created_by)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            "T-CLOSE-1", "PROJECT", "IN_PROGRESS", "GENERAL", "Unfinished task", closer.id, project.id, closer.id
        )

        val response = client.post("/api/projects/${project.id}/close") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CloseProjectRequest(version = 1)))
        }
        assertEquals(HttpStatusCode.Conflict, response.status, response.bodyAsText())
        assertTrue(response.bodyAsText().contains("TASK"))
        val reread = client.get("/api/projects/${project.id}")
            .bodyAs<ApiResponse<ProjectDto>>().data!!
        assertEquals(ProjectStatus.PLANNED, reread.status)
    }

    @Test
    fun `project with unfinished production order cannot be closed`() = testApp {
        val admin = jsonClient()
        val closer = createUserWithRole(
            admin, "production-closer", "password", "Production Closer",
            listOf(
                CreatePermissionRequest("projects", "create"),
                CreatePermissionRequest("projects", "open"),
                CreatePermissionRequest("projects", "close")
            )
        )
        val client = loginClient("production-closer", "password")
        val project = createProject(
            client, closer.id,
            plannedStartAt = "2026-01-01T00:00:00Z",
            plannedEndAt = "2026-12-31T00:00:00Z"
        )
        val openResponse = client.post("/api/projects/${project.id}/open") {
            contentType(ContentType.Application.Json)
            setBody(stringify(OpenProjectRequest("Ready to execute", project.version)))
        }
        val opened = openResponse.bodyAs<ApiResponse<ProjectDto>>().data!!

        val dsl = application.getKoin().get<DSLContext>()
        val modelId = dsl.fetchOne(
            """INSERT INTO product_models (code, name, development_status, created_by)
               VALUES (?, 'Closing test model', 'DEVELOPMENT', ?) RETURNING id""",
            "CLOSE-MODEL-${project.id}", closer.id
        )!!.get("id", Long::class.java)
        val revisionId = dsl.fetchOne(
            """INSERT INTO product_revisions (product_model_id, revision_number, status, approved_by, approved_at, created_by)
               VALUES (?, '1', 'APPROVED', ?, NOW(), ?) RETURNING id""",
            modelId, closer.id, closer.id
        )!!.get("id", Long::class.java)
        dsl.execute(
            """INSERT INTO production_orders
               (number, project_id, product_model_id, bom_revision_id, status, planned_quantity, responsible_id, created_by)
               VALUES (?, ?, ?, ?, 'IN_PROGRESS', 1, ?, ?)""",
            "PROD-CLOSE-${project.id}", project.id, modelId, revisionId, closer.id, closer.id
        )

        val response = client.post("/api/projects/${project.id}/close") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CloseProjectRequest(version = opened.version)))
        }
        assertEquals(HttpStatusCode.Conflict, response.status, response.bodyAsText())
        assertTrue(response.bodyAsText().contains("PRODUCTION_ORDER"))
        val reread = client.get("/api/projects/${project.id}").bodyAs<ApiResponse<ProjectDto>>().data!!
        assertEquals(ProjectStatus.PLANNED, reread.status)
    }

    @Test
    fun `project with unfinished purchase order cannot be closed after demand is covered`() = testApp {
        val admin = jsonClient()
        val closer = createUserWithRole(
            admin, "purchase-closer", "password", "Purchase Closer",
            listOf(
                CreatePermissionRequest("projects", "create"),
                CreatePermissionRequest("projects", "open"),
                CreatePermissionRequest("projects", "close")
            )
        )
        val client = loginClient("purchase-closer", "password")
        val project = createProject(
            client, closer.id,
            plannedStartAt = "2026-01-01T00:00:00Z",
            plannedEndAt = "2026-12-31T00:00:00Z"
        )
        val opened = client.post("/api/projects/${project.id}/open") {
            contentType(ContentType.Application.Json)
            setBody(stringify(OpenProjectRequest("Ready to execute", project.version)))
        }.bodyAs<ApiResponse<ProjectDto>>().data!!

        val dsl = application.getKoin().get<DSLContext>()
        val demandId = dsl.fetchOne(
            """INSERT INTO demands (number, source_type, project_id, initiator_id, status, approved_by, approved_at, created_by)
               VALUES (?, 'PROJECT', ?, ?, 'COVERED', ?, NOW(), ?) RETURNING id""",
            "CLOSE-DEMAND-${project.id}", project.id, closer.id, closer.id, closer.id
        )!!.get("id", Long::class.java)
        val supplierId = dsl.fetchOne(
            """INSERT INTO suppliers (number, name, created_by)
               VALUES (?, 'Closing test supplier', ?) RETURNING id""",
            "CLOSE-SUPPLIER-${project.id}", closer.id
        )!!.get("id", Long::class.java)
        val offerId = dsl.fetchOne(
            """INSERT INTO supplier_offers (number, demand_id, supplier_id, valid_until, requested_by, created_by)
               VALUES (?, ?, ?, CURRENT_DATE + 30, ?, ?) RETURNING id""",
            "CLOSE-OFFER-${project.id}", demandId, supplierId, closer.id, closer.id
        )!!.get("id", Long::class.java)
        val orderId = dsl.fetchOne(
            """INSERT INTO purchase_orders (number, supplier_id, offer_id, status, responsible_id, approved_by, approved_at, created_by)
               VALUES (?, ?, ?, 'SENT', ?, ?, NOW(), ?) RETURNING id""",
            "CLOSE-ORDER-${project.id}", supplierId, offerId, closer.id, closer.id, closer.id
        )!!.get("id", Long::class.java)
        dsl.execute(
            """INSERT INTO purchase_order_demands (purchase_order_id, demand_id, created_by)
               VALUES (?, ?, ?)""",
            orderId, demandId, closer.id
        )

        val response = client.post("/api/projects/${project.id}/close") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CloseProjectRequest(version = opened.version)))
        }
        assertEquals(HttpStatusCode.Conflict, response.status, response.bodyAsText())
        assertTrue(response.bodyAsText().contains("PURCHASE_ORDER"))
        val reread = client.get("/api/projects/${project.id}").bodyAs<ApiResponse<ProjectDto>>().data!!
        assertEquals(ProjectStatus.PLANNED, reread.status)
    }

    @Test
    fun `contract schedule requires authentication and starts empty`() = testApp {
        val admin = jsonClient()
        assertEquals(HttpStatusCode.Unauthorized, admin.get("/api/project-schedules").status)
        createUserWithRole(admin, "planner", "password", "Planner",
            listOf(CreatePermissionRequest("projects", "create")))
        val response = admin.get("/api/project-schedules")
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        assertTrue(response.bodyAsText().contains("[]"))
    }

    @Test
    fun `contract milestones match the spreadsheet and protect reports and revisions`() = testApp {
        val admin = jsonClient()
        val owner = createUserWithRole(admin, "planner", "password", "Planner",
            listOf(CreatePermissionRequest("projects", "create")))
        val user = loginClient("planner", "password")
        val project = createProject(user, owner.id)
        val root = "/api/project-schedules/${project.id}"
        suspend fun submit(path: String, payload: String) = user.post(root + path) {
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        val payload = """{"number":"Д-104/26","leadId":${owner.id},"start":"2026-11-25","due":"2027-02-13"}"""
        val response = submit("", payload)
        assertEquals(HttpStatusCode.Created, response.status, response.bodyAsText())
        val created = response.bodyAs<ApiResponse<ContractScheduleDto>>().data!!
        assertEquals(listOf("2026-11-29","2026-12-15","2027-01-12","2027-02-01","2027-02-13"),
            created.points.map { it.planned })
        assertEquals(HttpStatusCode.Conflict, submit("", payload).status)
        assertEquals(HttpStatusCode.BadRequest, submit("/points/1", """{"version":0,"action":"MOVE","date":"2026-11-30"}""").status)
        val moved = submit("/points/1", """{"version":0,"action":"MOVE","date":"2026-11-30","note":"Перенос встречи"}""")
        assertEquals(HttpStatusCode.OK, moved.status, moved.bodyAsText())
        val report = """{"version":1,"action":"REPORT","note":"Протокол подписан"}"""
        assertEquals(HttpStatusCode.Conflict, submit("/points/2", report).status)
        val result = submit("/points/1", report)
        assertEquals(HttpStatusCode.OK, result.status, result.bodyAsText())
        assertEquals(HttpStatusCode.Conflict, submit("/points/1", report).status)
        val saved = result.bodyAs<ApiResponse<ContractScheduleDto>>().data!!
        assertEquals("2026-11-30", saved.points.first().planned)
        assertNotNull(saved.points.first().actual)
        assertEquals("Planner", saved.points.first().author)
        assertEquals(2, saved.next)
        assertEquals(2L, saved.version)
        assertEquals(1, saved.reportsThisWeek)
        assertTrue(java.time.LocalDate.now(org.example.project.service.ContractCalendar.zone) in
            java.time.LocalDate.parse(saved.weekStart)..java.time.LocalDate.parse(saved.weekEnd))
        assertTrue(saved.history.any { it.note == "Перенос встречи" && it.previous == "2026-11-29" })
        assertEquals(HttpStatusCode.Conflict, submit("/points/1", """{"version":2,"action":"MOVE","date":"2026-12-01","note":"test"}""").status)
        val reopen = submit("/points/1", """{"version":2,"action":"REOPEN","note":"Требуется доработка"}""")
        assertEquals(1, reopen.bodyAs<ApiResponse<ContractScheduleDto>>().data!!.next)
        val stranger = createUserWithRole(admin, "outsider", "password", "Outsider",
            listOf(CreatePermissionRequest("projects", "create")))
        val other = loginClient(stranger.login, "password")
        assertEquals(HttpStatusCode.Forbidden, other.get(root).status)
        assertEquals(emptyList(), other.get("/api/project-schedules").bodyAs<ApiResponse<List<ContractScheduleDto>>>().data)
        assertEquals(HttpStatusCode.Forbidden, other.post("$root/points/1") {
            contentType(ContentType.Application.Json)
            setBody(report)
        }.status)
    }

    @Test
    fun `contract alerts files and automatic supply production shipment require complete evidence`() = testApp {
        val admin = jsonClient()
        val owner = createUserWithRole(admin, "pm", "password", "Project Manager",
            listOf(CreatePermissionRequest("projects", "create")))
        val lead = createUserWithRole(admin, "engineer", "password", "Engineer",
            listOf(CreatePermissionRequest("projects", "create")))
        val manager = loginClient("pm", "password")
        val engineer = loginClient("engineer", "password")
        val id = createProject(manager, owner.id).id
        val root = "/api/project-schedules/$id"
        val payload = ContractSettings("A1", lead.id, "2035-01-01", "2035-04-11", automatic = true)
        suspend fun create() = manager.post(root) {
            contentType(ContentType.Application.Json)
            setBody(stringify(payload))
        }
        assertEquals(HttpStatusCode.BadRequest, create().status)
        assertEquals(HttpStatusCode.OK, manager.post("/api/projects/$id/members") {
            contentType(ContentType.Application.Json)
            setBody(stringify(AddProjectMemberRequest(lead.id)))
        }.status)
        val saved = create().bodyAs<ApiResponse<ContractScheduleDto>>().data!!
        val first = saved.points.first().id
        val fileUrl = "/api/contract-points/$first/attachments"
        val db = application.getKoin().get<DSLContext>()
        val service = application.getKoin().get<org.example.project.service.ContractScheduleService>()
        val due = java.time.LocalDate.parse(saved.points.first().planned)
        repeat(2) { service.processDue(due.minusDays(4)) }
        repeat(2) { service.processDue(due.plusDays(1)) }
        val alerts = db.fetch("select user_id,type from notifications where type like 'CONTRACT_%' order by id")
        assertEquals(3, alerts.size)
        assertEquals(lead.id, alerts.first()["user_id"])
        assertEquals("CONTRACT_SOON", alerts.first()["type"])
        assertEquals(setOf(lead.id, owner.id), alerts.drop(1).map { it["user_id"] }.toSet())
        assertEquals(HttpStatusCode.Conflict, manager.post("/api/project-milestones/$first/reach") {
            contentType(ContentType.Application.Json)
            setBody("""{"version":0}""")
        }.status)
        assertEquals(HttpStatusCode.Conflict, manager.delete("/api/projects/$id/members/${lead.id}").status)
        assertEquals(HttpStatusCode.Forbidden, engineer.post(root) {
            contentType(ContentType.Application.Json)
            setBody(stringify(payload.copy(version = 0)))
        }.status)
        val upload = engineer.post(fileUrl) {
            setBody(MultiPartFormDataContent(formData {
                append("file", "report".toByteArray(), Headers.build {
                    append(HttpHeaders.ContentType, "text/plain")
                    append(HttpHeaders.ContentDisposition, "filename=\"report.txt\"")
                })
            }))
        }
        assertEquals(HttpStatusCode.Created, upload.status, upload.bodyAsText())
        val attachment = upload.bodyAs<ApiResponse<AttachmentDto>>().data!!
        val download = "/api/attachments/${attachment.id}"
        assertEquals("report", manager.get(download).bodyAsText())
        createUserWithRole(admin, "viewer", "password", "Outsider",
            listOf(CreatePermissionRequest("projects", "create")))
        val outsider = loginClient("viewer", "password")
        assertEquals(HttpStatusCode.Forbidden, outsider.get(fileUrl).status)
        assertEquals(HttpStatusCode.Forbidden, outsider.get(download).status)
        suspend fun report(i: Int, note: String) = engineer.post("$root/points/$i") {
            contentType(ContentType.Application.Json)
            setBody(stringify(ContractCommand(i - 1L, ContractAction.REPORT, note)))
        }
        assertEquals(HttpStatusCode.OK, report(1, "").status)
        assertEquals(HttpStatusCode.BadRequest, report(2, "").status)
        assertEquals(HttpStatusCode.Forbidden, engineer.delete("/api/attachments/${attachment.id}").status)
        assertEquals(HttpStatusCode.OK, report(2, "КД").status)
        suspend fun refresh(): ContractScheduleDto {
            service.processDue()
            return manager.get(root).bodyAs<ApiResponse<ContractScheduleDto>>().data!!
        }
        assertEquals(3, refresh().next)
        db.execute("""insert into demands(number, source_type, project_id, initiator_id, created_by)
            values ('D-1','PROJECT',?,?,?),('D-2','PROJECT',?,?,?)""", id, owner.id, owner.id, id, owner.id, owner.id)
        db.execute("update demands set status='COVERED',approved_by=?,approved_at=now() where number='D-1'", owner.id)
        assertEquals(3, refresh().next)
        db.execute("update demands set status='COVERED',approved_by=?,approved_at=now() where number='D-2'", owner.id)
        assertEquals(4, refresh().next)
        val model = db.fetchOne("insert into product_models(code,name,created_by) values('A','Model',?) returning id", owner.id)!!["id"]
        val revision = db.fetchOne("""insert into product_revisions(product_model_id,revision_number,created_by,
            status,approved_by,approved_at) values(?,'1',?,'APPROVED',?,now()) returning id""",
            model, owner.id, owner.id)!!["id"]
        val order = db.fetchOne("""insert into production_orders(number,project_id,product_model_id,bom_revision_id,
            planned_quantity,responsible_id,created_by) values('Test',?,?,?,2,?,?) returning id""",id,model,revision,owner.id,owner.id)!!["id"]
        assertEquals(4, refresh().next)
        db.execute("update production_orders set actual_quantity=2,status='COMPLETED' where id=?", order)
        assertEquals(5, refresh().next)
        for (serial in 1..2) {
            db.execute("""insert into product_instances(order_id,project_id,product_model_id,bom_revision_id,
                serial_number,created_by,status,shipped_at) values(?,?,?,?,?,?,'SHIPPED',now())""",
                order,id,model,revision,"S-$serial",owner.id)
            if (serial == 1) assertEquals(5, refresh().next)
        }
        assertEquals(ContractStatus.CLOSED, refresh().status)
        assertEquals(3, refresh().history.count { it.action == "AUTO" })
        assertEquals(5L, refresh().version)
    }

    private suspend fun ApplicationTestBuilder.createUserWithRole(
        adminClient: io.ktor.client.HttpClient,
        login: String,
        password: String,
        fullName: String,
        permissions: List<CreatePermissionRequest>
    ): UserDto {
        val bootstrapResponse = adminClient.post("/api/admin/bootstrap") {
            contentType(ContentType.Application.Json)
            setBody(stringify(BootstrapRequest("admin", "admin123", "Admin User")))
        }
        if (bootstrapResponse.status != HttpStatusCode.Created && bootstrapResponse.status != HttpStatusCode.Unauthorized) {
            assertEquals(HttpStatusCode.Created, bootstrapResponse.status, bootstrapResponse.bodyAsText())
        }
        val loginResponse = adminClient.post("/api/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(stringify(LoginRequest("admin", "admin123")))
        }
        assertEquals(HttpStatusCode.OK, loginResponse.status, loginResponse.bodyAsText())

        val roleResponse = adminClient.post("/api/roles") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateRoleRequest(login.uppercase(), fullName, permissions = permissions)))
        }
        assertEquals(HttpStatusCode.Created, roleResponse.status, roleResponse.bodyAsText())
        val role = roleResponse.bodyAs<ApiResponse<RoleDto>>().data!!

        val userResponse = adminClient.post("/api/users") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateUserRequest(login, password, fullName, roleIds = listOf(role.id))))
        }
        assertEquals(HttpStatusCode.Created, userResponse.status, userResponse.bodyAsText())
        return userResponse.bodyAs<ApiResponse<UserDto>>().data!!
    }

    private suspend fun ApplicationTestBuilder.loginClient(login: String, password: String): io.ktor.client.HttpClient {
        val client = jsonClient()
        val response = client.post("/api/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(stringify(LoginRequest(login, password)))
        }
        assertEquals(HttpStatusCode.OK, response.status)
        return client
    }

    private suspend fun ApplicationTestBuilder.createProject(
        client: io.ktor.client.HttpClient,
        ownerId: Long,
        plannedStartAt: String? = null,
        plannedEndAt: String? = null
    ): ProjectDto {
        val request = CreateProjectRequest(
            name = "Test Project",
            projectType = ProjectType.ORDER_DEVELOPMENT,
            ownerId = ownerId,
            plannedStartAt = plannedStartAt,
            plannedEndAt = plannedEndAt
        )
        val response = client.post("/api/projects") {
            contentType(ContentType.Application.Json)
            setBody(stringify(request))
        }
        assertEquals(HttpStatusCode.Created, response.status)
        return response.bodyAs<ApiResponse<ProjectDto>>().data!!
    }

    private fun testApp(block: suspend ApplicationTestBuilder.() -> Unit) {
        testApplication {
            environment {
                config = HoconApplicationConfig(
                    ConfigFactory.parseString(
                        """
                        ktor {
                          deployment { port = 0 }
                          application {
                            modules = [org.example.project.ApplicationKt.module]
                          }
                        }
                        database {
                          url = "${TestDatabase.TEST_URL}"
                          user = "erp"
                          password = "erp"
                        }
                        session {
                          ttlMinutes = 60
                          cookieName = "erp_session"
                        }
                        security {
                          allowedOrigins = "http://localhost:8080,http://localhost:8081"
                          cookieSecure = false
                        }
                        storage {
                          path = "./.local/test-storage"
                        }
                        """.trimIndent()
                    )
                )
            }
            block()
        }
    }

    private fun ApplicationTestBuilder.jsonClient() = createClient {
        install(HttpCookies)
    }

    private suspend inline fun <reified T> HttpResponse.bodyAs(): T {
        return json.decodeFromString(serializer<T>(), bodyAsText())
    }

    private inline fun <reified T> stringify(value: T): String {
        return json.encodeToString(serializer<T>(), value)
    }

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
        }

        @JvmStatic
        @BeforeClass
        fun setup() {
            try {
                TestDatabase.init()
            } catch (e: Exception) {
                e.printStackTrace()
                throw e
            }
        }

        @JvmStatic
        @AfterClass
        fun tearDown() {
            TestDatabase.destroy()
        }
    }
}
