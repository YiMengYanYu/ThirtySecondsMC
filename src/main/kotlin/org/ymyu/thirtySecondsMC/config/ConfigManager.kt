package org.ymyu.thirtySecondsMC.config

import org.ymyu.thirtySecondsMC.ThirtySecondsMC
import org.ymyu.thirtySecondsMC.model.Role
import org.ymyu.thirtySecondsMC.util.ResourceFiles
import java.util.EnumMap
import java.util.Locale

/** config.yml 的类型化视图，读取时自动限制到安全范围。 */
class ConfigManager(private val plugin: ThirtySecondsMC) {
    var language: String = "zh_cn"; private set
    var scavengeTimeSeconds: Int = 30; private set
    val gridSize: Int = 54
    var supplySpots: Int = 31; private set
    var refreshTicks: Int = 80; private set
    var bagSize: Int = 4; private set
    var refillPoints: Boolean = false; private set
    var fixedPool: Boolean = true; private set
    val fixedPoolItems: MutableMap<String, Int> = linkedMapOf()
    var fullGearEnabled: Boolean = true; private set
    var fullGearRequirePermission: Boolean = true; private set
    val fullGearItems: MutableMap<String, Int> = linkedMapOf()
    var startDay: Int = 1; private set
    var eventsPerDay: Int = 2; private set
    var randomEventsPerDay: Boolean = true; private set
    var eventsPerDayMin: Int = 1; private set
    var eventsPerDayMax: Int = 3; private set
    var foodItem: String = "soup"; private set
    var waterItem: String = "water"; private set
    var foodRestore: Int = 10; private set
    var waterRestore: Int = 25; private set
    var hungerDecay: Int = 18; private set
    var thirstDecay: Int = 24; private set
    var hungerWeakThreshold: Int = 35; private set
    var hungerLossPerMissedDay: Int = 4; private set
    var thirstDeathDays: Int = 4; private set
    var starvationDamage: Int = 12; private set
    var dehydrationDamage: Int = 16; private set
    var sickDamage: Int = 4; private set
    var sickDamageMin: Int = 1; private set
    var sickDamageMax: Int = 5; private set
    var hurtDamage: Int = 3; private set
    var hurtDamageMin: Int = 1; private set
    var hurtDamageMax: Int = 10; private set
    var sanityDecay: Int = 0; private set
    var crazyThreshold: Int = 20; private set
    var crazyRecoverThreshold: Int = 35; private set
    var hungerSickThreshold: Int = 35; private set
    var thirstSickThreshold: Int = 35; private set
    var hungerSickChance: Int = 15; private set
    var thirstSickChance: Int = 20; private set
    var naturalRegen: Int = 2; private set
    var naturalRegenMin: Int = 1; private set
    var naturalRegenMax: Int = 5; private set
    var sickThreshold: Int = 35; private set
    var sickRecoveryChance: Int = 25; private set
    var sanityFromRation: Int = 0; private set
    var expeditionMaxSupplies: Int = 3; private set
    var expeditionBaseChance: Double = 0.45; private set
    var expeditionMinChance: Double = 0.15; private set
    var expeditionMaxChance: Double = 0.85; private set
    var expeditionRoleBonus: Map<Role, Double> = defaultRoleBonus(); private set
    var expeditionRewardMin: Int = 1; private set
    var expeditionRewardMax: Int = 2; private set
    val expeditionRewards: MutableMap<String, Double> = linkedMapOf()
    var failureHurtWeight: Int = 40; private set
    var failureSickWeight: Int = 20; private set
    var failureMissingWeight: Int = 20; private set
    var failureDeadWeight: Int = 20; private set
    var expeditionFailureHealth: Int = 25; private set
    var expeditionTiredHunger: Int = 15; private set
    var expeditionTiredThirst: Int = 15; private set
    var bookLineWidth: Int = 36; private set
    var bookLinesPerPage: Int = 13; private set
    var bookMaxCharsPerPage: Int = 250; private set
    var bookMaxPagesPerVolume: Int = 80; private set
    var bookMaxEventPages: Int = 50; private set
    var autosaveSeconds: Int = 60; private set

    init { reload() }

    fun reload() {
        // 旧配置里的满配物资/配给数值属于旧版平衡，升级到 v2 时一次性刷新为原版式数值；此后玩家再改不会被覆盖
        ResourceFiles.ensureMerged(
            plugin, "config.yml",
            upgradeKeys = configV2UpgradeKeys(),
            versionKey = "config_version", versionValue = 2
        )
        plugin.reloadConfig()
        val c = plugin.config
        language = c.getString("lang", c.getString("language", "zh_cn"))!!.lowercase(Locale.ROOT)
        scavengeTimeSeconds = c.getInt("scavenge.time_seconds", 30).coerceIn(3, 300)
        supplySpots = c.getInt("scavenge.supply_spots", 31).coerceIn(6, 44)
        refreshTicks = c.getInt("scavenge.refresh_ticks", 80).coerceIn(20, 200)
        bagSize = c.getInt("scavenge.bag_size", 4).coerceIn(4, 9)
        refillPoints = c.getBoolean("scavenge.refill_points", false)
        fixedPool = c.getBoolean("scavenge.fixed_pool", true)
        fixedPoolItems.clear()
        c.getConfigurationSection("scavenge.pool")?.getKeys(false)?.forEach { key ->
            val count = c.getInt("scavenge.pool.$key", 0)
            if (count > 0) fixedPoolItems[key] = count
        }
        if (fixedPoolItems.isEmpty()) defaultScavengePool().forEach { (k, v) -> fixedPoolItems[k] = v }
        fullGearEnabled = c.getBoolean("full_gear.enabled", true)
        fullGearRequirePermission = c.getBoolean("full_gear.require_permission", true)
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
        foodRestore = c.getInt("shelter.food_restore", 10).coerceIn(0, 100)
        waterRestore = c.getInt("shelter.water_restore", 25).coerceIn(0, 100)
        hungerDecay = c.getInt("shelter.hunger_decay", 18).coerceIn(0, 100)
        thirstDecay = c.getInt("shelter.thirst_decay", 24).coerceIn(0, 100)
        hungerWeakThreshold = c.getInt("shelter.hunger_weak_threshold", 35).coerceIn(0, 100)
        hungerLossPerMissedDay = c.getInt("shelter.hunger_loss_per_missed_day", 4).coerceIn(0, 50)
        thirstDeathDays = c.getInt("shelter.thirst_death_days", 4).coerceIn(1, 30)
        starvationDamage = c.getInt("shelter.starvation_damage", 12).coerceIn(0, 100)
        dehydrationDamage = c.getInt("shelter.dehydration_damage", 16).coerceIn(0, 100)
        sickDamage = c.getInt("shelter.sick_damage", 4).coerceIn(0, 100)
        sickDamageMin = c.getInt("shelter.sick_damage_min", 1).coerceIn(0, 100)
        sickDamageMax = c.getInt("shelter.sick_damage_max", 5).coerceIn(sickDamageMin, 100)
        hurtDamage = c.getInt("shelter.hurt_damage", 3).coerceIn(0, 100)
        hurtDamageMin = c.getInt("shelter.hurt_damage_min", 1).coerceIn(0, 100)
        hurtDamageMax = c.getInt("shelter.hurt_damage_max", 10).coerceIn(hurtDamageMin, 100)
        sanityDecay = c.getInt("shelter.sanity_decay", 0).coerceIn(0, 100)
        crazyThreshold = c.getInt("shelter.crazy_threshold", 20).coerceIn(1, 100)
        crazyRecoverThreshold = c.getInt("shelter.crazy_recover_threshold", 35).coerceIn(crazyThreshold, 100)
        hungerSickThreshold = c.getInt("shelter.hunger_sick_threshold", 35).coerceIn(0, 100)
        thirstSickThreshold = c.getInt("shelter.thirst_sick_threshold", 35).coerceIn(0, 100)
        hungerSickChance = c.getInt("shelter.hunger_sick_chance", 15).coerceIn(0, 100)
        thirstSickChance = c.getInt("shelter.thirst_sick_chance", 20).coerceIn(0, 100)
        naturalRegen = c.getInt("shelter.natural_regen", 2).coerceIn(0, 100)
        naturalRegenMin = c.getInt("shelter.natural_regen_min", 1).coerceIn(0, 100)
        naturalRegenMax = c.getInt("shelter.natural_regen_max", 5).coerceIn(naturalRegenMin, 100)
        sickThreshold = c.getInt("shelter.sick_threshold", 35).coerceIn(0, 100)
        sickRecoveryChance = c.getInt("shelter.sick_recovery_chance", 25).coerceIn(0, 100)
        sanityFromRation = c.getInt("shelter.sanity_from_ration", 0).coerceIn(0, 100)
        expeditionMaxSupplies = c.getInt("expedition.max_supplies", 3).coerceIn(0, 9)
        expeditionBaseChance = c.getDouble("expedition.base_success_chance", 0.45).coerceIn(0.0, 1.0)
        expeditionMinChance = c.getDouble("expedition.min_chance", 0.15).coerceIn(0.0, 1.0)
        expeditionMaxChance = c.getDouble("expedition.max_chance", 0.85).coerceIn(expeditionMinChance, 1.0)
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
        failureHurtWeight = c.getInt("expedition.failure_weights.hurt", 40).coerceAtLeast(0)
        failureSickWeight = c.getInt("expedition.failure_weights.sick", 20).coerceAtLeast(0)
        failureMissingWeight = c.getInt("expedition.failure_weights.missing", 20).coerceAtLeast(0)
        failureDeadWeight = c.getInt("expedition.failure_weights.dead", 20).coerceAtLeast(0)
        expeditionFailureHealth = c.getInt("expedition.failure_health_loss", 25).coerceIn(0, 100)
        expeditionTiredHunger = c.getInt("expedition.tired_hunger", 15).coerceIn(0, 100)
        expeditionTiredThirst = c.getInt("expedition.tired_thirst", 15).coerceIn(0, 100)
        bookLineWidth = c.getInt("book.line_width", 36).coerceIn(8, 60)
        bookLinesPerPage = c.getInt("book.lines_per_page", 13).coerceIn(4, 20)
        bookMaxCharsPerPage = c.getInt("book.max_chars_per_page", 250).coerceIn(50, 1000)
        bookMaxPagesPerVolume = c.getInt("book.max_pages_per_volume", 80).coerceIn(10, 99)
        bookMaxEventPages = c.getInt("book.max_event_pages", 50).coerceIn(1, 99)
        autosaveSeconds = c.getInt("autosave_seconds", 60).coerceIn(10, 3600)
    }

    private fun defaultRoleBonus(): MutableMap<Role, Double> {
        val map: EnumMap<Role, Double> = EnumMap(Role::class.java)
        map[Role.DAD] = 0.06; map[Role.MOM] = 0.03; map[Role.DAUGHTER] = -0.06; map[Role.SON] = -0.10
        return map
    }

    private fun configV2UpgradeKeys(): Set<String> {
        val keys = mutableSetOf(
            "scavenge.supply_spots", "scavenge.refill_points", "scavenge.fixed_pool",
            "full_gear.require_permission",
            "shelter.food_restore", "shelter.water_restore", "shelter.sanity_decay",
            "shelter.hunger_sick_threshold", "shelter.thirst_sick_threshold",
            "shelter.hunger_sick_chance", "shelter.thirst_sick_chance",
            "shelter.starvation_damage", "shelter.hunger_weak_threshold", "shelter.hunger_loss_per_missed_day",
            "shelter.thirst_death_days", "shelter.sick_damage_min", "shelter.sick_damage_max",
            "shelter.hurt_damage_min", "shelter.hurt_damage_max", "shelter.natural_regen_min",
            "shelter.natural_regen_max", "shelter.sick_threshold", "shelter.sick_recovery_chance",
            "expedition.base_success_chance", "expedition.max_chance",
            "expedition.failure_weights.hurt", "expedition.failure_weights.sick",
            "expedition.failure_weights.missing", "expedition.failure_weights.dead",
            "expedition.failure_health_loss", "expedition.tired_hunger", "expedition.tired_thirst",
            "expedition.role_bonus.dad", "expedition.role_bonus.mom",
            "expedition.role_bonus.daughter", "expedition.role_bonus.son"
        )
        val fullGearIds = listOf(
            "soup", "water", "firstaid", "bandage", "radio", "map", "torch", "gasmask", "gun", "ammo",
            "axe", "spray", "harmonica", "handbook", "cards", "checkers", "padlock", "suitcase",
            "coffee", "cat_food", "teddy_bear", "photo_album", "old_tv"
        )
        for (id in fullGearIds) keys.add("full_gear.items.$id")
        return keys
    }

    /** 原版初始房屋里实际可搬走的物品：8 罐头汤、8 瓶装水，以及每样 1 件的工具/特殊物资。 */
    private fun defaultScavengePool(): Map<String, Int> = linkedMapOf(
        "soup" to 8, "water" to 8, "firstaid" to 1, "radio" to 1, "map" to 1, "torch" to 1,
        "gasmask" to 1, "gun" to 1, "ammo" to 1, "axe" to 1, "spray" to 1, "harmonica" to 1,
        "handbook" to 1, "cards" to 1, "checkers" to 1, "padlock" to 1, "suitcase" to 1
    )

    private fun defaultFullGear(): Map<String, Int> = linkedMapOf(
        "soup" to 24, "water" to 24, "firstaid" to 2, "bandage" to 2, "radio" to 1, "map" to 1,
        "torch" to 1, "gasmask" to 1, "gun" to 1, "ammo" to 4, "axe" to 1, "spray" to 1,
        "harmonica" to 1, "handbook" to 1, "cards" to 1, "checkers" to 1, "padlock" to 1,
        "suitcase" to 1, "coffee" to 2, "cat_food" to 1, "teddy_bear" to 1, "photo_album" to 1, "old_tv" to 1
    )
}
