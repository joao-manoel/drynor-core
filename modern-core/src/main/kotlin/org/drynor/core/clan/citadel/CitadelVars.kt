package org.drynor.core.clan.citadel

import org.drynor.core.gameval.gen.Varbitclan
import org.drynor.core.gameval.gen.Varclan

internal class BuildingVars(val tier: Int, val down: Int, val dilapidated: Int, val debt: Int, val partPay: List<Int>)

internal class PlotVars(
    val type: Int,
    val tier: Int,
    val down: Int,
    val dilapidated: Int,
    val debt: Int,
    val destination: Int,
    val partPay: List<Int>,
)

internal class CustomSlotVars(
    val type: Int,
    val tier: Int,
    val hotspot: Int,
    val multi: Int,
    val reset: Int,
    val options: List<Int>,
    val destination: Int,
    val partPay: List<Int>,
)

internal class CustomisationVars(
    val destination: CitadelDestination,
    val type: Int,
    val tier: Int,
    val hotspot: Int,
    val multi: Int,
    val resourceId: Int,
    val options: List<Int>,
)

internal object CitadelVars {

    val KEEP = BuildingVars(
        tier = Varbitclan.clan_stronghold_tier,
        down = Varbitclan.clan_stronghold_down,
        dilapidated = Varbitclan.clan_stronghold_upkeep,
        debt = Varbitclan.clan_stronghold_debt,
        partPay = listOf(
            Varclan.clan_stronghold_partpay_timber, Varclan.clan_stronghold_partpay_stone, Varclan.clan_stronghold_partpay_bars,
            Varclan.clan_stronghold_partpay_rations, Varclan.clan_stronghold_partpay_cloth, Varclan.clan_stronghold_partpay_precious_bars,
        ),
    )

    val STOREHOUSE = BuildingVars(
        tier = Varbitclan.clan_stronghold_storehouse_tier,
        down = Varbitclan.clan_stronghold_storehouse_down,
        dilapidated = Varbitclan.clan_stronghold_storehouse_upkeep,
        debt = Varbitclan.clan_stronghold_storehouse_debt,
        partPay = listOf(
            Varclan.clan_stronghold_storehouse_partpay_timber, Varclan.clan_stronghold_storehouse_partpay_stone,
            Varclan.clan_stronghold_storehouse_partpay_bars, Varclan.clan_stronghold_storehouse_partpay_rations,
            Varclan.clan_stronghold_storehouse_partpay_cloth, Varclan.clan_stronghold_storehouse_partpay_precious_bars,
        ),
    )

    val BATTLEFIELD = BuildingVars(
        tier = Varbitclan.clan_stronghold_gamesmaster_tier,
        down = Varbitclan.clan_stronghold_gamesmaster_down,
        dilapidated = Varbitclan.clan_stronghold_gamesmaster_upkeep,
        debt = Varbitclan.clan_stronghold_gamesmaster_debt,
        partPay = listOf(
            Varclan.clan_stronghold_gamesmaster_partpay_timber, Varclan.clan_stronghold_gamesmaster_partpay_stone,
            Varclan.clan_stronghold_gamesmaster_partpay_bars, Varclan.clan_stronghold_gamesmaster_partpay_rations,
            Varclan.clan_stronghold_gamesmaster_partpay_cloth, Varclan.clan_stronghold_gamesmaster_partpay_precious_bars,
        ),
    )

    val PLOTS = listOf(
        PlotVars(
            type = Varbitclan.clan_stronghold_plot_1_type,
            tier = Varbitclan.clan_stronghold_plot_1_tier,
            down = Varbitclan.clan_stronghold_plot_1_down,
            dilapidated = Varbitclan.clan_stronghold_plot_1_upkeep,
            debt = Varbitclan.clan_stronghold_plot_1_debt,
            destination = Varbitclan.clan_stronghold_main_skillplot_1_destination_plot_varclan,
            partPay = listOf(
                Varclan.clan_stronghold_plot_1_partpay_timber, Varclan.clan_stronghold_plot_1_partpay_stone,
                Varclan.clan_stronghold_plot_1_partpay_bars, Varclan.clan_stronghold_plot_1_partpay_rations,
                Varclan.clan_stronghold_plot_1_partpay_cloth, Varclan.clan_stronghold_plot_1_partpay_precious_bars,
            ),
        ),
        PlotVars(
            type = Varbitclan.clan_stronghold_plot_2_type,
            tier = Varbitclan.clan_stronghold_plot_2_tier,
            down = Varbitclan.clan_stronghold_plot_2_down,
            dilapidated = Varbitclan.clan_stronghold_plot_2_upkeep,
            debt = Varbitclan.clan_stronghold_plot_2_debt,
            destination = Varbitclan.clan_stronghold_main_skillplot_2_destination_plot_varclan,
            partPay = listOf(
                Varclan.clan_stronghold_plot_2_partpay_timber, Varclan.clan_stronghold_plot_2_partpay_stone,
                Varclan.clan_stronghold_plot_2_partpay_bars, Varclan.clan_stronghold_plot_2_partpay_rations,
                Varclan.clan_stronghold_plot_2_partpay_cloth, Varclan.clan_stronghold_plot_2_partpay_precious_bars,
            ),
        ),
        PlotVars(
            type = Varbitclan.clan_stronghold_plot_3_type,
            tier = Varbitclan.clan_stronghold_plot_3_tier,
            down = Varbitclan.clan_stronghold_plot_3_down,
            dilapidated = Varbitclan.clan_stronghold_plot_3_upkeep,
            debt = Varbitclan.clan_stronghold_plot_3_debt,
            destination = Varbitclan.clan_stronghold_main_skillplot_3_destination_plot_varclan,
            partPay = listOf(
                Varclan.clan_stronghold_plot_3_partpay_timber, Varclan.clan_stronghold_plot_3_partpay_stone,
                Varclan.clan_stronghold_plot_3_partpay_bars, Varclan.clan_stronghold_plot_3_partpay_rations,
                Varclan.clan_stronghold_plot_3_partpay_cloth, Varclan.clan_stronghold_plot_3_partpay_precious_bars,
            ),
        ),
        PlotVars(
            type = Varbitclan.clan_stronghold_plot_4_type,
            tier = Varbitclan.clan_stronghold_plot_4_tier,
            down = Varbitclan.clan_stronghold_plot_4_down,
            dilapidated = Varbitclan.clan_stronghold_plot_4_upkeep,
            debt = Varbitclan.clan_stronghold_plot_4_debt,
            destination = Varbitclan.clan_stronghold_main_skillplot_4_destination_plot_varclan,
            partPay = listOf(
                Varclan.clan_stronghold_plot_4_partpay_timber, Varclan.clan_stronghold_plot_4_partpay_stone,
                Varclan.clan_stronghold_plot_4_partpay_bars, Varclan.clan_stronghold_plot_4_partpay_rations,
                Varclan.clan_stronghold_plot_4_partpay_cloth, Varclan.clan_stronghold_plot_4_partpay_precious_bars,
            ),
        ),
        PlotVars(
            type = Varbitclan.clan_stronghold_plot_5_type,
            tier = Varbitclan.clan_stronghold_plot_5_tier,
            down = Varbitclan.clan_stronghold_plot_5_down,
            dilapidated = Varbitclan.clan_stronghold_plot_5_upkeep,
            debt = Varbitclan.clan_stronghold_plot_5_debt,
            destination = Varbitclan.clan_stronghold_main_skillplot_5_destination_plot_varclan,
            partPay = listOf(
                Varclan.clan_stronghold_plot_5_partpay_timber, Varclan.clan_stronghold_plot_5_partpay_stone,
                Varclan.clan_stronghold_plot_5_partpay_bars, Varclan.clan_stronghold_plot_5_partpay_rations,
                Varclan.clan_stronghold_plot_5_partpay_cloth, Varclan.clan_stronghold_plot_5_partpay_precious_bars,
            ),
        ),
        PlotVars(
            type = Varbitclan.clan_stronghold_plot_6_type,
            tier = Varbitclan.clan_stronghold_plot_6_tier,
            down = Varbitclan.clan_stronghold_plot_6_down,
            dilapidated = Varbitclan.clan_stronghold_plot_6_upkeep,
            debt = Varbitclan.clan_stronghold_plot_6_debt,
            destination = Varbitclan.clan_stronghold_main_skillplot_6_destination_plot_varclan,
            partPay = listOf(
                Varclan.clan_stronghold_plot_6_partpay_timber, Varclan.clan_stronghold_plot_6_partpay_stone,
                Varclan.clan_stronghold_plot_6_partpay_bars, Varclan.clan_stronghold_plot_6_partpay_rations,
                Varclan.clan_stronghold_plot_6_partpay_cloth, Varclan.clan_stronghold_plot_6_partpay_precious_bars,
            ),
        ),
        PlotVars(
            type = Varbitclan.clan_stronghold_plot_7_type,
            tier = Varbitclan.clan_stronghold_plot_7_tier,
            down = Varbitclan.clan_stronghold_plot_7_down,
            dilapidated = Varbitclan.clan_stronghold_plot_7_upkeep,
            debt = Varbitclan.clan_stronghold_plot_7_debt,
            destination = Varbitclan.clan_stronghold_main_skillplot_7_destination_plot_varclan,
            partPay = listOf(
                Varclan.clan_stronghold_plot_7_partpay_timber, Varclan.clan_stronghold_plot_7_partpay_stone,
                Varclan.clan_stronghold_plot_7_partpay_bars, Varclan.clan_stronghold_plot_7_partpay_rations,
                Varclan.clan_stronghold_plot_7_partpay_cloth, Varclan.clan_stronghold_plot_7_partpay_precious_bars,
            ),
        ),
        PlotVars(
            type = Varbitclan.clan_stronghold_plot_8_type,
            tier = Varbitclan.clan_stronghold_plot_8_tier,
            down = Varbitclan.clan_stronghold_plot_8_down,
            dilapidated = Varbitclan.clan_stronghold_plot_8_upkeep,
            debt = Varbitclan.clan_stronghold_plot_8_debt,
            destination = Varbitclan.clan_stronghold_main_skillplot_8_destination_plot_varclan,
            partPay = listOf(
                Varclan.clan_stronghold_plot_8_partpay_timber, Varclan.clan_stronghold_plot_8_partpay_stone,
                Varclan.clan_stronghold_plot_8_partpay_bars, Varclan.clan_stronghold_plot_8_partpay_rations,
                Varclan.clan_stronghold_plot_8_partpay_cloth, Varclan.clan_stronghold_plot_8_partpay_precious_bars,
            ),
        ),
        PlotVars(
            type = Varbitclan.clan_stronghold_plot_9_type,
            tier = Varbitclan.clan_stronghold_plot_9_tier,
            down = Varbitclan.clan_stronghold_plot_9_down,
            dilapidated = Varbitclan.clan_stronghold_plot_9_upkeep,
            debt = Varbitclan.clan_stronghold_plot_9_debt,
            destination = Varbitclan.clan_stronghold_main_skillplot_9_destination_plot_varclan,
            partPay = listOf(
                Varclan.clan_stronghold_plot_9_partpay_timber, Varclan.clan_stronghold_plot_9_partpay_stone,
                Varclan.clan_stronghold_plot_9_partpay_bars, Varclan.clan_stronghold_plot_9_partpay_rations,
                Varclan.clan_stronghold_plot_9_partpay_cloth, Varclan.clan_stronghold_plot_9_partpay_precious_bars,
            ),
        ),
        PlotVars(
            type = Varbitclan.clan_stronghold_plot_10_type,
            tier = Varbitclan.clan_stronghold_plot_10_tier,
            down = Varbitclan.clan_stronghold_plot_10_down,
            dilapidated = Varbitclan.clan_stronghold_plot_10_upkeep,
            debt = Varbitclan.clan_stronghold_plot_10_debt,
            destination = Varbitclan.clan_stronghold_main_skillplot_10_destination_plot_varclan,
            partPay = listOf(
                Varclan.clan_stronghold_plot_10_partpay_timber, Varclan.clan_stronghold_plot_10_partpay_stone,
                Varclan.clan_stronghold_plot_10_partpay_bars, Varclan.clan_stronghold_plot_10_partpay_rations,
                Varclan.clan_stronghold_plot_10_partpay_cloth, Varclan.clan_stronghold_plot_10_partpay_precious_bars,
            ),
        ),
        PlotVars(
            type = Varbitclan.clan_stronghold_plot_11_type,
            tier = Varbitclan.clan_stronghold_plot_11_tier,
            down = Varbitclan.clan_stronghold_plot_11_down,
            dilapidated = Varbitclan.clan_stronghold_plot_11_upkeep,
            debt = Varbitclan.clan_stronghold_plot_11_debt,
            destination = Varbitclan.clan_stronghold_main_skillplot_11_destination_plot_varclan,
            partPay = listOf(
                Varclan.clan_stronghold_plot_11_partpay_timber, Varclan.clan_stronghold_plot_11_partpay_stone,
                Varclan.clan_stronghold_plot_11_partpay_bars, Varclan.clan_stronghold_plot_11_partpay_rations,
                Varclan.clan_stronghold_plot_11_partpay_cloth, Varclan.clan_stronghold_plot_11_partpay_precious_bars,
            ),
        ),
        PlotVars(
            type = Varbitclan.clan_stronghold_plot_12_type,
            tier = Varbitclan.clan_stronghold_plot_12_tier,
            down = Varbitclan.clan_stronghold_plot_12_down,
            dilapidated = Varbitclan.clan_stronghold_plot_12_upkeep,
            debt = Varbitclan.clan_stronghold_plot_12_debt,
            destination = Varbitclan.clan_stronghold_main_skillplot_12_destination_plot_varclan,
            partPay = listOf(
                Varclan.clan_stronghold_plot_12_partpay_timber, Varclan.clan_stronghold_plot_12_partpay_stone,
                Varclan.clan_stronghold_plot_12_partpay_bars, Varclan.clan_stronghold_plot_12_partpay_rations,
                Varclan.clan_stronghold_plot_12_partpay_cloth, Varclan.clan_stronghold_plot_12_partpay_precious_bars,
            ),
        ),
    )

    val CUSTOM_SLOTS = listOf(
        CustomSlotVars(
            type = Varbitclan.clan_custom_slot_1_type_varclan,
            tier = Varbitclan.clan_custom_slot_1_tier_varclan,
            hotspot = Varbitclan.clan_custom_slot_1_hotspot_varclan,
            multi = Varbitclan.clan_custom_slot_1_multi_varclan,
            reset = Varbitclan.clan_custom_slot_1_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_slot_1_options1_varclan, Varbitclan.clan_custom_slot_1_options2_varclan,
                Varbitclan.clan_custom_slot_1_options3_varclan,
            ),
            destination = Varbitclan.clan_custom_slot_1_destination_id_varclan,
            partPay = listOf(
                Varclan.clan_custom_slot_1_partpay_timber_varclan, Varclan.clan_custom_slot_1_partpay_stone_varclan,
                Varclan.clan_custom_slot_1_partpay_bars_varclan, Varclan.clan_custom_slot_1_partpay_rations_varclan,
                Varclan.clan_custom_slot_1_partpay_cloth_varclan, Varclan.clan_custom_slot_1_partpay_precious_bars_varclan,
            ),
        ),
        CustomSlotVars(
            type = Varbitclan.clan_custom_slot_2_type_varclan,
            tier = Varbitclan.clan_custom_slot_2_tier_varclan,
            hotspot = Varbitclan.clan_custom_slot_2_hotspot_varclan,
            multi = Varbitclan.clan_custom_slot_2_multi_varclan,
            reset = Varbitclan.clan_custom_slot_2_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_slot_2_options1_varclan, Varbitclan.clan_custom_slot_2_options2_varclan,
                Varbitclan.clan_custom_slot_2_options3_varclan,
            ),
            destination = Varbitclan.clan_custom_slot_2_destination_id_varclan,
            partPay = listOf(
                Varclan.clan_custom_slot_2_partpay_timber_varclan, Varclan.clan_custom_slot_2_partpay_stone_varclan,
                Varclan.clan_custom_slot_2_partpay_bars_varclan, Varclan.clan_custom_slot_2_partpay_rations_varclan,
                Varclan.clan_custom_slot_2_partpay_cloth_varclan, Varclan.clan_custom_slot_2_partpay_precious_bars_varclan,
            ),
        ),
        CustomSlotVars(
            type = Varbitclan.clan_custom_slot_3_type_varclan,
            tier = Varbitclan.clan_custom_slot_3_tier_varclan,
            hotspot = Varbitclan.clan_custom_slot_3_hotspot_varclan,
            multi = Varbitclan.clan_custom_slot_3_multi_varclan,
            reset = Varbitclan.clan_custom_slot_3_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_slot_3_options1_varclan, Varbitclan.clan_custom_slot_3_options2_varclan,
                Varbitclan.clan_custom_slot_3_options3_varclan,
            ),
            destination = Varbitclan.clan_custom_slot_3_destination_id_varclan,
            partPay = listOf(
                Varclan.clan_custom_slot_3_partpay_timber_varclan, Varclan.clan_custom_slot_3_partpay_stone_varclan,
                Varclan.clan_custom_slot_3_partpay_bars_varclan, Varclan.clan_custom_slot_3_partpay_rations_varclan,
                Varclan.clan_custom_slot_3_partpay_cloth_varclan, Varclan.clan_custom_slot_3_partpay_precious_bars_varclan,
            ),
        ),
    )

    val CUSTOMISATIONS = listOf(
        CustomisationVars(
            destination = CitadelDestination.PLANT,
            type = Varbitclan.clan_custom_blanket_plant_type_varclan,
            tier = Varbitclan.clan_custom_blanket_plant_tier_varclan,
            hotspot = Varbitclan.clan_custom_blanket_plant_hotspot_varclan,
            multi = Varbitclan.clan_custom_blanket_plant_multi_varclan,
            resourceId = Varbitclan.clan_custom_blanket_plant_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_blanket_plant_options1_varclan, Varbitclan.clan_custom_blanket_plant_options2_varclan,
                Varbitclan.clan_custom_blanket_plant_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.KEEP_FLAG,
            type = Varbitclan.clan_custom_blanket_keep_flag_type_varclan,
            tier = Varbitclan.clan_custom_blanket_keep_flag_tier_varclan,
            hotspot = Varbitclan.clan_custom_blanket_keep_flag_hotspot_varclan,
            multi = Varbitclan.clan_custom_blanket_keep_flag_multi_varclan,
            resourceId = Varbitclan.clan_custom_blanket_keep_flag_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_blanket_keep_flag_options1_varclan, Varbitclan.clan_custom_blanket_keep_flag_options2_varclan,
                Varbitclan.clan_custom_blanket_keep_flag_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.PARTY_CHAIR,
            type = Varbitclan.clan_custom_blanket_party_chair_type_varclan,
            tier = Varbitclan.clan_custom_blanket_party_chair_tier_varclan,
            hotspot = Varbitclan.clan_custom_blanket_party_chair_hotspot_varclan,
            multi = Varbitclan.clan_custom_blanket_party_chair_multi_varclan,
            resourceId = Varbitclan.clan_custom_blanket_party_chair_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_blanket_party_chair_options1_varclan, Varbitclan.clan_custom_blanket_party_chair_options2_varclan,
                Varbitclan.clan_custom_blanket_party_chair_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.PARTY_TABLE,
            type = Varbitclan.clan_custom_blanket_party_table_type_varclan,
            tier = Varbitclan.clan_custom_blanket_party_table_tier_varclan,
            hotspot = Varbitclan.clan_custom_blanket_party_table_hotspot_varclan,
            multi = Varbitclan.clan_custom_blanket_party_table_multi_varclan,
            resourceId = Varbitclan.clan_custom_blanket_party_table_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_blanket_party_table_options1_varclan, Varbitclan.clan_custom_blanket_party_table_options2_varclan,
                Varbitclan.clan_custom_blanket_party_table_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.SUNDIAL,
            type = Varbitclan.clan_custom_blanket_sundial_type_varclan,
            tier = Varbitclan.clan_custom_blanket_sundial_tier_varclan,
            hotspot = Varbitclan.clan_custom_blanket_sundial_hotspot_varclan,
            multi = Varbitclan.clan_custom_blanket_sundial_multi_varclan,
            resourceId = Varbitclan.clan_custom_blanket_sundial_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_blanket_sundial_options1_varclan, Varbitclan.clan_custom_blanket_sundial_options2_varclan,
                Varbitclan.clan_custom_blanket_sundial_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.FLAG,
            type = Varbitclan.clan_custom_blanket_flag_type_varclan,
            tier = Varbitclan.clan_custom_blanket_flag_tier_varclan,
            hotspot = Varbitclan.clan_custom_blanket_flag_hotspot_varclan,
            multi = Varbitclan.clan_custom_blanket_flag_multi_varclan,
            resourceId = Varbitclan.clan_custom_blanket_flag_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_blanket_flag_options1_varclan, Varbitclan.clan_custom_blanket_flag_options2_varclan,
                Varbitclan.clan_custom_blanket_flag_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.KEEP_FIRE,
            type = Varbitclan.clan_custom_blanket_keep_fire_type_varclan,
            tier = Varbitclan.clan_custom_blanket_keep_fire_tier_varclan,
            hotspot = Varbitclan.clan_custom_blanket_keep_fire_hotspot_varclan,
            multi = Varbitclan.clan_custom_blanket_keep_fire_multi_varclan,
            resourceId = Varbitclan.clan_custom_blanket_keep_fire_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_blanket_keep_fire_options1_varclan, Varbitclan.clan_custom_blanket_keep_fire_options2_varclan,
                Varbitclan.clan_custom_blanket_keep_fire_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.TAPESTRY,
            type = Varbitclan.clan_custom_blanket_tapestry_type_varclan,
            tier = Varbitclan.clan_custom_blanket_tapestry_tier_varclan,
            hotspot = Varbitclan.clan_custom_blanket_tapestry_hotspot_varclan,
            multi = Varbitclan.clan_custom_blanket_tapestry_multi_varclan,
            resourceId = Varbitclan.clan_custom_blanket_tapestry_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_blanket_tapestry_options1_varclan, Varbitclan.clan_custom_blanket_tapestry_options2_varclan,
                Varbitclan.clan_custom_blanket_tapestry_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.BANNERS,
            type = Varbitclan.clan_custom_blanket_banners_type_varclan,
            tier = Varbitclan.clan_custom_blanket_banners_tier_varclan,
            hotspot = Varbitclan.clan_custom_blanket_banners_hotspot_varclan,
            multi = Varbitclan.clan_custom_blanket_banners_multi_varclan,
            resourceId = Varbitclan.clan_custom_blanket_banners_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_blanket_banners_options1_varclan, Varbitclan.clan_custom_blanket_banners_options2_varclan,
                Varbitclan.clan_custom_blanket_banners_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.SHIELDS,
            type = Varbitclan.clan_custom_blanket_shields_type_varclan,
            tier = Varbitclan.clan_custom_blanket_shields_tier_varclan,
            hotspot = Varbitclan.clan_custom_blanket_shields_hotspot_varclan,
            multi = Varbitclan.clan_custom_blanket_shields_multi_varclan,
            resourceId = Varbitclan.clan_custom_blanket_shields_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_blanket_shields_options1_varclan, Varbitclan.clan_custom_blanket_shields_options2_varclan,
                Varbitclan.clan_custom_blanket_shields_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.KEEP_GROUND_FLOOR_WINDOWS,
            type = Varbitclan.clan_custom_blanket_keep_0_windows_type_varclan,
            tier = Varbitclan.clan_custom_blanket_keep_0_windows_tier_varclan,
            hotspot = Varbitclan.clan_custom_blanket_keep_0_windows_hotspot_varclan,
            multi = Varbitclan.clan_custom_blanket_keep_0_windows_multi_varclan,
            resourceId = Varbitclan.clan_custom_blanket_keep_0_windows_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_blanket_keep_0_windows_options1_varclan,
                Varbitclan.clan_custom_blanket_keep_0_windows_options2_varclan,
                Varbitclan.clan_custom_blanket_keep_0_windows_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.KEEP_FIRST_FLOOR_WINDOWS,
            type = Varbitclan.clan_custom_blanket_keep_1_windows_type_varclan,
            tier = Varbitclan.clan_custom_blanket_keep_1_windows_tier_varclan,
            hotspot = Varbitclan.clan_custom_blanket_keep_1_windows_hotspot_varclan,
            multi = Varbitclan.clan_custom_blanket_keep_1_windows_multi_varclan,
            resourceId = Varbitclan.clan_custom_blanket_keep_1_windows_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_blanket_keep_1_windows_options1_varclan,
                Varbitclan.clan_custom_blanket_keep_1_windows_options2_varclan,
                Varbitclan.clan_custom_blanket_keep_1_windows_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.KEEP_DOORS,
            type = Varbitclan.clan_custom_blanket_keep_0_doors_type_varclan,
            tier = Varbitclan.clan_custom_blanket_keep_0_doors_tier_varclan,
            hotspot = Varbitclan.clan_custom_blanket_keep_0_doors_hotspot_varclan,
            multi = Varbitclan.clan_custom_blanket_keep_0_doors_multi_varclan,
            resourceId = Varbitclan.clan_custom_blanket_keep_0_doors_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_blanket_keep_0_doors_options1_varclan, Varbitclan.clan_custom_blanket_keep_0_doors_options2_varclan,
                Varbitclan.clan_custom_blanket_keep_0_doors_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.KEEP_WALL_PATTERN,
            type = Varbitclan.clan_custom_blanket_keep_0_patterns_type_varclan,
            tier = Varbitclan.clan_custom_blanket_keep_0_patterns_tier_varclan,
            hotspot = Varbitclan.clan_custom_blanket_keep_0_patterns_hotspot_varclan,
            multi = Varbitclan.clan_custom_blanket_keep_0_patterns_multi_varclan,
            resourceId = Varbitclan.clan_custom_blanket_keep_0_patterns_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_blanket_keep_0_patterns_options1_varclan,
                Varbitclan.clan_custom_blanket_keep_0_patterns_options2_varclan,
                Varbitclan.clan_custom_blanket_keep_0_patterns_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_2X2_1,
            type = Varbitclan.clan_custom_hotspot_2x2_1_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_2x2_1_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_2x2_1_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_2x2_1_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_2x2_1_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_2x2_1_options1_varclan, Varbitclan.clan_custom_hotspot_2x2_1_options2_varclan,
                Varbitclan.clan_custom_hotspot_2x2_1_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_2X2_2,
            type = Varbitclan.clan_custom_hotspot_2x2_2_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_2x2_2_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_2x2_2_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_2x2_2_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_2x2_2_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_2x2_2_options1_varclan, Varbitclan.clan_custom_hotspot_2x2_2_options2_varclan,
                Varbitclan.clan_custom_hotspot_2x2_2_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_2X2_3,
            type = Varbitclan.clan_custom_hotspot_2x2_3_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_2x2_3_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_2x2_3_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_2x2_3_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_2x2_3_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_2x2_3_options1_varclan, Varbitclan.clan_custom_hotspot_2x2_3_options2_varclan,
                Varbitclan.clan_custom_hotspot_2x2_3_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_2X2_4,
            type = Varbitclan.clan_custom_hotspot_2x2_4_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_2x2_4_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_2x2_4_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_2x2_4_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_2x2_4_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_2x2_4_options1_varclan, Varbitclan.clan_custom_hotspot_2x2_4_options2_varclan,
                Varbitclan.clan_custom_hotspot_2x2_4_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_2X2_5,
            type = Varbitclan.clan_custom_hotspot_2x2_5_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_2x2_5_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_2x2_5_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_2x2_5_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_2x2_5_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_2x2_5_options1_varclan, Varbitclan.clan_custom_hotspot_2x2_5_options2_varclan,
                Varbitclan.clan_custom_hotspot_2x2_5_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_2X2_6,
            type = Varbitclan.clan_custom_hotspot_2x2_6_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_2x2_6_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_2x2_6_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_2x2_6_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_2x2_6_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_2x2_6_options1_varclan, Varbitclan.clan_custom_hotspot_2x2_6_options2_varclan,
                Varbitclan.clan_custom_hotspot_2x2_6_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_2X2_7,
            type = Varbitclan.clan_custom_hotspot_2x2_7_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_2x2_7_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_2x2_7_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_2x2_7_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_2x2_7_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_2x2_7_options1_varclan, Varbitclan.clan_custom_hotspot_2x2_7_options2_varclan,
                Varbitclan.clan_custom_hotspot_2x2_7_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_2X2_8,
            type = Varbitclan.clan_custom_hotspot_2x2_8_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_2x2_8_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_2x2_8_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_2x2_8_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_2x2_8_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_2x2_8_options1_varclan, Varbitclan.clan_custom_hotspot_2x2_8_options2_varclan,
                Varbitclan.clan_custom_hotspot_2x2_8_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_4X4_1,
            type = Varbitclan.clan_custom_hotspot_4x4_1_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_4x4_1_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_4x4_1_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_4x4_1_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_4x4_1_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_4x4_1_options1_varclan, Varbitclan.clan_custom_hotspot_4x4_1_options2_varclan,
                Varbitclan.clan_custom_hotspot_4x4_1_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_4X4_2,
            type = Varbitclan.clan_custom_hotspot_4x4_2_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_4x4_2_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_4x4_2_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_4x4_2_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_4x4_2_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_4x4_2_options1_varclan, Varbitclan.clan_custom_hotspot_4x4_2_options2_varclan,
                Varbitclan.clan_custom_hotspot_4x4_2_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_4X4_3,
            type = Varbitclan.clan_custom_hotspot_4x4_3_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_4x4_3_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_4x4_3_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_4x4_3_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_4x4_3_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_4x4_3_options1_varclan, Varbitclan.clan_custom_hotspot_4x4_3_options2_varclan,
                Varbitclan.clan_custom_hotspot_4x4_3_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_4X4_4,
            type = Varbitclan.clan_custom_hotspot_4x4_4_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_4x4_4_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_4x4_4_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_4x4_4_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_4x4_4_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_4x4_4_options1_varclan, Varbitclan.clan_custom_hotspot_4x4_4_options2_varclan,
                Varbitclan.clan_custom_hotspot_4x4_4_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_4X4_5,
            type = Varbitclan.clan_custom_hotspot_4x4_5_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_4x4_5_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_4x4_5_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_4x4_5_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_4x4_5_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_4x4_5_options1_varclan, Varbitclan.clan_custom_hotspot_4x4_5_options2_varclan,
                Varbitclan.clan_custom_hotspot_4x4_5_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_3X3_1,
            type = Varbitclan.clan_custom_hotspot_3x3_1_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_3x3_1_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_3x3_1_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_3x3_1_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_3x3_1_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_3x3_1_options1_varclan, Varbitclan.clan_custom_hotspot_3x3_1_options2_varclan,
                Varbitclan.clan_custom_hotspot_3x3_1_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_3X3_2,
            type = Varbitclan.clan_custom_hotspot_3x3_2_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_3x3_2_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_3x3_2_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_3x3_2_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_3x3_2_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_3x3_2_options1_varclan, Varbitclan.clan_custom_hotspot_3x3_2_options2_varclan,
                Varbitclan.clan_custom_hotspot_3x3_2_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_3X3_3,
            type = Varbitclan.clan_custom_hotspot_3x3_3_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_3x3_3_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_3x3_3_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_3x3_3_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_3x3_3_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_3x3_3_options1_varclan, Varbitclan.clan_custom_hotspot_3x3_3_options2_varclan,
                Varbitclan.clan_custom_hotspot_3x3_3_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_3X3_4,
            type = Varbitclan.clan_custom_hotspot_3x3_4_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_3x3_4_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_3x3_4_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_3x3_4_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_3x3_4_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_3x3_4_options1_varclan, Varbitclan.clan_custom_hotspot_3x3_4_options2_varclan,
                Varbitclan.clan_custom_hotspot_3x3_4_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_3X3_5,
            type = Varbitclan.clan_custom_hotspot_3x3_5_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_3x3_5_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_3x3_5_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_3x3_5_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_3x3_5_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_3x3_5_options1_varclan, Varbitclan.clan_custom_hotspot_3x3_5_options2_varclan,
                Varbitclan.clan_custom_hotspot_3x3_5_options3_varclan,
            ),
        ),
        CustomisationVars(
            destination = CitadelDestination.HOTSPOT_5X5_1,
            type = Varbitclan.clan_custom_hotspot_5x5_1_type_varclan,
            tier = Varbitclan.clan_custom_hotspot_5x5_1_tier_varclan,
            hotspot = Varbitclan.clan_custom_hotspot_5x5_1_hotspot_varclan,
            multi = Varbitclan.clan_custom_hotspot_5x5_1_multi_varclan,
            resourceId = Varbitclan.clan_custom_hotspot_5x5_1_resource_id_varclan,
            options = listOf(
                Varbitclan.clan_custom_hotspot_5x5_1_options1_varclan, Varbitclan.clan_custom_hotspot_5x5_1_options2_varclan,
                Varbitclan.clan_custom_hotspot_5x5_1_options3_varclan,
            ),
        ),
    )

    val BUILD_QUEUE = listOf(
        Varbitclan.clan_build_priority_1_varclan, Varbitclan.clan_build_priority_2_varclan, Varbitclan.clan_build_priority_3_varclan,
        Varbitclan.clan_build_priority_4_varclan, Varbitclan.clan_build_priority_5_varclan, Varbitclan.clan_build_priority_6_varclan,
        Varbitclan.clan_build_priority_7_varclan, Varbitclan.clan_build_priority_8_varclan, Varbitclan.clan_build_priority_9_varclan,
        Varbitclan.clan_build_priority_10_varclan, Varbitclan.clan_build_priority_11_varclan, Varbitclan.clan_build_priority_12_varclan,
        Varbitclan.clan_build_priority_13_varclan, Varbitclan.clan_build_priority_14_varclan, Varbitclan.clan_build_priority_15_varclan,
        Varbitclan.clan_build_priority_16_varclan, Varbitclan.clan_build_priority_17_varclan, Varbitclan.clan_build_priority_18_varclan,
        Varbitclan.clan_build_priority_19_varclan, Varbitclan.clan_build_priority_20_varclan, Varbitclan.clan_build_priority_21_varclan,
        Varbitclan.clan_build_priority_22_varclan, Varbitclan.clan_build_priority_23_varclan, Varbitclan.clan_build_priority_24_varclan,
        Varbitclan.clan_build_priority_25_varclan, Varbitclan.clan_build_priority_26_varclan, Varbitclan.clan_build_priority_27_varclan,
        Varbitclan.clan_build_priority_28_varclan, Varbitclan.clan_build_priority_29_varclan, Varbitclan.clan_build_priority_30_varclan,
        Varbitclan.clan_build_priority_31_varclan,
    )

    val RESOURCES = listOf(
        Varclan.clan_stronghold_timber, Varclan.clan_stronghold_stone, Varclan.varclan_2726, Varclan.varclan_2727,
        Varclan.clan_stronghold_bars, Varclan.varclan_2729, Varclan.clan_stronghold_precious_bars, Varclan.clan_stronghold_cloth,
        Varclan.clan_stronghold_rations, Varclan.clan_stronghold_minions,
    )

    val GOALS = listOf(
        Varclan.clan_stronghold_timber_goal, Varclan.clan_stronghold_stone_goal, Varclan.clan_stronghold_charcoal_goal,
        Varclan.clan_stronghold_ore_goal, Varclan.clan_stronghold_bars_goal, Varclan.clan_stronghold_precious_ore_goal,
        Varclan.clan_stronghold_precious_bars_goal, Varclan.clan_stronghold_cloth_goal, Varclan.clan_stronghold_rations_goal,
        Varclan.clan_stronghold_minions_goal,
    )

    val PLOT_LOCKS = listOf(
        Varbitclan.clan_skillplot_woodcutting_lock_varclan, Varbitclan.clan_skillplot_mining_stone_lock_varclan,
        Varbitclan.clan_skillplot_mining_ore_lock_varclan, Varbitclan.clan_skillplot_mining_prec_ore_lock_varclan,
        Varbitclan.clan_skillplot_firemaking_lock_varclan, Varbitclan.clan_skillplot_cooking_lock_varclan,
        Varbitclan.clan_skillplot_crafting_lock_varclan, Varbitclan.clan_skillplot_smithing_bars_lock_varclan,
        Varbitclan.clan_skillplot_smithing_prec_bars_lock_varclan, Varbitclan.clan_skillplot_summoning_lock_varclan,
    )
}
