package org.ymyu.thirtySecondsMC.config

import org.ymyu.thirtySecondsMC.ThirtySecondsMC
import org.ymyu.thirtySecondsMC.model.Role
import java.util.EnumMap
import java.util.Locale

/** config.yml 的类型化视图，读取时自动限制到安全范围。 */
class ConfigManager(private val plugin: ThirtySecondsMC) {
    var language: String = "zh_cn"; private set
    var scavengeTimeSeconds: Int = 30; private set
    val gridSize: Int = 54
    var supplySpots: Int = 10; private set
    var refreshTicks: Int = 80; private set
    var bagSize: Int = 4; private set
    var refillPoints: Boolean = true; private set
    var fullGearEnabled: Boolean = true; private set
    var fullGearRequirePermission: Boolean = false; private set
    val fullGearItems: MutableMap<String, Int> = linkedMapOf()
    var startDay: Int = 1; private set
    var eventsPerDay: Int = 2; private set
    var randomEventsPerDay: Boolean = true; private set
    var eventsPerDayMin: Int = 1; private set
    var eventsPerDayMax: Int = 3; private set
    var foodItem: String = "soup"; private set
    var waterItem: String = "water"; private set
    var foodRestore: Int = 45; private set
    var waterRestore: Int = 50; private set
    var hungerDecay: Int = 18; private set
    var thirstDecay: Int = 24; private set
    var starvationDamage: Int = 10; private set
    var dehydrationDamage: Int = 16; private set
    var sickDamage: Int = 4; private set
    var hurtDamage: Int = 3; private set
    var sanityDecay: Int = 2; private set
    var crazyThreshold: Int = 20; private set
    var crazyRecoverThreshold: Int = 35; private set
    var hungerSickThreshold: Int = 25; private set
    var thirstSickThreshold: Int = 25; private set
    var hungerSickChance: Int = 18; private set
    var thirstSickChance: Int = 24; private set
    var naturalRegen: Int = 2; private set
    var sanityFromRation: Int = 0; private set
    var expeditionMaxSupplies: Int = 3; private set
    var expeditionBaseChance: Double = 0.55; private set
    var expeditionMinChance: Double = 0.15; private set
    var expeditionMaxChance: Double = 0.95; private set
    var expeditionRoleBonus: Map<Role, Double> = defaultRoleBonus(); private set
    var expeditionRewardMin: Int = 1; private set
    var expeditionRewardMax: Int = 2; private set
    val expeditionRewards: MutableMap<String, Double> = linkedMapOf()
    var failureHurtWeight: Int = 50; private set
    var failureSickWeight: Int = 20; private set
    var failureMissingWeight: Int = 20; private set
    var failureDeadWeight: Int = 10; private set
    var expeditionFailureHealth: Int = 20; private set
    var expeditionTiredHunger: Int = 10; private set
    var expeditionTiredThirst: Int = 10; private set
    var bookLineWidth: Int = 36; private set
    var bookLinesPerPage: Int = 13; private set
    var bookMaxCharsPerPage: Int = 250; private set
    var bookMaxPagesPerVolume: Int = 80; private set
    var bookMaxEventPages: Int = 50; private set
    var autosaveSeconds: Int = 60; private set

    init { reload() }

    fun reload() {
        plugin.reloadConfig()
        val c = plugin.config
        language = c.getString("lang", c.getString("language", "zh_cn"))!!.lowercase(Locale.ROOT)
        scavengeTimeSeconds = c.getInt("scavenge.time_seconds", 30).coerceIn(3, 300)
        supplySpots = c.getInt("scavenge.supply_spots", 10).coerceIn(6, 20)
        refreshTicks = c.getInt("scavenge.refresh_ticks", 80).coerceIn(20, 200)
        bagSize = c.getInt("scavenge.bag_size", 4).coerceIn(4, 9)
        refillPoints = c.getBoolean("scavenge.refill_points", true)
        fullGearEnabled = c.getBoolean("full_gear.enabled", true)
        fullGearRequirePermission = c.getBoolean("full_gear.require_permission", false)
        fullGearItems.clear()
        c.getConfigurationSection("full_gear.items")?.getKeys(false)?.forEach { key ->
            val count = c.getInt("full_gear.items.$key", 0)
            if (count > 0) fullGearItems[key] = count
        }
        if (fullGearItems.isEmpty()) defaultFullGear().forEach { (k, v) -> fullGearItems[k] = v }
        startDay = maxOf(1, c.getInt("shelter.start_day", 1))
        eventsPerDay = c.getInt("shelter.events_per_day", 2).coerceIn(1, 8)
        randomEventsPerDay = c.getBoolean("shelter.events_per_day_random", true)
        eventsPerDayMin = c.getInt("shelter.events_per_day_min", 1).coerceIn(1, 8)
        eventsPerDayMax = c.getInt("shelter.events_per_day_max", 3).coerceIn(eventsPerDayMin, 8)
        foodItem = c.getString("shelter.food_item", "soup")!!
        waterItem = c.getString("shelter.water_item", "water")!!
        foodRestore = c.getInt("shelter.food_restore", 45).coerceIn(0, 100)
        waterRestore = c.getInt("shelter.water_restore", 50).coerceIn(0, 100)
        hungerDecay = c.getInt("shelter.hunger_decay", 18).coerceIn(0, 100)
        thirstDecay = c.getInt("shelter.thirst_decay", 24).coerceIn(0, 100)
        starvationDamage = c.getInt("shelter.starvation_damage", 10).coerceIn(0, 100)
        dehydrationDamage = c.getInt("shelter.dehydration_damage", 16).coerceIn(0, 100)
        sickDamage = c.getInt("shelter.sick_damage", 4).coerceIn(0, 100)
        hurtDamage = c.getInt("shelter.hurt_damage", 3).coerceIn(0, 100)
        sanityDecay = c.getInt("shelter.sanity_decay", 2).coerceIn(0, 100)
        crazyThreshold = c.getInt("shelter.crazy_threshold", 20).coerceIn(1, 100)
        crazyRecoverThreshold = c.getInt("shelter.crazy_recover_threshold", 35).coerceIn(crazyThreshold, 100)
        hungerSickThreshold = c.getInt("shelter.hunger_sick_threshold", 25).coerceIn(0, 100)
        thirstSickThreshold = c.getInt("shelter.thirst_sick_threshold", 25).coerceIn(0, 100)
        hungerSickChance = c.getInt("shelter.hunger_sick_chance", 18).coerceIn(0, 100)
        thirstSickChance = c.getInt("shelter.thirst_sick_chance", 24).coerceIn(0, 100)
        naturalRegen = c.getInt("shelter.natural_regen", 2).coerceIn(0, 100)
        sanityFromRation = c.getInt("shelter.sanity_from_ration", 0).coerceIn(0, 100)
        expeditionMaxSupplies = c.getInt("expedition.max_supplies", 3).coerceIn(0, 9)
        expeditionBaseChance = c.getDouble("expedition.base_success_chance", 0.55).coerceIn(0.0, 1.0)
        expeditionMinChance = c.getDouble("expedition.min_chance", 0.15).coerceIn(0.0, 1.0)
        expeditionMaxChance = c.getDouble("expedition.max_chance", 0.95).coerceIn(expeditionMinChance, 1.0)
        val roleBonus = defaultRoleBonus()
        c.getConfigurationSection("expedition.role_bonus")?.let { section ->
            Role.values().forEach { role ->
                if (section.contains(role.id)) roleBonus[role] = section.getDouble(role.id, roleBonus[role] ?: 0.0).coerceIn(-1.0, 1.0)
            }
        }
        expeditionRoleBonus = roleBonus
        expeditionRewardMin = c.getInt("expedition.reward_min", 1).coerceIn(1, 6)
        expeditionRewardMax = c.getInt("expedition.reward_max", 2).coerceIn(expeditionRewardMin, 8)
        expeditionRewards.clear()
        c.getConfigurationSection("expedition.rewards")?.getKeys(false)?.forEach { key ->
            val weight = c.getDouble("expedition.rewards.$key", 0.0)
            if (weight > 0) expeditionRewards[key] = weight
        }
        failureHurtWeight = c.getInt("expedition.failure_weights.hurt", 50).coerceAtLeast(0)
        failureSickWeight = c.getInt("expedition.failure_weights.sick", 20).coerceAtLeast(0)
        failureMissingWeight = c.getInt("expedition.failure_weights.missing", 20).coerceAtLeast(0)
        failureDeadWeight = c.getInt("expedition.failure_weights.dead", 10).coerceAtLeast(0)
        expeditionFailureHealth = c.getInt("expedition.failure_health_loss", 20).coerceIn(0, 100)
        expeditionTiredHunger = c.getInt("expedition.tired_hunger", 10).coerceIn(0, 100)
        expeditionTiredThirst = c.getInt("expedition.tired_thirst", 10).coerceIn(0, 100)
        bookLineWidth = c.getInt("book.line_width", 36).coerceIn(8, 60)
        bookLinesPerPage = c.getInt("book.lines_per_page", 13).coerceIn(4, 20)
        bookMaxCharsPerPage = c.getInt("book.max_chars_per_page", 250).coerceIn(50, 1000)
        bookMaxPagesPerVolume = c.getInt("book.max_pages_per_volume", 80).coerceIn(10, 99)
        bookMaxEventPages = c.getInt("book.max_event_pages", 50).coerceIn(1, 99)
        autosaveSeconds = c.getInt("autosave_seconds", 60).coerceIn(10, 3600)
    }

    private fun defaultRoleBonus(): MutableMap<Role, Double> {
        val map: EnumMap<Role, Double> = EnumMap(Role::class.java)
        map[Role.DAD] = 0.08; map[Role.MOM] = 0.05; map[Role.DAUGHTER] = -0.04; map[Role.SON] = -0.08
        return map
    }

    private fun defaultFullGear(): Map<String, Int> = linkedMapOf(
        "soup" to 80, "water" to 80, "firstaid" to 3, "bandage" to 4, "radio" to 1, "map" to 1,
        "torch" to 1, "gasmask" to 1, "gun" to 1, "ammo" to 6, "axe" to 1, "spray" to 2,
        "harmonica" to 1, "handbook" to 1, "cards" to 1, "checkers" to 1, "padlock" to 1,
        "suitcase" to 1, "coffee" to 2, "cat_food" to 1, "teddy_bear" to 1, "photo_album" to 1, "old_tv" to 1
    )
}
