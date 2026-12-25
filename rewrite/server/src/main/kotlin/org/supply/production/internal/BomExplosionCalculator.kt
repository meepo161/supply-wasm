package org.supply.production.internal

import org.supply.platform.error.ValidationException
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Точный расчёт разузлования BOM по правилам docs/rewrite/07_TECHNICAL_SPECIFICATION.md (§Спецификация п.2):
 *   Q = Q_parent * quantity * (consumptionRate ?: 1) * 100 / (100 - lossPct)
 * Деление выполняется с 10 знаками HALF_UP, конечные нули отбрасываются.
 * Строки-заменители (substituteOfLineId != null) и их поддеревья пропускаются.
 * Потери lossPct >= 100 запрещены. Циклы по parentLineId и по номенклатуре отклоняются до расчёта.
 */
object BomExplosionCalculator {

    private val HUNDRED = BigDecimal("100")

    data class BomLineInput(
        val id: Long,
        val parentLineId: Long?,
        val parentNomenclatureId: Long?,
        val childNomenclatureId: Long,
        val substituteOfLineId: Long?,
        val level: Int,
        val unit: String,
        val quantity: BigDecimal,
        val consumptionRate: BigDecimal?,
        val lossPct: BigDecimal
    )

    data class ExplosionLine(
        val lineId: Long,
        val parentLineId: Long?,
        val level: Int,
        val nomenclatureId: Long,
        val unit: String,
        val quantityPerParent: BigDecimal,
        val parentQuantity: BigDecimal,
        val requiredQuantity: BigDecimal,
        val consumptionRate: BigDecimal?,
        val lossPct: BigDecimal
    )

    data class ExplosionResult(
        val lines: List<ExplosionLine>,
        val totalRequired: Map<Long, BigDecimal>,
        val unitByNomenclature: Map<Long, String>
    )

    fun validate(lines: List<BomLineInput>) {
        validateNoCycles(lines)
        for (line in lines) {
            if (line.lossPct < BigDecimal.ZERO || line.lossPct >= HUNDRED) {
                throw ValidationException(
                    "Потери (lossPct) должны быть в диапазоне [0, 100)",
                    details = mapOf("lineId" to line.id.toString(), "lossPct" to line.lossPct.toPlainString())
                )
            }
            if (line.quantity <= BigDecimal.ZERO) {
                throw ValidationException(
                    "Количество в строке BOM должно быть больше 0",
                    details = mapOf("lineId" to line.id.toString())
                )
            }
        }
    }

    fun wouldCreateParentCycle(lines: List<BomLineInput>, targetLineId: Long?, newParentLineId: Long?): Boolean {
        if (newParentLineId == null) return false
        if (targetLineId != null && targetLineId == newParentLineId) return true
        val byId = lines.associateBy { it.id }
        val visited = mutableSetOf<Long>()
        if (targetLineId != null) visited.add(targetLineId)
        var current: Long? = newParentLineId
        while (current != null) {
            if (!visited.add(current)) return true
            current = byId[current]?.parentLineId
        }
        return false
    }

    fun explode(lines: List<BomLineInput>, releaseQuantity: BigDecimal): ExplosionResult {
        if (releaseQuantity <= BigDecimal.ZERO) {
            throw ValidationException("Количество выпуска должно быть больше 0")
        }
        validate(lines)

        val childrenByParent = lines.groupBy { it.parentLineId }
        val resultLines = mutableListOf<ExplosionLine>()
        val totals = linkedMapOf<Long, BigDecimal>()
        val units = linkedMapOf<Long, String>()

        fun visit(line: BomLineInput, parentQty: BigDecimal) {
            if (line.substituteOfLineId != null) return
            val factor = line.quantity.multiply(line.consumptionRate ?: BigDecimal.ONE)
            val denom = HUNDRED.subtract(line.lossPct)
            if (denom <= BigDecimal.ZERO) {
                throw ValidationException(
                    "Потери (lossPct) не могут быть 100%",
                    details = mapOf("lineId" to line.id.toString())
                )
            }
            val required = parentQty
                .multiply(factor)
                .multiply(HUNDRED)
                .divide(denom, 10, RoundingMode.HALF_UP)
                .stripTrailingZeros()

            resultLines.add(
                ExplosionLine(
                    lineId = line.id,
                    parentLineId = line.parentLineId,
                    level = line.level,
                    nomenclatureId = line.childNomenclatureId,
                    unit = line.unit,
                    quantityPerParent = factor.stripTrailingZeros(),
                    parentQuantity = parentQty.stripTrailingZeros(),
                    requiredQuantity = required,
                    consumptionRate = line.consumptionRate?.stripTrailingZeros(),
                    lossPct = line.lossPct.stripTrailingZeros()
                )
            )
            totals.merge(line.childNomenclatureId, required, BigDecimal::add)
            units.putIfAbsent(line.childNomenclatureId, line.unit)

            childrenByParent[line.id].orEmpty().forEach { child ->
                visit(child, required)
            }
        }

        childrenByParent[null].orEmpty().forEach { root ->
            visit(root, releaseQuantity)
        }

        return ExplosionResult(
            lines = resultLines,
            totalRequired = totals.mapValues { it.value.stripTrailingZeros() },
            unitByNomenclature = units
        )
    }

    private fun validateNoCycles(lines: List<BomLineInput>) {
        val byId = lines.associateBy { it.id }
        for (line in lines) {
            val visited = mutableSetOf<Long>()
            var current: Long? = line.id
            while (current != null) {
                if (!visited.add(current)) {
                    throw ValidationException(
                        "Обнаружен цикл в иерархии строк BOM",
                        code = "BOM_CYCLE",
                        details = mapOf("lineId" to line.id.toString())
                    )
                }
                current = byId[current]?.parentLineId
            }
        }

        val nomChildren = lines
            .filter { it.substituteOfLineId == null && it.parentNomenclatureId != null }
            .groupBy({ it.parentNomenclatureId!! }, { it.childNomenclatureId })

        val completed = mutableSetOf<Long>()
        fun visit(nomId: Long, path: MutableSet<Long>) {
            if (nomId in completed) return
            if (!path.add(nomId)) {
                throw ValidationException(
                    "Обнаружен цикл номенклатуры в BOM",
                    code = "BOM_NOMENCLATURE_CYCLE",
                    details = mapOf("nomenclatureId" to nomId.toString())
                )
            }
            nomChildren[nomId].orEmpty().forEach { visit(it, path) }
            path.remove(nomId)
            completed.add(nomId)
        }

        val allNodes = nomChildren.keys + nomChildren.values.flatten().toSet()
        allNodes.forEach { visit(it, mutableSetOf()) }
    }
}
