package com.example.game.missions

import androidx.compose.runtime.Immutable
import com.example.game.vehicle.VehicleCatalog

enum class StoryObjectiveType {
    REACH_LOCATION,
    TALK_TO_NPC,
    COLLECT_PACKAGE,
    ENTER_TARGET_VEHICLE,
    FOLLOW_VEHICLE,
    EVADE_POLICE,
    REACH_SAFEHOUSE,
    DRIFT_OR_SCORE,
    MAKE_DECISION
}

@Immutable
data class StoryDecisionChoice(
    val prompt: String,
    val optionALabel: String,
    val optionAFlag: String,
    val optionABonusCredits: Int,
    val optionBLabel: String,
    val optionBFlag: String,
    val optionBBonusCredits: Int
)

@Immutable
data class StoryStep(
    val id: String,
    val type: StoryObjectiveType,
    val x: Float,
    val z: Float,
    val radius: Float = 6.5f,
    val labelEn: String,
    val labelSw: String,
    val speaker: String? = null,
    val dialogueEn: String? = null,
    val dialogueSw: String? = null,
    val triggerWantedStars: Int = 0,
    val targetDriftScore: Int = 0,
    val followTargetEndX: Float = 0f,
    val followTargetEndZ: Float = 0f,
    val followDurationSec: Float = 8f,
    val decision: StoryDecisionChoice? = null
)

@Immutable
data class StoryChapterMeta(
    val chapterNumber: Int,
    val titleEn: String,
    val titleSw: String,
    val subtitleEn: String
)

object StoryCatalog {
    val chapters: List<StoryChapterMeta> = listOf(
        StoryChapterMeta(
            chapterNumber = 1,
            titleEn = "CHAPTER 1 — THE BEGINNING",
            titleSw = "SURA YA 1 — MWANZO",
            subtitleEn = "Arrival in Dar City, street survival, Safehouse shelter, and Juma's first courier jobs."
        ),
        StoryChapterMeta(
            chapterNumber = 2,
            titleEn = "CHAPTER 2 — BUILDING REPUTATION",
            titleSw = "SURA YA 2 — KUJENGA JINA",
            subtitleEn = "Prove your driving nerve to Kariakoo brokers, recover boosted rides, and shake Police tails."
        ),
        StoryChapterMeta(
            chapterNumber = 3,
            titleEn = "CHAPTER 3 — CITY CONFLICT",
            titleSw = "SURA YA 3 — MGOGORO WA JIJI",
            subtitleEn = "Rival syndicates clash from Port Warehouses to Downtown CBD—trust allies wisely."
        ),
        StoryChapterMeta(
            chapterNumber = 4,
            titleEn = "CHAPTER 4 — FINAL STORY",
            titleSw = "SURA YA 4 — HADITHI YA MWISHO",
            subtitleEn = "High-stakes Airport heist, city-wide 4-to-5 Star police chase, and your decisive ending."
        )
    )

    val storyMissions: List<MissionSpec> = listOf(
        // ==================== CHAPTER 1 — THE BEGINNING (Missions 1–5) ====================
        MissionSpec(
            id = "story_01_fresh_off_the_coast",
            title = "1. Fresh Off the Coast",
            titleSw = "1. Mgeni Pwani",
            subtitle = "Meet Juma K. at Coco Beach, grab your Safehouse keys, and drive to Masaki Safe House.",
            difficultyLabel = "Chapter 1 • Story 1/20",
            type = MissionType.COURIER_DELIVERY,
            timeLimitSec = 180f,
            rewardCredits = 750,
            goldTimeSec = 70f,
            silverTimeSec = 110f,
            spawnX = -81.4f,
            spawnZ = -18f,
            spawnYawDeg = 0f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            isStoryMission = true,
            storyChapter = 1,
            storyNumber = 1,
            contactName = "Juma K.",
            storySteps = listOf(
                StoryStep(
                    id = "s1_talk_juma",
                    type = StoryObjectiveType.TALK_TO_NPC,
                    x = -62.7f, z = -20.9f, radius = 6.5f,
                    labelEn = "Meet Juma K. near Coco Beach Duka",
                    labelSw = "Kutana na Juma K. Coco Beach",
                    speaker = "Juma K.",
                    dialogueEn = "Karibu PDG Crime City, kaka! Police are watching downtown. Grab these keys and get to Masaki Safe House.",
                    dialogueSw = "Karibu jijini! Chukua funguo za Nyumba Salama ya Masaki haraka."
                ),
                StoryStep(
                    id = "s1_reach_safehouse",
                    type = StoryObjectiveType.REACH_SAFEHOUSE,
                    x = 62.7f, z = -55.0f, radius = 7.5f,
                    labelEn = "Drive to Masaki Safe House (Suburbs NE)",
                    labelSw = "Endesha hadi Nyumba Salama ya Masaki"
                )
            )
        ),
        MissionSpec(
            id = "story_02_night_supplies",
            title = "2. Corner Store Run",
            titleSw = "2. Bidhaa za Duka",
            subtitle = "Pick up medical & toolkit crates from Mwenge Super Duka and deliver them back safely.",
            difficultyLabel = "Chapter 1 • Story 2/20",
            type = MissionType.COURIER_DELIVERY,
            timeLimitSec = 175f,
            rewardCredits = 850,
            goldTimeSec = 68f,
            silverTimeSec = 105f,
            spawnX = 62.7f,
            spawnZ = -45.0f,
            spawnYawDeg = 180f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            isStoryMission = true,
            storyChapter = 1,
            storyNumber = 2,
            contactName = "Mama Neema",
            storySteps = listOf(
                StoryStep(
                    id = "s2_collect_duka",
                    type = StoryObjectiveType.COLLECT_PACKAGE,
                    x = 20.9f, z = -20.9f, radius = 6.8f,
                    labelEn = "Collect supply crate at Mwenge Super Duka",
                    labelSw = "Chukua mzigo Mwenge Super Duka",
                    speaker = "Mama Neema",
                    dialogueEn = "Watch your speed on Samora Ave. Deliver these parts before the night patrol passes!",
                    dialogueSw = "Kuwa makini barabarani, fikisha vifaa hivi Nyumba Salama!"
                ),
                StoryStep(
                    id = "s2_deliver_home",
                    type = StoryObjectiveType.REACH_SAFEHOUSE,
                    x = 62.7f, z = -55.0f, radius = 7.5f,
                    labelEn = "Return supplies to Masaki Safe House",
                    labelSw = "Rudisha mzigo Nyumba Salama"
                )
            )
        ),
        MissionSpec(
            id = "story_03_iron_discipline",
            title = "3. Old Town Gym Trial",
            titleSw = "3. Mazoezi Mji Mkongwe",
            subtitle = "Meet Coach Zara at Old Town Gym, sprint on foot across the yard, and tune at CBD Garage.",
            difficultyLabel = "Chapter 1 • Story 3/20",
            type = MissionType.COURIER_DELIVERY,
            timeLimitSec = 180f,
            rewardCredits = 950,
            goldTimeSec = 75f,
            silverTimeSec = 115f,
            spawnX = 0f,
            spawnZ = 2.2f,
            spawnYawDeg = 270f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            isStoryMission = true,
            storyChapter = 1,
            storyNumber = 3,
            contactName = "Zara",
            storySteps = listOf(
                StoryStep(
                    id = "s3_gym_talk",
                    type = StoryObjectiveType.TALK_TO_NPC,
                    x = -20.9f, z = 20.9f, radius = 6.8f,
                    labelEn = "Meet Zara at Old Town Boxing Gym",
                    labelSw = "Kutana na Zara Ukumbi wa Mazoezi",
                    speaker = "Zara",
                    dialogueEn = "If you want to survive Dar's streets, exit your ride and prove you can move on foot. Meet me at Samora Garage next!",
                    dialogueSw = "Shuka garini uthibitishe kasi yako, kisha tukutane Gereji ya Samora!"
                ),
                StoryStep(
                    id = "s3_reach_garage",
                    type = StoryObjectiveType.REACH_LOCATION,
                    x = -20.9f, z = -20.9f, radius = 7.2f,
                    labelEn = "Report to Samora Performance Garage",
                    labelSw = "Fika Gereji ya Samora CBD"
                )
            )
        ),
        MissionSpec(
            id = "story_04_hotwire_pickup",
            title = "4. Hotwire Express",
            titleSw = "4. Gari la Siri",
            subtitle = "Locate Juma's impounded courier SUV at Industrial Depot and bring it cleanly to CBD Garage.",
            difficultyLabel = "Chapter 1 • Story 4/20",
            type = MissionType.COURIER_DELIVERY,
            timeLimitSec = 190f,
            rewardCredits = 1100,
            goldTimeSec = 78f,
            silverTimeSec = 120f,
            spawnX = -20.9f,
            spawnZ = -14.0f,
            spawnYawDeg = 180f,
            recommendedVehicleId = VehicleCatalog.OBSIDIAN_V8_SUV.id,
            isStoryMission = true,
            storyChapter = 1,
            storyNumber = 4,
            contactName = "Juma K.",
            storySteps = listOf(
                StoryStep(
                    id = "s4_enter_suv",
                    type = StoryObjectiveType.ENTER_TARGET_VEHICLE,
                    x = 24.0f, z = 62.7f, radius = 7.2f,
                    labelEn = "Recover & board the Syndicate SUV at Dock Warehouse",
                    labelSw = "Chukua gari katika Ghala la Bandari",
                    speaker = "Juma K.",
                    dialogueEn = "Keys are under the visor. Drive smooth and park it inside Samora Garage!",
                    dialogueSw = "Funguo ziko ndani! Liendeshe taratibu hadi Gereji ya Samora."
                ),
                StoryStep(
                    id = "s4_park_garage",
                    type = StoryObjectiveType.REACH_LOCATION,
                    x = -20.9f, z = -20.9f, radius = 7.5f,
                    labelEn = "Deliver the recovered ride to CBD Garage",
                    labelSw = "Fikisha gari Gereji ya Samora"
                )
            )
        ),
        MissionSpec(
            id = "story_05_first_sirens",
            title = "5. First Sirens",
            titleSw = "5. Ving'ora vya Kwanza",
            subtitle = "A deal at Kariakoo Armory trips an alarm! Shake a 2-Star Police pursuit and reach the Safe House.",
            difficultyLabel = "Chapter 1 • Finale 5/20",
            type = MissionType.COURIER_DELIVERY,
            timeLimitSec = 200f,
            rewardCredits = 1400,
            goldTimeSec = 85f,
            silverTimeSec = 130f,
            spawnX = -20.9f,
            spawnZ = -35.0f,
            spawnYawDeg = 90f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            isStoryMission = true,
            storyChapter = 1,
            storyNumber = 5,
            contactName = "Kobe \"Turbo\"",
            storySteps = listOf(
                StoryStep(
                    id = "s5_armory_pickup",
                    type = StoryObjectiveType.COLLECT_PACKAGE,
                    x = 20.9f, z = -62.7f, radius = 7.0f,
                    labelEn = "Grab encrypted ledger at Kariakoo Armory",
                    labelSw = "Chukua kifurushi cha siri Kariakoo",
                    speaker = "Kobe \"Turbo\"",
                    dialogueEn = "Watch out! Silent alarm tripped — Police Interceptors are incoming! Lose them and hide!",
                    dialogueSw = "Tahadhari! Polisi wanakuja — wakimbie kisha ujifiche Nyumba Salama!",
                    triggerWantedStars = 2
                ),
                StoryStep(
                    id = "s5_evade_cops",
                    type = StoryObjectiveType.EVADE_POLICE,
                    x = 62.7f, z = -55.0f, radius = 40f,
                    labelEn = "Evade the 2-Star Police Pursuit!",
                    labelSw = "Wakimbie Polisi (Nyota 2)!"
                ),
                StoryStep(
                    id = "s5_safehouse",
                    type = StoryObjectiveType.REACH_SAFEHOUSE,
                    x = 62.7f, z = -55.0f, radius = 7.5f,
                    labelEn = "Lay low at Masaki Safe House",
                    labelSw = "Jifiche Nyumba Salama"
                )
            )
        ),

        // ==================== CHAPTER 2 — BUILDING REPUTATION (Missions 6–10) ====================
        MissionSpec(
            id = "story_06_daladala_cover",
            title = "6. Undercover Daladala",
            titleSw = "6. Daladala ya Siri",
            subtitle = "Use public transit routes across Market & Old Town without raising suspicion.",
            difficultyLabel = "Chapter 2 • Story 6/20",
            type = MissionType.SHUTTLE_PICKUP,
            timeLimitSec = 185f,
            rewardCredits = 1500,
            goldTimeSec = 78f,
            silverTimeSec = 120f,
            spawnX = -16f,
            spawnZ = -39.6f,
            spawnYawDeg = 90f,
            recommendedVehicleId = VehicleCatalog.METRO_ANGKOT_GT.id,
            isStoryMission = true,
            storyChapter = 2,
            storyNumber = 6,
            contactName = "Mama Neema",
            storySteps = listOf(
                StoryStep(
                    id = "s6_stop1",
                    type = StoryObjectiveType.REACH_LOCATION,
                    x = 22f, z = -34.8f, radius = 7.0f,
                    labelEn = "Pick up informants at Market Bus Shelter",
                    labelSw = "Chukua wapelelezi Kituo cha Soko"
                ),
                StoryStep(
                    id = "s6_stop2",
                    type = StoryObjectiveType.REACH_LOCATION,
                    x = 22f, z = 34.8f, radius = 7.0f,
                    labelEn = "Drop off package at Industrial Transit Bay",
                    labelSw = "Shusha mzigo Kituo cha Viwanda"
                ),
                StoryStep(
                    id = "s6_stop3",
                    type = StoryObjectiveType.COLLECT_PACKAGE,
                    x = -16f, z = 34.8f, radius = 7.0f,
                    labelEn = "Collect Market Syndicate payout",
                    labelSw = "Chukua malipo Mji Mkongwe"
                )
            )
        ),
        MissionSpec(
            id = "story_07_tail_the_broker",
            title = "7. Tail the Broker",
            titleSw = "7. Mfuate Dalali",
            subtitle = "Shadow Mosi's black SUV courier from CBD to Kurasini Fuel Depot without losing sight.",
            difficultyLabel = "Chapter 2 • Story 7/20",
            type = MissionType.STREET_RACE,
            timeLimitSec = 190f,
            rewardCredits = 1650,
            goldTimeSec = 82f,
            silverTimeSec = 125f,
            spawnX = -41.8f,
            spawnZ = -39.6f,
            spawnYawDeg = 90f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            isStoryMission = true,
            storyChapter = 2,
            storyNumber = 7,
            contactName = "Zara",
            storySteps = listOf(
                StoryStep(
                    id = "s7_follow",
                    type = StoryObjectiveType.FOLLOW_VEHICLE,
                    x = -15f, z = -41.8f, radius = 34f,
                    labelEn = "Shadow Mosi's Courier Vehicle (stay within 34m)",
                    labelSw = "Mfuate Mwakilishi wa Mosi (karibu mita 34)",
                    followTargetEndX = 20.9f,
                    followTargetEndZ = 25.0f,
                    followDurationSec = 11f
                ),
                StoryStep(
                    id = "s7_confirm_depot",
                    type = StoryObjectiveType.TALK_TO_NPC,
                    x = 20.9f, z = 25.0f, radius = 7.5f,
                    labelEn = "Confront contact at Kurasini Fuel Depot",
                    labelSw = "Ongea na mtoa habari Kurasini",
                    speaker = "Zara",
                    dialogueEn = "Got his drop route on tape! We know where Mosi stores the counterfeit plates now.",
                    dialogueSw = "Tumepata njia yake! Sasa tunajua ghala la Mosi."
                )
            )
        ),
        MissionSpec(
            id = "story_08_coco_beach_drift",
            title = "8. Reputation on Asphalt",
            titleSw = "8. Sifa Barabarani",
            subtitle = "Build 1,500 Drift Reputation points for Kobe's street crew and hit Beach Front gate.",
            difficultyLabel = "Chapter 2 • Story 8/20",
            type = MissionType.DRIFT_SPEED,
            timeLimitSec = 160f,
            rewardCredits = 1800,
            goldTimeSec = 70f,
            silverTimeSec = 105f,
            targetScore = 1500,
            spawnX = 2.2f,
            spawnZ = 0f,
            spawnYawDeg = 0f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            isStoryMission = true,
            storyChapter = 2,
            storyNumber = 8,
            contactName = "Kobe \"Turbo\"",
            storySteps = listOf(
                StoryStep(
                    id = "s8_drift",
                    type = StoryObjectiveType.DRIFT_OR_SCORE,
                    x = -41.8f, z = 0f, radius = 8.0f,
                    labelEn = "Score 1,500 Drift Points & pass Central West Plaza",
                    labelSw = "Pata Pointi 1,500 za Drift na uvuke Plaza",
                    targetDriftScore = 1500
                ),
                StoryStep(
                    id = "s8_beach_meet",
                    type = StoryObjectiveType.REACH_LOCATION,
                    x = -62.7f, z = -20.9f, radius = 7.5f,
                    labelEn = "Meet Kobe's crew at Coco Beach",
                    labelSw = "Kutana na kikosi Coco Beach"
                )
            )
        ),
        MissionSpec(
            id = "story_09_fuel_station_ambush",
            title = "9. Petrol Plaza Ambush",
            titleSw = "9. Shambulio Kituoni",
            subtitle = "Grab fuel manifest at CBD Express Petrol before Police seal the avenue—escape 3 Stars!",
            difficultyLabel = "Chapter 2 • Story 9/20",
            type = MissionType.COURIER_DELIVERY,
            timeLimitSec = 200f,
            rewardCredits = 2000,
            goldTimeSec = 88f,
            silverTimeSec = 135f,
            spawnX = -41.8f,
            spawnZ = -41.8f,
            spawnYawDeg = 90f,
            recommendedVehicleId = VehicleCatalog.OBSIDIAN_V8_SUV.id,
            isStoryMission = true,
            storyChapter = 2,
            storyNumber = 9,
            contactName = "Juma K.",
            storySteps = listOf(
                StoryStep(
                    id = "s9_grab_manifest",
                    type = StoryObjectiveType.COLLECT_PACKAGE,
                    x = -20.9f, z = -55.0f, radius = 7.5f,
                    labelEn = "Collect manifest at CBD Express Petrol",
                    labelSw = "Chukua nyaraka Kituo cha Mafuta CBD",
                    speaker = "Juma K.",
                    dialogueEn = "3-Star lockdown! Heavy interceptors are rolling out of Police HQ!",
                    dialogueSw = "Polisi wote wameamshwa! Toroka Nyota 3 haraka!",
                    triggerWantedStars = 3
                ),
                StoryStep(
                    id = "s9_evade",
                    type = StoryObjectiveType.EVADE_POLICE,
                    x = -20.9f, z = 70.0f, radius = 45f,
                    labelEn = "Lose the 3-Star Police Interceptors!",
                    labelSw = "Wakimbie Polisi (Nyota 3)!"
                ),
                StoryStep(
                    id = "s9_hills_hideout",
                    type = StoryObjectiveType.REACH_SAFEHOUSE,
                    x = -20.9f, z = 70.0f, radius = 7.5f,
                    labelEn = "Hide at Southern Hills Safe House",
                    labelSw = "Fika Maficho ya Kusini"
                )
            )
        ),
        MissionSpec(
            id = "story_10_crosstown_decision",
            title = "10. Shifting Loyalties",
            titleSw = "10. Uamuzi wa Mtaa",
            subtitle = "Deliver seized ledger to Southern Hills—choose between Inspector Makame's immunity or Kobe's cut.",
            difficultyLabel = "Chapter 2 • Choice 10/20",
            type = MissionType.COURIER_DELIVERY,
            timeLimitSec = 190f,
            rewardCredits = 2200,
            goldTimeSec = 82f,
            silverTimeSec = 128f,
            spawnX = -20.9f,
            spawnZ = 56.0f,
            spawnYawDeg = 0f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            isStoryMission = true,
            storyChapter = 2,
            storyNumber = 10,
            contactName = "Inspector Makame",
            storySteps = listOf(
                StoryStep(
                    id = "s10_meet_makame",
                    type = StoryObjectiveType.TALK_TO_NPC,
                    x = -20.9f, z = 20.9f, radius = 7.0f,
                    labelEn = "Meet Inspector Makame near Old Town",
                    labelSw = "Kutana na Inspekta Makame",
                    speaker = "Inspector Makame",
                    dialogueEn = "Give me Mosi's ledger and your past charges vanish. Or sell it back to Kobe for street cash.",
                    dialogueSw = "Nipe daftari la Mosi nifute rekodi zako, au muuzie Kobe upate pesa."
                ),
                StoryStep(
                    id = "s10_decision",
                    type = StoryObjectiveType.MAKE_DECISION,
                    x = -20.9f, z = 20.9f, radius = 12f,
                    labelEn = "Make Your Story Choice",
                    labelSw = "Fanya Uamuzi Wako",
                    decision = StoryDecisionChoice(
                        prompt = "Who receives the encrypted CBD Ledger?",
                        optionALabel = "Hand to Inspector Makame (Clear Heat +$400)",
                        optionAFlag = "allied_makame",
                        optionABonusCredits = 400,
                        optionBLabel = "Sell to Kobe's Syndicate (+$1,200 Cash)",
                        optionBFlag = "allied_syndicate",
                        optionBBonusCredits = 1200
                    )
                ),
                StoryStep(
                    id = "s10_safehouse",
                    type = StoryObjectiveType.REACH_SAFEHOUSE,
                    x = 62.7f, z = -55.0f, radius = 7.5f,
                    labelEn = "Return to Masaki Safe House",
                    labelSw = "Rudi Nyumba Salama ya Masaki"
                )
            )
        ),

        // ==================== CHAPTER 3 — CITY CONFLICT (Missions 11–15) ====================
        MissionSpec(
            id = "story_11_port_raid",
            title = "11. Dockside Sabotage",
            titleSw = "11. Ghala la Bandari",
            subtitle = "Infiltrate Mosi's Industrial Dock Warehouse on foot and secure the cargo manifest.",
            difficultyLabel = "Chapter 3 • Story 11/20",
            type = MissionType.COURIER_DELIVERY,
            timeLimitSec = 195f,
            rewardCredits = 2400,
            goldTimeSec = 85f,
            silverTimeSec = 130f,
            spawnX = 41.8f,
            spawnZ = 44.0f,
            spawnYawDeg = 270f,
            recommendedVehicleId = VehicleCatalog.OBSIDIAN_V8_SUV.id,
            isStoryMission = true,
            storyChapter = 3,
            storyNumber = 11,
            contactName = "Zara",
            storySteps = listOf(
                StoryStep(
                    id = "s11_infiltrate",
                    type = StoryObjectiveType.COLLECT_PACKAGE,
                    x = 24.0f, z = 62.7f, radius = 7.0f,
                    labelEn = "Seize cargo manifest at Dock Warehouse",
                    labelSw = "Chukua nyaraka Ghala la Bandari",
                    triggerWantedStars = 2
                ),
                StoryStep(
                    id = "s11_depot_drop",
                    type = StoryObjectiveType.REACH_LOCATION,
                    x = 68.0f, z = 66.0f, radius = 7.5f,
                    labelEn = "Deliver manifest to Airport Cargo Hangar",
                    labelSw = "Fikisha nyaraka Uwanja wa Ndege"
                )
            )
        ),
        MissionSpec(
            id = "story_12_precinct_jammer",
            title = "12. Police HQ Signal Sweep",
            titleSw = "12. Mtego wa Polisi",
            subtitle = "Plant a radio jammer outside Central Police HQ and break free from 4-Star pursuit!",
            difficultyLabel = "Chapter 3 • Story 12/20",
            type = MissionType.COURIER_DELIVERY,
            timeLimitSec = 210f,
            rewardCredits = 2600,
            goldTimeSec = 90f,
            silverTimeSec = 140f,
            spawnX = -41.8f,
            spawnZ = -41.8f,
            spawnYawDeg = 270f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            isStoryMission = true,
            storyChapter = 3,
            storyNumber = 12,
            contactName = "Kobe \"Turbo\"",
            storySteps = listOf(
                StoryStep(
                    id = "s12_plant_jammer",
                    type = StoryObjectiveType.COLLECT_PACKAGE,
                    x = -62.7f, z = -62.7f, radius = 7.2f,
                    labelEn = "Plant relay jammer outside Central Police HQ",
                    labelSw = "Weka kifaa cha siri Kituo cha Polisi",
                    speaker = "Kobe \"Turbo\"",
                    dialogueEn = "4-STAR ALERT! All tactical SUVs are locking down CBD — push east toward Suburbs!",
                    dialogueSw = "TAHADHARI NYOTA 4! Kimbia kuelekea Vitongoji!",
                    triggerWantedStars = 4
                ),
                StoryStep(
                    id = "s12_evade_four",
                    type = StoryObjectiveType.EVADE_POLICE,
                    x = 62.7f, z = -55.0f, radius = 45f,
                    labelEn = "Outrun 4-Star Interceptors!",
                    labelSw = "Wakimbie Polisi (Nyota 4)!"
                ),
                StoryStep(
                    id = "s12_safehouse",
                    type = StoryObjectiveType.REACH_SAFEHOUSE,
                    x = 62.7f, z = -55.0f, radius = 7.5f,
                    labelEn = "Regroup at Masaki Safe House",
                    labelSw = "Pumzika Nyumba Salama"
                )
            )
        ),
        MissionSpec(
            id = "story_13_street_war_chase",
            title = "13. Midnight Avenue Race",
            titleSw = "13. Mbio za Usiku",
            subtitle = "Beat Mosi's fastest enforcer through Downtown & Market checkpoints to claim district turf.",
            difficultyLabel = "Chapter 3 • Story 13/20",
            type = MissionType.STREET_RACE,
            timeLimitSec = 155f,
            rewardCredits = 2800,
            goldTimeSec = 65f,
            silverTimeSec = 95f,
            spawnX = -81.4f,
            spawnZ = -41.8f,
            spawnYawDeg = 90f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            hasRivals = true,
            isStoryMission = true,
            storyChapter = 3,
            storyNumber = 13,
            contactName = "Kobe \"Turbo\"",
            storySteps = listOf(
                StoryStep("s13_c1", StoryObjectiveType.REACH_LOCATION, 0f, -41.8f, 6.5f, "Blast through CBD North Gate", "Pita Lango la CBD"),
                StoryStep("s13_c2", StoryObjectiveType.REACH_LOCATION, 83.6f, -41.8f, 6.5f, "Sweep East Suburbs Corner", "Zunguka Kona ya Masaki"),
                StoryStep("s13_c3", StoryObjectiveType.REACH_LOCATION, 83.6f, 41.8f, 6.5f, "Thunder past Industrial Blvd", "Pita Barabara ya Viwanda"),
                StoryStep("s13_c4", StoryObjectiveType.REACH_LOCATION, 0f, 41.8f, 6.5f, "Cut through Old Town Square", "Katiza Mji Mkongwe"),
                StoryStep("s13_c5", StoryObjectiveType.REACH_LOCATION, -41.8f, 0f, 6.8f, "Cross Victory Line at West Plaza", "Maliza Mbio Plaza")
            )
        ),
        MissionSpec(
            id = "story_14_rescue_juma",
            title = "14. Rescue in Old Town",
            titleSw = "14. Uokoaji Mji Mkongwe",
            subtitle = "Juma is cornered near Old Town. Meet him, steal an escape cruiser, and get him to Southern Hills.",
            difficultyLabel = "Chapter 3 • Story 14/20",
            type = MissionType.COURIER_DELIVERY,
            timeLimitSec = 195f,
            rewardCredits = 3000,
            goldTimeSec = 82f,
            silverTimeSec = 128f,
            spawnX = -41.8f,
            spawnZ = 0f,
            spawnYawDeg = 0f,
            recommendedVehicleId = VehicleCatalog.OBSIDIAN_V8_SUV.id,
            isStoryMission = true,
            storyChapter = 3,
            storyNumber = 14,
            contactName = "Juma K.",
            storySteps = listOf(
                StoryStep(
                    id = "s14_reach_juma",
                    type = StoryObjectiveType.TALK_TO_NPC,
                    x = -20.9f, z = 20.9f, radius = 7.0f,
                    labelEn = "Extract Juma from Old Town alley",
                    labelSw = "Muokoe Juma Mji Mkongwe",
                    speaker = "Juma K.",
                    dialogueEn = "Mosi's scouts spotted me! Grab the SUV near Coco Beach and shake the heat!",
                    dialogueSw = "Majeshi ya Mosi yameniona! Twende pwani tuchukue gari!",
                    triggerWantedStars = 2
                ),
                StoryStep(
                    id = "s14_escape_car",
                    type = StoryObjectiveType.ENTER_TARGET_VEHICLE,
                    x = -62.7f, z = -20.9f, radius = 7.5f,
                    labelEn = "Board clean getaway vehicle at Coco Beach",
                    labelSw = "Ingia gari la kutorokea Coco Beach"
                ),
                StoryStep(
                    id = "s14_safe",
                    type = StoryObjectiveType.REACH_SAFEHOUSE,
                    x = -20.9f, z = 70.0f, radius = 7.5f,
                    labelEn = "Bring Juma to Southern Hills Hideout",
                    labelSw = "Mlete Juma Maficho ya Kusini"
                )
            )
        ),
        MissionSpec(
            id = "story_15_coastal_convoy",
            title = "15. Armored Convoy",
            titleSw = "15. Msafara wa Dhahabu",
            subtitle = "Escort Mama Neema's armored vehicle from Beach Front to North Coastal Petrol Depot.",
            difficultyLabel = "Chapter 3 • Finale 15/20",
            type = MissionType.STREET_RACE,
            timeLimitSec = 200f,
            rewardCredits = 3400,
            goldTimeSec = 88f,
            silverTimeSec = 135f,
            spawnX = -81.4f,
            spawnZ = 0f,
            spawnYawDeg = 0f,
            recommendedVehicleId = VehicleCatalog.OBSIDIAN_V8_SUV.id,
            isStoryMission = true,
            storyChapter = 3,
            storyNumber = 15,
            contactName = "Mama Neema",
            storySteps = listOf(
                StoryStep(
                    id = "s15_follow_convoy",
                    type = StoryObjectiveType.FOLLOW_VEHICLE,
                    x = -81.4f, z = -39.6f, radius = 36f,
                    labelEn = "Escort Armored Convoy across North Ring Blvd",
                    labelSw = "Linda Msafara Barabara ya Kaskazini",
                    followTargetEndX = 62.7f,
                    followTargetEndZ = -25.0f,
                    followDurationSec = 12f,
                    triggerWantedStars = 2
                ),
                StoryStep(
                    id = "s15_secure_depot",
                    type = StoryObjectiveType.REACH_LOCATION,
                    x = 62.7f, z = -25.0f, radius = 7.8f,
                    labelEn = "Secure convoy inside North Coastal Petrol",
                    labelSw = "Fikisha msafara Kituo cha Mafuta"
                )
            )
        ),

        // ==================== CHAPTER 4 — FINAL STORY (Missions 16–20) ====================
        MissionSpec(
            id = "story_16_airport_recon",
            title = "16. Runway Reconnaissance",
            titleSw = "16. Upelelezi Uwanjani",
            subtitle = "Scout Airport Cargo Hangar, grab flight transponder codes, and exit before patrols arrive.",
            difficultyLabel = "Chapter 4 • Story 16/20",
            type = MissionType.COURIER_DELIVERY,
            timeLimitSec = 185f,
            rewardCredits = 3600,
            goldTimeSec = 78f,
            silverTimeSec = 120f,
            spawnX = 41.8f,
            spawnZ = 81.4f,
            spawnYawDeg = 90f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            isStoryMission = true,
            storyChapter = 4,
            storyNumber = 16,
            contactName = "Zara",
            storySteps = listOf(
                StoryStep(
                    id = "s16_codes",
                    type = StoryObjectiveType.COLLECT_PACKAGE,
                    x = 68.0f, z = 66.0f, radius = 7.5f,
                    labelEn = "Download Flight Transponder Codes at Airport",
                    labelSw = "Chukua Namba za Ndege Uwanjani",
                    speaker = "Zara",
                    dialogueEn = "Mosi's charter plane lands tomorrow. Bring those codes to Samora Garage!",
                    dialogueSw = "Tumepata ratiba ya ndege! Rudi Gereji ya Samora!"
                ),
                StoryStep(
                    id = "s16_garage",
                    type = StoryObjectiveType.REACH_LOCATION,
                    x = -20.9f, z = -20.9f, radius = 7.5f,
                    labelEn = "Upload codes at Samora Performance Garage",
                    labelSw = "Wasilisha namba Gereji ya Samora"
                )
            )
        ),
        MissionSpec(
            id = "story_17_tactical_prep",
            title = "17. Final Arsenal Prep",
            titleSw = "17. Maandalizi ya Mwisho",
            subtitle = "Gear up at Kariakoo Armory, collect emergency medkits at Beach Shop, and rendezvous.",
            difficultyLabel = "Chapter 4 • Story 17/20",
            type = MissionType.COURIER_DELIVERY,
            timeLimitSec = 190f,
            rewardCredits = 3800,
            goldTimeSec = 82f,
            silverTimeSec = 128f,
            spawnX = 0f,
            spawnZ = -41.8f,
            spawnYawDeg = 90f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            isStoryMission = true,
            storyChapter = 4,
            storyNumber = 17,
            contactName = "Kobe \"Turbo\"",
            storySteps = listOf(
                StoryStep("s17_armory", StoryObjectiveType.COLLECT_PACKAGE, 20.9f, -62.7f, 7.2f, "Collect Tactical Gear at Kariakoo Armory", "Chukua Vifaa Kariakoo"),
                StoryStep("s17_beach", StoryObjectiveType.COLLECT_PACKAGE, -62.7f, -20.9f, 7.2f, "Grab Medkits at Coco Beach Supplies", "Chukua Huduma ya Kwanza Pwani"),
                StoryStep("s17_hills", StoryObjectiveType.REACH_SAFEHOUSE, -20.9f, 70.0f, 7.5f, "Stage gear at Southern Hills Hideout", "Weka vifaa Maficho ya Kusini")
            )
        ),
        MissionSpec(
            id = "story_18_airport_heist",
            title = "18. The Airport Vault Heist",
            titleSw = "18. Wizi wa Uwanja wa Ndege",
            subtitle = "Breach Nyerere Cargo Hangar, seize the syndicate bearer bonds, and survive the 5-Star lockdown!",
            difficultyLabel = "Chapter 4 • Heist 18/20",
            type = MissionType.COURIER_DELIVERY,
            timeLimitSec = 230f,
            rewardCredits = 5000,
            goldTimeSec = 105f,
            silverTimeSec = 160f,
            spawnX = 24.0f,
            spawnZ = 44.0f,
            spawnYawDeg = 90f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            isStoryMission = true,
            storyChapter = 4,
            storyNumber = 18,
            contactName = "Juma K.",
            storySteps = listOf(
                StoryStep(
                    id = "s18_vault",
                    type = StoryObjectiveType.COLLECT_PACKAGE,
                    x = 68.0f, z = 66.0f, radius = 7.5f,
                    labelEn = "Seize Syndicate Vault Case at Airport Hangar",
                    labelSw = "Chukua Sanduku la Dhahabu Uwanjani",
                    speaker = "Juma K.",
                    dialogueEn = "5 STARS!! Every Interceptor in Dar is converging on the runway! Floor it to the Hills!",
                    dialogueSw = "NYOTA 5!! Kila gari la Polisi linakuja — kimbia!",
                    triggerWantedStars = 5
                ),
                StoryStep(
                    id = "s18_evade_five",
                    type = StoryObjectiveType.EVADE_POLICE,
                    x = -20.9f, z = 70.0f, radius = 50f,
                    labelEn = "Break through & Evade 5-Star Police Pursuit!",
                    labelSw = "Wakimbie Polisi wote (Nyota 5)!"
                ),
                StoryStep(
                    id = "s18_safehouse",
                    type = StoryObjectiveType.REACH_SAFEHOUSE,
                    x = -20.9f, z = 70.0f, radius = 7.5f,
                    labelEn = "Secure vault inside Southern Hills Hideout",
                    labelSw = "Ficha sanduku Maficho ya Kusini"
                )
            )
        ),
        MissionSpec(
            id = "story_19_the_final_deal",
            title = "19. Crossroads of Dar",
            titleSw = "19. Njia Panda ya Dar",
            subtitle = "Mosi flees Downtown—choose whether to expose the cartel or seize control of the city.",
            difficultyLabel = "Chapter 4 • Choice 19/20",
            type = MissionType.STREET_RACE,
            timeLimitSec = 200f,
            rewardCredits = 4500,
            goldTimeSec = 88f,
            silverTimeSec = 135f,
            spawnX = 0f,
            spawnZ = 41.8f,
            spawnYawDeg = 180f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            hasRivals = true,
            isStoryMission = true,
            storyChapter = 4,
            storyNumber = 19,
            contactName = "Zara",
            storySteps = listOf(
                StoryStep(
                    id = "s19_intercept",
                    type = StoryObjectiveType.FOLLOW_VEHICLE,
                    x = 0f, z = 2.2f, radius = 36f,
                    labelEn = "Corner Mosi's escape supercar through CBD",
                    labelSw = "Mzingire Mosi katikati ya CBD",
                    followTargetEndX = -41.8f,
                    followTargetEndZ = -41.8f,
                    followDurationSec = 10f
                ),
                StoryStep(
                    id = "s19_final_decision",
                    type = StoryObjectiveType.MAKE_DECISION,
                    x = -41.8f, z = -41.8f, radius = 15f,
                    labelEn = "Decide the Fate of Dar Crime City",
                    labelSw = "Amua Hatima ya Jiji",
                    decision = StoryDecisionChoice(
                        prompt = "Mosi's empire is yours to shape. What is your endgame?",
                        optionALabel = "Expose Syndicate & Rebuild Legitimate City (+$2,000)",
                        optionAFlag = "ending_protector",
                        optionABonusCredits = 2000,
                        optionBLabel = "Claim the Crown & Rule Dar Streets (+$5,000)",
                        optionBFlag = "ending_kingpin",
                        optionBBonusCredits = 5000
                    )
                )
            )
        ),
        MissionSpec(
            id = "story_20_dawn_over_dar",
            title = "20. Dawn Over Dar",
            titleSw = "20. Alfajiri Dar es Salaam",
            subtitle = "Final Victory Run across all 5 iconic districts — Airport, Suburbs, CBD, Beach Front, and Safe House!",
            difficultyLabel = "Chapter 4 • Finale 20/20",
            type = MissionType.TIME_TRIAL,
            timeLimitSec = 195f,
            rewardCredits = 7500,
            goldTimeSec = 86f,
            silverTimeSec = 132f,
            spawnX = 68.0f,
            spawnZ = 41.8f,
            spawnYawDeg = 180f,
            recommendedVehicleId = VehicleCatalog.APEX_GT_R8.id,
            hasRivals = true,
            isStoryMission = true,
            storyChapter = 4,
            storyNumber = 20,
            contactName = "Juma K.",
            storySteps = listOf(
                StoryStep("s20_1", StoryObjectiveType.REACH_LOCATION, 62.7f, -55.0f, 7.2f, "Suburbs Victory Pass (Masaki)", "Pita Masaki Vitongojini"),
                StoryStep("s20_2", StoryObjectiveType.REACH_LOCATION, 20.9f, -20.9f, 7.2f, "Market District Salute", "Pita Soko Kuu"),
                StoryStep("s20_3", StoryObjectiveType.REACH_LOCATION, -20.9f, -20.9f, 7.2f, "Downtown CBD Flagship Turn", "Zunguka CBD Samora"),
                StoryStep("s20_4", StoryObjectiveType.REACH_LOCATION, -62.7f, -20.9f, 7.2f, "Coco Beach Coastline Finish", "Pita Pwani ya Coco"),
                StoryStep(
                    id = "s20_5",
                    type = StoryObjectiveType.REACH_SAFEHOUSE,
                    x = 62.7f, z = -55.0f, radius = 8.0f,
                    labelEn = "Park at Masaki Safe House — Legend Complete!",
                    labelSw = "Maliza Nyumba Salama ya Masaki!",
                    speaker = "Juma K.",
                    dialogueEn = "You did it! Every street from Coco Beach to the Airport knows the PDG name!",
                    dialogueSw = "Umefanikiwa! Jiji lote sasa linaiheshimu PDG!"
                )
            )
        )
    )

    fun byId(id: String): MissionSpec? = storyMissions.firstOrNull { it.id == id }
}
