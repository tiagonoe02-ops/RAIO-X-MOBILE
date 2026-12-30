package com.example.data.catalog

import com.example.domain.model.CarrierProfile

object CarrierCatalog {
    val mozambiqueCarriers: List<CarrierProfile> = listOf(
        CarrierProfile(
            id = "vodacom_mz",
            name = "Vodacom Moçambique",
            country = "Moçambique",
            mccMncHints = listOf("64304", "vodacom"),
        ),
        CarrierProfile(
            id = "movitel",
            name = "Movitel",
            country = "Moçambique",
            mccMncHints = listOf("64303", "movitel"),
        ),
        CarrierProfile(
            id = "tmcel",
            name = "Tmcel",
            country = "Moçambique",
            mccMncHints = listOf("64301", "64302", "tmcel", "mcel", "tcm"),
        ),
    )

    fun matchCarrierId(operatorName: String?, mccMnc: String?): String? {
        val nameLower = operatorName.orEmpty().lowercase()
        val code = mccMnc.orEmpty().trim()
        return mozambiqueCarriers.firstOrNull { profile ->
            profile.mccMncHints.any { hint ->
                code == hint || (nameLower.isNotBlank() && nameLower.contains(hint))
            }
        }?.id
    }
}
