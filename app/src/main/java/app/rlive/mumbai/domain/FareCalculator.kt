package app.rlive.mumbai.domain

import app.rlive.mumbai.core.model.FareEstimate
import app.rlive.mumbai.core.model.FareTableAsset
import app.rlive.mumbai.core.model.LiveStatus
import kotlin.math.ceil

/**
 * Calculates Mumbai Suburban single-journey fare estimates using official Railway Board
 * CC 24/2025 basic slabs, CC 77/2012 MUTP surcharge, CC 11/2022 5% GST on first/AC,
 * and Coaching Tariff Explanatory Notes rounding rules (5.1 & 5.2).
 *
 * Clearly labeled as ESTIMATED because chargeable distances differ slightly from OSM
 * track/great-circle distance and Navi Mumbai CIDCO surcharge varies by section.
 */
class FareCalculator(private val fareTable: FareTableAsset) {

    fun estimateSuburbanFare(distanceKm: Double, includesMetro: Boolean = false): FareEstimate {
        val roundedKm = ceil(distanceKm.coerceAtLeast(1.0)).toInt()
        val slab = fareTable.slabs.firstOrNull { roundedKm in it.fromKm..it.toKm }
        if (slab == null) {
            return FareEstimate(
                distanceKm = distanceKm,
                secondClassRs = null,
                firstClassRs = null,
                acClassRs = null,
                isMetroIncluded = includesMetro,
                note = "Distance exceeds transcribed 150 km suburban tariff table. Check RailOne / booking counter.",
                status = LiveStatus.DATA_UNAVAILABLE
            )
        }

        val mutpSecond = if (roundedKm <= 10) 0 else 3
        val mutpFirstAc = if (roundedKm <= 10) 0 else 6

        val secondFare = roundSecondSuburban(slab.secondBasic + mutpSecond)
        val firstFare = roundUpToNextFive((slab.firstBasic + mutpFirstAc) * 1.05)
        val acFare = roundUpToNextFive((slab.acBasic + mutpFirstAc) * 1.05)

        val note = buildString {
            append("Estimated from Railway Board CC 24/2025 slab (${slab.fromKm}–${slab.toKm} km) + MUTP + 5% GST (1st/AC). ")
            append("Excludes Navi Mumbai CIDCO surcharge where applicable.")
            if (includesMetro) {
                append(" Separate Metro fare applies (~₹10–₹70 depending on operator).")
            }
        }

        return FareEstimate(
            distanceKm = distanceKm,
            secondClassRs = secondFare,
            firstClassRs = firstFare,
            acClassRs = acFare,
            isMetroIncluded = includesMetro,
            note = note,
            status = LiveStatus.ESTIMATED
        )
    }

    fun estimateMetroOnlyFare(distanceKm: Double): FareEstimate {
        val approx = when {
            distanceKm <= 3.0 -> 10
            distanceKm <= 8.0 -> 20
            distanceKm <= 12.0 -> 30
            distanceKm <= 18.0 -> 40
            distanceKm <= 24.0 -> 50
            else -> 60
        }
        return FareEstimate(
            distanceKm = distanceKm,
            secondClassRs = approx,
            firstClassRs = null,
            acClassRs = approx,
            isMetroIncluded = true,
            note = fareTable.metroNote,
            status = LiveStatus.ESTIMATED
        )
    }

    /** Explanatory Note 5.2: last digit 1 or 6 rounds down; 2–4 → 5; 7–9 → 10 */
    internal fun roundSecondSuburban(amount: Int): Int {
        val rem = amount % 10
        return when (rem) {
            0, 5 -> amount
            1, 6 -> amount - 1
            2, 3, 4 -> amount + (5 - rem)
            7, 8, 9 -> amount + (10 - rem)
            else -> amount
        }.coerceAtLeast(5)
    }

    /** Explanatory Note 5.1: round up to next ₹5 */
    internal fun roundUpToNextFive(amount: Double): Int {
        val roundedInt = ceil(amount - 1e-9).toInt()
        val rem = roundedInt % 5
        return if (rem == 0) roundedInt else roundedInt + (5 - rem)
    }
}
