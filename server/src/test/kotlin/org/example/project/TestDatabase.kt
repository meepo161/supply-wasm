package org.example.project

import org.flywaydb.core.Flyway
import org.postgresql.ds.PGSimpleDataSource

// Both reset and teardown are destructive. Validate before constructing any JDBC URL.
internal fun validateTestDatabase(name: String, port: String) {
    require(name.length <= 63 && name.matches(Regex("erp_test(_[a-z0-9_]+)?"))) {
        "ERP_TEST_DB_NAME must be erp_test or erp_test_<suffix>"
    }
    require(port.matches(Regex("[0-9]{1,5}")) && port.toInt() in 1..65535) {
        "Invalid ERP_TEST_DB_PORT"
    }
}

object TestDatabase {

    private val DB_NAME = System.getenv("ERP_TEST_DB_NAME") ?: System.getProperty("erp.test.db.name") ?: "erp_test"
    private val PORT = System.getenv("ERP_TEST_DB_PORT") ?: System.getProperty("erp.test.db.port") ?: "5434"
    init {
        validateTestDatabase(DB_NAME, PORT)
    }
    private val ADMIN_URL = "jdbc:postgresql://localhost:$PORT/erp"
    val TEST_URL = "jdbc:postgresql://localhost:$PORT/$DB_NAME"
    private const val USER = "erp"
    private const val PASSWORD = "erp"

    fun init() {
        createDatabase()
        Flyway.configure()
            .dataSource(TEST_URL, USER, PASSWORD)
            .locations("filesystem:src/main/resources/db/migration")
            .baselineOnMigrate(true)
            .load()
            .migrate()
    }

    fun reset() {
        PGSimpleDataSource().apply {
            setUrl(TEST_URL)
            user = USER
            password = PASSWORD
        }.connection.use { conn ->
            conn.createStatement().execute(
                """
                SELECT pg_terminate_backend(pid)
                FROM pg_stat_activity
                WHERE datname = '$DB_NAME' AND pid <> pg_backend_pid()
                """.trimIndent()
            )
            conn.createStatement().execute(
                """
                TRUNCATE TABLE
                  receipt_links,
                  purchase_idempotency_keys, purchase_delivery_lines, purchase_deliveries,
                  purchase_order_history, purchase_order_demands, purchase_order_lines, purchase_orders,
                  supplier_idempotency_keys, supplier_offer_history,
                  supplier_offer_lines, supplier_offers,
                  supplier_documents, supplier_category_links, supplier_categories,
                  supplier_addresses, supplier_contacts, suppliers,
                  wms_issue_idempotency_keys, return_lines, return_orders,
                  issue_picks, issue_lines, issue_orders,
                  receipt_line_serials, receipt_lines, receipts,
                  reservation_history, reservations, stock_movement, stock_balance,
                  serial_items, lots, nomenclature_barcodes, nomenclature, storage_locations, warehouses,
                  wms_idempotency_keys, transfer_events, transfers,
                  document_download_log, document_version_history,
                  document_links, documents, document_versions, document_files,
                  demand_procurements, demand_history, demand_line_history, demand_lines, demands,
                  audit_log, sessions, user_roles, permissions, roles,
                  attachments, notifications, task_chat_messages, task_status_history,
                  project_risks, project_milestones, project_stages,
                  task_participants, tasks, project_bom_revisions, project_products,
                  project_members, projects,
                  bom_lines, product_revisions, product_models,
                  users, departments, login_attempts
                RESTART IDENTITY CASCADE
                """.trimIndent()
            )
        }
    }

    fun destroy() {
        PGSimpleDataSource().apply {
            setUrl(ADMIN_URL)
            user = USER
            password = PASSWORD
        }.connection.use { conn ->
            conn.createStatement().execute(
                """
                SELECT pg_terminate_backend(pid)
                FROM pg_stat_activity
                WHERE datname = '$DB_NAME' AND pid <> pg_backend_pid()
                """.trimIndent()
            )
            conn.createStatement().execute("DROP DATABASE IF EXISTS $DB_NAME WITH (FORCE)")
        }
    }

    private fun createDatabase() {
        PGSimpleDataSource().apply {
            setUrl(ADMIN_URL)
            user = USER
            password = PASSWORD
        }.connection.use { conn ->
            conn.createStatement().execute(
                """
                SELECT pg_terminate_backend(pid)
                FROM pg_stat_activity
                WHERE datname = '$DB_NAME' AND pid <> pg_backend_pid()
                """.trimIndent()
            )
            conn.createStatement().execute("DROP DATABASE IF EXISTS $DB_NAME WITH (FORCE)")
            conn.createStatement().execute("CREATE DATABASE $DB_NAME")
        }
    }
}
