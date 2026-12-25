package com.example.model

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class StockStatus {
    NEGATIVE,
    OUT_OF_STOCK,
    LOW_STOCK,
    HEALTHY,
}

enum class MovementType(val label: String) {
    SALE("Varotra"),
    RESTOCK("Famerenana"),
    ADJUSTMENT("Fanitsiana");

    companion object {
        fun fromRaw(raw: String): MovementType =
            entries.firstOrNull { it.name == raw } ?: ADJUSTMENT
    }
}

enum class PartCategory(val label: String, val displayNameMg: String) {
    TIRES_TUBES("Tires & Tubes", "Pneu sy Chambre"),
    CHAINS_GEARS("Chains & Gears", "Rojo sy Vitesse"),
    BRAKES_CABLES("Brakes & Cables", "Frein sy Kabla"),
    ENGINE_IGNITION("Engine & Ignition", "Motera sy Bougie"),
    AXLES_HUBS("Axles & Hubs", "Axe sy Moyeu"),
    LIGHTS_ELECTRICAL("Lights & Electrical", "Jiro sy Elektronika"),
    BEARINGS_HARDWARE("Bearings & Hardware", "Roulement sy Vis"),
    OTHER("Other Parts", "Kojakoja Hafa");

    companion object {
        fun fromLabel(raw: String): PartCategory =
            entries.firstOrNull {
                it.label.equals(raw, ignoreCase = true) ||
                    it.displayNameMg.equals(raw, ignoreCase = true) ||
                    it.name == raw
            } ?: OTHER
    }
}

enum class ExpenseCategory(val label: String) {
    RENT("Hofan-trano"),
    UTILITIES("Jiro sy Rano"),
    SALARY("Karama"),
    TRANSPORT("Fitaterana"),
    SUPPLIES("Fitaovana"),
    OTHER("Hafa");

    companion object {
        fun fromRaw(raw: String): ExpenseCategory =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) || it.name == raw } ?: OTHER
    }
}

fun categoryDisplayLabel(raw: String): String =
    PartCategory.fromLabel(raw).displayNameMg

fun classifyPartCategory(name: String): PartCategory {
    val u = name.uppercase()
    return when {
        u.contains("PNEU") || u.contains("CHAMBR") || u.contains("CHALBRE") || u.contains("CHAMBER") ||
            u.contains("CHAMRER") || u.contains("TIP TOP") || u.contains("DISOLISION") ||
            u.contains("VALF") || u.contains("VALVA") || u.contains("POMPY") -> PartCategory.TIRES_TUBES

        u.contains("CHENG") || u.contains("DERAER") || u.contains("DEVLMP") || u.contains("DVMP") ||
            u.contains("DVLMP") || u.contains("LIMBRA") || u.contains("LACHEL") || u.contains("PINION") ||
            u.contains("PEDAL") || u.contains("COROA") || u.contains("CORIOA") || u.contains("TIZY") -> PartCategory.CHAINS_GEARS

        u.contains("TANAP") || u.contains("KAMBLA") || u.contains("KAMBA") || u.contains("PLAQETY") ||
            u.contains("FEREDO") || u.contains("FLEXIBLE") || u.contains("DOT") || u.contains("MANETY") ||
            u.contains("BEKY") || u.contains("CLAQ") -> PartCategory.BRAKES_CABLES

        u.contains("BOGIE") || u.contains("B0GIE") || u.contains("CDI") || u.contains("PISTON") ||
            u.contains("CEGMANT") || u.contains("S0PAPA") || u.contains("SOPAPA") || u.contains("PARAOILE") ||
            u.contains("GALE") || u.contains("POTA") || u.contains("MENAKA") || u.contains("FITRA") ||
            u.contains("EQIPIMANT") || u.contains("GOZO") || u.contains("PIPA") -> PartCategory.ENGINE_IGNITION

        u.contains("AX") || u.contains("MOIER") || u.contains("MOYER") || u.contains("FORCHE") ||
            u.contains("JEANT") || u.contains("JAENT") || u.contains("RAION") || u.contains("RAYON") ||
            u.contains("GIDON") || u.contains("TANDROKA") || u.contains("JDF") || u.contains("GARDEB") -> PartCategory.AXLES_HUBS

        u.contains("AMPOL") || u.contains("AMPOLE") || u.contains("APOLE") || u.contains("CLINOTA") ||
            u.contains("C0MODO") || u.contains("COMODO") || u.contains("FIZIMBLE") || u.contains("B0ATY") ||
            u.contains("ANTY BRY") -> PartCategory.LIGHTS_ELECTRICAL

        u.contains("BIL") || u.contains("RORMA") || u.contains("R0RMA") || u.contains("RORM") ||
            u.contains("VISY") || u.contains("CLAVET") || u.contains("RONDEL") || u.contains("ROLETY") ||
            u.contains("CERCLIPCE") || u.contains("COVET") || u.contains("CONG") || u.contains("GENGE") ||
            u.contains("GENG") || u.contains("CLE") || u.contains("ARACHE") || u.contains("COLLE") ||
            u.contains("DEPOXI") || u.contains("EPOXI") || u.contains("ATACHE") || u.contains("LANGETY") ||
            u.contains("MASOARA") -> PartCategory.BEARINGS_HARDWARE

        else -> PartCategory.OTHER
    }
}

data class SparePart(
    val id: String = "",
    val refCode: String = "",
    val name: String = "",
    val category: String = PartCategory.OTHER.label,
    val quantity: Long = 0L,
    val purchasePrice: Long = 0L,
    val sellingPrice: Long = 0L,
    val lowStockThreshold: Long = 5L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val totalCostValue: Long
        get() = if (quantity > 0L) quantity * purchasePrice else 0L

    val totalRetailValue: Long
        get() = if (quantity > 0L && sellingPrice > 0L) quantity * sellingPrice else 0L

    val unitMargin: Long
        get() = sellingPrice - purchasePrice

    val hasPricingAlert: Boolean
        get() = sellingPrice <= 0L || (purchasePrice > 0L && sellingPrice < purchasePrice)

    val stockStatus: StockStatus
        get() = when {
            quantity < 0L -> StockStatus.NEGATIVE
            quantity == 0L -> StockStatus.OUT_OF_STOCK
            quantity <= lowStockThreshold -> StockStatus.LOW_STOCK
            else -> StockStatus.HEALTHY
        }
}

data class StockMovement(
    val id: String = "",
    val partId: String = "",
    val partName: String = "",
    val type: String = MovementType.SALE.name,
    val quantityDelta: Long = 0L,
    val unitPrice: Long = 0L,
    val totalAmount: Long = 0L,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    val movementType: MovementType
        get() = MovementType.fromRaw(type)
}

data class Expense(
    val id: String = "",
    val title: String = "",
    val category: String = ExpenseCategory.OTHER.label,
    val amount: Long = 0L,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    val expenseCategory: ExpenseCategory
        get() = ExpenseCategory.fromRaw(category)
}
