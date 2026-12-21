package org.example.project.service

import org.example.project.repository.DepartmentRepository
import org.example.project.repository.RoleRepository
import org.example.project.repository.UserRepository
import org.example.project.repository.UserRolesRepository
import org.slf4j.LoggerFactory

/**
 * Идемпотентный сидер сотрудников предприятия (включается только явно через `ERP_SEED_EMPLOYEES=true`
 * и запрещён при `ERP_PRODUCTION=true`).
 */
class EmployeeSeedService(
    private val departmentRepository: DepartmentRepository,
    private val roleRepository: RoleRepository,
    private val userRepository: UserRepository,
    private val userRolesRepository: UserRolesRepository,
    private val passwordHasher: PasswordHasher
) {
    private val log = LoggerFactory.getLogger(EmployeeSeedService::class.java)

    data class SeedDepartment(val code: String, val name: String)

    data class SeedEmployee(
        val login: String,
        val password: String,
        val fullName: String,
        val email: String?,
        val departmentCode: String,
        val roleCodes: List<String>
    )

    fun seed(): Pair<Int, Int> {
        val departmentIds = mutableMapOf<String, Long>()
        for (dept in DEPARTMENTS) {
            val existing = departmentRepository.findByCode(dept.code)
            val id = existing?.id ?: departmentRepository.create(dept.code, dept.name, null, null).id
            departmentIds[dept.code] = id
        }

        val roleIds = mutableMapOf<String, Long>()
        for (code in listOf("ADMIN", "PM", "BUYER", "KEEPER", "ENGINEER", "MASTER", "OTK")) {
            roleRepository.findByCode(code)?.id?.let { roleIds[code] = it }
        }

        var created = 0
        var skipped = 0
        for (emp in EMPLOYEES) {
            if (userRepository.findByLogin(emp.login) != null) {
                skipped++
                continue
            }
            val deptId = departmentIds[emp.departmentCode]
            val user = userRepository.create(
                login = emp.login,
                passwordHash = passwordHasher.hash(emp.password),
                fullName = emp.fullName,
                email = emp.email,
                departmentId = deptId,
                active = true,
                createdBy = null
            )
            val assignedRoles = emp.roleCodes.mapNotNull { roleIds[it] }.distinct()
            if (assignedRoles.isNotEmpty()) {
                userRolesRepository.setRoles(user.id, assignedRoles)
            }
            created++
        }
        log.info("EmployeeSeedService: created={}, skipped={} (total={})", created, skipped, EMPLOYEES.size)
        return created to skipped
    }

    companion object {
        val DEPARTMENTS = listOf(
            SeedDepartment("MGMT", "Авиаагрегат-Н (Руководство)"),
            SeedDepartment("OGK", "ОГК (Конструкторский отдел)"),
            SeedDepartment("SUPPLY", "Отдел материально-технического снабжения"),
            SeedDepartment("WMS", "Склад производства"),
            SeedDepartment("PROD", "Опытное производство"),
            SeedDepartment("SERIAL", "Серийное производство"),
            SeedDepartment("OTK", "ОТК"),
            SeedDepartment("ACC", "Бухгалтерия"),
            SeedDepartment("LEGAL", "Юридический отдел"),
            SeedDepartment("HR", "Отдел кадров"),
            SeedDepartment("MKT", "Отдел маркетинга и внешнеэкономических связей"),
            SeedDepartment("TENDER", "Отдел тендеров"),
            SeedDepartment("DEV", "Отдел программирования"),
            SeedDepartment("RD_LOAD", "Сектор разработки универсальных нагрузочных модулей"),
            SeedDepartment("RD_BOARD", "Сектор разработки приборов и плат управления"),
            SeedDepartment("RD_MOTOR", "Сектор разработки испытательного оборудования электродвигателей и генераторов"),
            SeedDepartment("RD_TRANS", "Сектор разработки испытательного оборудования трансформаторов")
        )

        val EMPLOYEES = listOf(
            SeedEmployee("shirokovskih", "avem01", "Александр Николаевич Широковских", "shirokovskih@bk.ru", "OGK", listOf("ENGINEER")),
            SeedEmployee("chupry", "avem02", "Ольга Ивановна Чуприй", "chupry.olga@avem.ru", "ACC", listOf("PM")),
            SeedEmployee("chernyshova", "avem03", "Наталья Игоревна Чернышова", "chniavem@gmail.com", "SUPPLY", listOf("BUYER")),
            SeedEmployee("chamlai", "avem04", "Василий Иванович Чамлай", "wasyach@mail.ru", "MGMT", listOf("MASTER")),
            SeedEmployee("tsygankov", "avem05", "Дмитрий Владимирович Цыганков", "tsygankov.dmitry@avem.ru", "RD_LOAD", listOf("PM", "ENGINEER")),
            SeedEmployee("hvostenko", "avem06", "Виктор Викторович Хвостенко", "hvostenko.viktor@avem.ru", "PROD", listOf("ENGINEER")),
            SeedEmployee("farazarova", "avem07", "Юлия Александровна Фаразарова", "travi82@bk.ru", "LEGAL", listOf("PM")),
            SeedEmployee("tervinskaya", "avem08", "Анна Владимировна Тервинская", "tervinskaya.anna@avem.ru", "OGK", listOf("ENGINEER")),
            SeedEmployee("suleymanov.u", "avem09", "Умаркади Магомедович Сулейманов", "sumavem@gmail.com", "MGMT", listOf("ADMIN")),
            SeedEmployee("suleymanov.m", "avem10", "Магомед Сулейманов", "meepo161@gmail.com", "MGMT", listOf("ADMIN")),
            SeedEmployee("starichkova", "avem11", "Светлана Александровна Старичкова", "ssaavem@gmail.com", "SERIAL", listOf("OTK")),
            SeedEmployee("starichkov", "avem12", "Илья Владимирович Старичков", null, "DEV", listOf("ENGINEER")),
            SeedEmployee("srazhaev", "avem13", "Сергей Николаевич Сражаев", "srazhaev.sergey@avem.ru", "PROD", listOf("MASTER")),
            SeedEmployee("solodilova", "avem14", "Ольга Владимировна Солодилова", "marketingavem@yandex.ru", "MKT", listOf("ADMIN", "PM")),
            SeedEmployee("smetanin", "avem15", "Артём Андреевич Сметанин", "smetanin.artem@avem.ru", "DEV", listOf("ENGINEER")),
            SeedEmployee("siobko", "avem16", "Александр Сиобко", "egfxxxsubeko@yandex.ru", "PROD", listOf("MASTER")),
            SeedEmployee("prihodko", "avem17", "Светлана Викторовна Приходько", "psvavem@gmail.com", "MKT", listOf("ADMIN", "PM")),
            SeedEmployee("pavlushik", "avem18", "Александр Сергеевич Павлющик", "pavlushik.alexander@avem.ru", "OTK", listOf("OTK")),
            SeedEmployee("overchenko", "avem19", "Полина Сергеевна Оверченко", "nikolaeva889@yandex.ru", "OGK", listOf("ENGINEER")),
            SeedEmployee("mordvintseva", "avem20", "Татьяна Ивановна Мордвинцева", "mtiavem@gmail.com", "SUPPLY", listOf("BUYER")),
            SeedEmployee("mozhaev", "avem21", "Алексей Можаев", "mozhaev45455@gmail.com", "RD_BOARD", listOf("ENGINEER")),
            SeedEmployee("manukyan", "avem22", "Абраам Гарегинович Манукян", "agm041214@gmail.com", "DEV", listOf("ENGINEER")),
            SeedEmployee("magomedova.m", "avem23", "Мария Умаркадиевна Магомедова", "tender@avem.ru", "TENDER", listOf("ADMIN", "PM")),
            SeedEmployee("magomedova.d", "avem24", "Диана Умаркадиевна Магомедова", "magomedova.diana@avem.ru", "RD_MOTOR", listOf("ADMIN", "PM", "ENGINEER")),
            SeedEmployee("magomedov.a", "avem25", "Абдусамад Магомедов", "abke@mail.ru", "PROD", listOf("MASTER")),
            SeedEmployee("kovalchuk", "avem26", "Данил Александрович Ковальчук", "KovalchukDanil2001@gmail.com", "PROD", listOf("MASTER")),
            SeedEmployee("klimahin", "avem27", "Владислав Сергеевич Климахин", "klimahin.vladislav@avem.ru", "RD_BOARD", listOf("PM", "ENGINEER")),
            SeedEmployee("ketov", "avem28", "Александр Анфианович Кетов", null, "MGMT", listOf("PM")),
            SeedEmployee("nikolaev", "avem29", "Николаев Илья Сергеевич", "ilya.novichok@yandex.ru", "DEV", listOf("ENGINEER")),
            SeedEmployee("zagumennik", "avem30", "Виталий Николаевич Загуменник", null, "OGK", listOf("ENGINEER")),
            SeedEmployee("emelyanenko", "avem31", "Андрей Емельяненко", "peretsleviy@gmail.com", "PROD", listOf("MASTER")),
            SeedEmployee("gnuchy", "avem32", "Валерия Викторовна Гнучий", "gnuchy.valeria@yandex.ru", "HR", listOf("PM")),
            SeedEmployee("gilyashova", "avem33", "Елена Борисовна Гиляшова", "gilyashova.elena@avem.ru", "DEV", listOf("ENGINEER")),
            SeedEmployee("bochkar", "avem34", "Владимир Иванович Бочкарь", "bochkar.vladimir@avem.ru", "PROD", listOf("MASTER")),
            SeedEmployee("bondareva", "avem35", "Анна Сергеевна Бондарева", "assavem@gmail.com", "MKT", listOf("ADMIN", "PM")),
            SeedEmployee("berchanova", "avem36", "Наталья Борисовна Берчанова", "berchanova.natalia@avem.ru", "WMS", listOf("KEEPER")),
            SeedEmployee("bezyazychniy.v", "avem37", "Владимир Сергеевич Безъязычный", "bvc727@yandex.ru", "RD_TRANS", listOf("PM", "ENGINEER")),
            SeedEmployee("bezyazychniy.d", "avem38", "Дмитрий Владимирович Безъязычный", "dmvlb@mail.ru", "OGK", listOf("ENGINEER")),
            SeedEmployee("antonova", "avem39", "Елена Владимировна Антонова", "buhgalter@avem.ru", "ACC", listOf("PM"))
        )
    }
}
