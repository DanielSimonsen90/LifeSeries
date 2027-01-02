package net.mat0u5.lifeseries.seasons.season.wildlife;

import net.mat0u5.lifeseries.compatibilities.CompatibilityManager;
import net.mat0u5.lifeseries.config.SeasonConfig;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.Wildcards;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.Superpowers;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.trivia.TriviaQuestionManager;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.trivia.TriviaQuestionPacks;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.trivia.TriviaWildcard;
import net.mat0u5.lifeseries.utils.enums.TriviaGuiType;
import net.mat0u5.lifeseries.utils.enums.TriviaQuestionSource;
import net.mat0u5.matlib.config.entry.ConfigHeader;
import net.mat0u5.matlib.config.entry.ConfigGuiEntry;
import net.mat0u5.matlib.config.entry.ConfigurableValue;
import net.mat0u5.matlib.config.type.ConfigTypes;
import net.mat0u5.matlib.config.type.ConfigType;

import java.util.List;

public class WildLifeConfig extends SeasonConfig {
    public static final List<String> BLACKLISTED_ITEMS = List.of(
            "lectern",
            "bookshelf",
            //? if >= 1.21
            "mace",
            "end_crystal",
            "#minecraft:head_armor",
            "elytra"
    );

    public static final List<String> BLACKLISTED_BLOCKS = List.of(
            "lectern",
            "bookshelf"
    );
    public static final List<String> CLAMPED_ENCHANTMENTS = List.of(
            "sharpness",
            "smite",
            "bane_of_arthropods",
            "fire_aspect",
            "knockback",
            //? if <= 1.20.3 {
            /*"sweeping",
            *///?} else {
            "sweeping_edge",
            //?}

            "power",
            "punch",

            "protection",
            "projectile_protection",
            "blast_protection",
            "fire_protection",
            "feather_falling",
            "thorns",

            //? if >= 1.21 {
            "breach",
            "density",
            "wind_burst",
            //?}

            "multishot",
            "piercing",
            "quick_charge"
    );

    public final ConfigHeader GROUP_GENERAL = ConfigHeader.register(this, "group_general", "General")
            .group("season.general").groupHeader(true);
    public final ConfigHeader GROUP_SIZESHIFTING = ConfigHeader.register(this, "group_sizeshifting", "Size Shifting")
            .group("season.sizeshifting").groupHeader(true);
    public final ConfigHeader GROUP_HUNGER = ConfigHeader.register(this, "group_hunger", "Hunger")
            .group("season.hunger").groupHeader(true);
    public final ConfigHeader GROUP_SNAILS = ConfigHeader.register(this, "group_snails", "Snails")
            .group("season.snails").groupHeader(true);
    public final ConfigHeader GROUP_TIMEDILATION = ConfigHeader.register(this, "group_timedilation", "Time Dilation")
            .group("season.timedilation").groupHeader(true);
    public final ConfigHeader GROUP_TRIVIA = ConfigHeader.register(this, "group_trivia", "Trivia")
            .group("season.trivia").groupHeader(true);
    public final ConfigHeader GROUP_MOBSWAP = ConfigHeader.register(this, "group_mobswap", "Mob Swap")
            .group("season.mobswap").groupHeader(true);
    public final ConfigHeader GROUP_SUPERPOWERS = ConfigHeader.register(this, "group_superpowers", "Superpowers")
            .group("season.superpowers").groupHeader(true);
    public final ConfigHeader GROUP_SPONSORS = ConfigHeader.register(this, "group_sponsors", "Sponsor Games")
            .group("season.sponsors").groupHeader(true);
    public final ConfigHeader GROUP_CALLBACK = ConfigHeader.register(this, "group_callback", "Callback")
            .group("season.callback").groupHeader(true);

    public final ConfigurableValue<Double> ACTIVATE_WILDCARD_MINUTE = ConfigurableValue.register(this, "activate_wildcard_minute", 2.5, ConfigTypes.MINUTES)
            .bounded(0.0, null)
            .name("Activate Wildcard Time")
            .description("The number of minutes (in the session) after which the wildcard is activated.")
            .group("season.general");
    public final ConfigurableValue<Boolean> INSTANTLY_ACTIVATE_WILDCARDS = ConfigurableValue.register(this, "instantly_activate_wildcards", false)
            .name("Disable Wildcards Activate Cooldown")
            .description("Skips the wildcard activate dots cooldown.")
            .group("season.general");

    public final ConfigurableValue<Double> WILDCARD_SIZESHIFTING_MIN_SIZE = ConfigurableValue.register(this, "wildcard_sizeshifting_min_size", 0.25)
            .bounded(0.0, 16.0)
            .name("Min Size")
            .description("Smallest size you can achieve during Size Shifting.")
            .group("season.sizeshifting");
    public final ConfigurableValue<Double> WILDCARD_SIZESHIFTING_MAX_SIZE = ConfigurableValue.register(this, "wildcard_sizeshifting_max_size", 3.0)
            .bounded(0.0, 16.0)
            .name("Max Size")
            .description("Biggest size you can achieve during Size Shifting.")
            .group("season.sizeshifting");
    public final ConfigurableValue<Double> WILDCARD_SIZESHIFTING_SIZE_CHANGE_MULTIPLIER = ConfigurableValue.register(this, "wildcard_sizeshifting_size_change_multiplier", 1.0)
            .bounded(0.0, null)
            .name("Change Multiplier")
            .description("The speed with which you change your size during Size Shifting.")
            .group("season.sizeshifting");
    public final ConfigurableValue<Boolean> WILDCARD_SIZESHIFTING_FIX_BUGS = ConfigurableValue.register(this, "wildcard_sizeshifting_fix_bugs", true)
            .name("Fix Bugs")
            .description("Fixes the bug where you fall from blocks when shifting and when you get stuck on blocks when jumping.")
            .group("season.sizeshifting");

    public final ConfigurableValue<Integer> WILDCARD_HUNGER_EFFECT_LEVEL = ConfigurableValue.register(this, "wildcard_hunger_effect_level", 3)
            .bounded(0, 256)
            .name("Hunger Effect Level")
            .description("Controls the hunger effect level.")
            .group("season.hunger");
    public final ConfigurableValue<Integer> WILDCARD_HUNGER_RANDOMIZE_INTERVAL = ConfigurableValue.register(this, "wildcard_hunger_randomize_interval_", 1800, ConfigTypes.SECONDS)
            .bounded(1, null)
            .name("Randomize Interval")
            .description("The duration between food changes, in seconds.")
            .group("season.hunger");
    public final ConfigurableValue<Double> WILDCARD_HUNGER_NUTRITION_CHANCE = ConfigurableValue.register(this, "wildcard_hunger_nutrition_chance", 0.4, ConfigTypes.PERCENTAGE)
            //.bounded(0.0, 1.0) - automatic
            .name("Nutrition Chance")
            .description("Chance for food to have nutrition (give hunger bars).")
            .group("season.hunger");
    public final ConfigurableValue<Double> WILDCARD_HUNGER_SATURATION_CHANCE = ConfigurableValue.register(this, "wildcard_hunger_saturation_chance", 0.5, ConfigTypes.PERCENTAGE)
            //.bounded(0.0, 1.0) - automatic
            .name("Saturation Chance")
            .description("Chance for food to have saturation (needs to have nutrition to have saturation too btw).")
            .group("season.hunger");
    public final ConfigurableValue<Double> WILDCARD_HUNGER_EFFECT_CHANCE = ConfigurableValue.register(this, "wildcard_hunger_effect_chance", 0.65, ConfigTypes.PERCENTAGE)
            //.bounded(0.0, 1.0) - automatic
            .name("Effect Chance")
            .description("Chance for food to give a random effect.")
            .group("season.hunger");
    public final ConfigurableValue<Integer> WILDCARD_HUNGER_AVG_EFFECT_DURATION = ConfigurableValue.register(this, "wildcard_hunger_avg_effect_duration", 10, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Average Random Effect Duration")
            .description("Average random effect duration, in seconds.")
            .group("season.hunger");
    public final ConfigurableValue<Double> WILDCARD_HUNGER_SOUND_CHANCE = ConfigurableValue.register(this, "wildcard_hunger_sound_chance", 0.01, ConfigTypes.PERCENTAGE)
            //.bounded(0.0, 1.0) - automatic
            .name("Play Sound Chance")
            .description("Chance for food to play a random sound to everyone on the server.")
            .group("season.hunger");
    public final ConfigurableValue<List<String>> WILDCARD_HUNGER_NON_EDIBLE_ITEMS = ConfigurableValue.register(this, "wildcard_hunger_non_edible_items", List.of(), ConfigTypes.ITEM_LIST)
            .name("Non Edible Items")
            .description("A list of items that you can't eat.")
            .group("season.hunger");

    public final ConfigurableValue<Double> WILDCARD_SNAILS_SPEED_MULTIPLIER = ConfigurableValue.register(this, "wildcard_snails_speed_multiplier", 1.0)
            .bounded(0.0, null)
            .name("Speed Multiplier")
            .description("Snail movement speed multiplier.")
            .group("season.snails");
    public final ConfigurableValue<Boolean> WILDCARD_SNAILS_DROWN_PLAYERS = ConfigurableValue.register(this, "wildcard_snails_drown_players", true)
            .name("Drown Players")
            .description("Controls whether snails can drown players when the snails are underwater.")
            .group("season.snails");
    public final ConfigurableValue<Boolean> WILDCARD_SNAILS_EFFECTS = ConfigurableValue.register(this, "wildcard_snails_effects", false)
            .name("Can Have Potion Effects")
            .description("Controls whether snails can have potion effects, like invisibility.")
            .group("season.snails");
    public final ConfigurableValue<Boolean> WILDCARD_SNAILS_RED_LIVES = ConfigurableValue.register(this, "wildcard_snails_red_lives", true)
            .name("Can Red Players Have Snails")
            .description("Controls whether red players have snails or not.")
            .group("season.snails");
    public final ConfigurableValue<Integer> WILDCARD_SNAILS_PER_PLAYER = ConfigurableValue.register(this, "wildcard_snails_per_player", 1)
            .bounded(1, null)
            .name("Number of Snails Per Player")
            .description("Controls how many snails each player has.\n§cNOTE: Higher numbers can be very laggy, use high number with caution.")
            .group("season.snails");
    public final ConfigurableValue<Boolean> WILDCARD_SNAILS_RANDOM_PRESET_SKIN = ConfigurableValue.register(this, "wildcard_snails_random_preset_skin", true)
            .name("Assign Random Preset Snail Skin")
            .description("Assigns a random snail skin preset to any players without their own snail skin.")
            .group("season.snails");
    public final ConfigurableValue<Boolean> WILDCARD_SNAILS_KILL_ANY_PLAYER = ConfigurableValue.register(this, "wildcard_snails_kill_any_player", false)
            .name("Kill Any Player On Touch")
            .description("Makes the snails kill any player they touch, not just their bound player.")
            .group("season.snails");

    public final ConfigurableValue<Double> WILDCARD_TIMEDILATION_MIN_SPEED = ConfigurableValue.register(this, "wildcard_timedilation_min_speed", 0.05)
            .bounded(0.0, null)
            .name("Min World Speed Multiplier")
            .description("Controls the minimum speed the WORLD can move.")
            .group("season.timedilation");
    public final ConfigurableValue<Double> WILDCARD_TIMEDILATION_MAX_SPEED = ConfigurableValue.register(this, "wildcard_timedilation_max_speed", 5.0)
            .bounded(0.0, null)
            .name("Max World Speed Multiplier")
            .description("Controls the maximum speed the WORLD can move.")
            .group("season.timedilation");
    public final ConfigurableValue<Double> WILDCARD_TIMEDILATION_PLAYER_MAX_SPEED = ConfigurableValue.register(this, "wildcard_timedilation_player_max_speed", 2.0)
            .bounded(0.05, null)
            .name("Max Player Speed Multiplier")
            .description("Controls the maximum speed the PLAYERS themselves can move (not the world).")
            .group("season.timedilation");
    public final ConfigurableValue<Boolean> WILDCARD_TIMEDILATION_START_RAIN = ConfigurableValue.register(this, "wildcard_timedilation_start_rain", true)
            .name("Start Rain")
            .description("Controls whether it starts raining when this wildcard starts (helps give an indication of game speed).")
            .group("season.timedilation");

    public final ConfigurableValue<String> WILDCARD_TRIVIA_QUESTION_PACK = ConfigurableValue.register(
            this, "wildcard_trivia_question_pack", TriviaQuestionPacks.DEFAULT, new ConfigType<String>(false) {
                @Override
                public String parse(String raw) {
                    if (TriviaQuestionPacks.getFolder(raw) == null) {
                        throw new IllegalArgumentException("Unknown or incomplete trivia question pack: " + raw);
                    }
                    return raw;
                }

                @Override
                public String serialize(String value) { return value; }

                @Override
                public String id() { return ConfigTypes.ENUM.id(); }

                @Override
                public List<String> options() { return TriviaQuestionPacks.getAvailablePacks(); }
            })
            .name("Trivia Question Pack")
            .description("Select a question folder from config/lifeseries/trivia/packs. "
                    + "Each pack must contain easy-trivia.json, normal-trivia.json and hard-trivia.json. "
                    + "Save and reopen this screen to edit the newly selected questions.")
            .group("season.trivia")
            .onChange((oldValue, newValue) -> {
                if (isActive()) TriviaWildcard.refreshQuestionPack();
            });

    public final ConfigurableValue<TriviaQuestionSource> WILDCARD_TRIVIA_QUESTION_SOURCE = ConfigurableValue.register(this, "wildcard_trivia_question_source", TriviaQuestionSource.PACK)
            .name("Trivia Question Source")
            .description("PACK asks everyone from the Trivia Question Pack. "
                    + "PLAYERS asks each player from config/lifeseries/trivia/players/<name>, using the pack for any difficulty they have no questions for.")
            .group("season.trivia");

    public final ConfigurableValue<TriviaGuiType> WILDCARD_TRIVIA_GUI_TYPE = ConfigurableValue.register(this, "gui_type", TriviaGuiType.WILD_LIFE)
            .name("Gui Type")
            .description("Controls the trivia gui style.")
            .group("season.trivia");
    public final ConfigurableValue<Boolean> WILDCARD_TRIVIA_BOTS_CAN_ENTER_BOATS = ConfigurableValue.register(this, "wildcard_trivia_bots_can_enter_boats", true)
            .name("Trivia Bots Can Enter Boats")
            .description("Controls whether trivia bots can enter boats.")
            .group("season.trivia");
    public final ConfigurableValue<Integer> WILDCARD_TRIVIA_BOTS_PER_PLAYER = ConfigurableValue.register(this, "wildcard_trivia_bots_per_player", 5)
            .bounded(0, null)
            .name("Trivia Bots per Player")
            .description("The amount of trivia bots that will spawn for each player over the session.")
            .group("season.trivia");
    public final ConfigurableValue<Integer> WILDCARD_TRIVIA_SECONDS_EASY = ConfigurableValue.register(this, "wildcard_trivia_seconds_easy", 180, ConfigTypes.SECONDS)
            .bounded(1, null)
            .name("Easy Timer")
            .description("Easy question timer length, in seconds.")
            .group("season.trivia");
    public final ConfigurableValue<Integer> WILDCARD_TRIVIA_SECONDS_NORMAL = ConfigurableValue.register(this, "wildcard_trivia_seconds_normal", 240, ConfigTypes.SECONDS)
            .bounded(1, null)
            .name("Normal Timer")
            .description("Normal question timer length, in seconds.")
            .group("season.trivia");
    public final ConfigurableValue<Integer> WILDCARD_TRIVIA_SECONDS_HARD = ConfigurableValue.register(this, "wildcard_trivia_seconds_hard", 300, ConfigTypes.SECONDS)
            .bounded(1, null)
            .name("Hard Timer")
            .description("Hard question timer length, in seconds.")
            .group("season.trivia");
    public final ConfigurableValue<List<String>> WILDCARD_TRIVIA_EFFECTS = ConfigurableValue.register(this, "wildcard_trivia_effects", List.of("speed", "haste", "strength", "jump_boost", "resistance", "regeneration", "fire_resistance", "water_breathing", "night_vision", "health_boost", "absorption"), ConfigTypes.EFFECT_LIST)
            .name("Trivia Reward Effects")
            .description("List of potion effects you can get from trivia rewards.")
            .group("season.trivia");
    public final ConfigHeader GROUP_TRIVIA_QUESTIONS = ConfigHeader.register(this, "group_trivia_questions", "Trivia Questions")
            .group("season.trivia.questions").groupHeader(true);
    public final ConfigHeader GROUP_TRIVIA_QUESTIONS_EASY = ConfigHeader.register(this, "group_trivia_questions_easy", "Easy Questions")
            .group("season.trivia.questions.easy").groupHeader(true);
    public final ConfigHeader GROUP_TRIVIA_QUESTIONS_NORMAL = ConfigHeader.register(this, "group_trivia_questions_normal", "Normal Questions")
            .group("season.trivia.questions.normal").groupHeader(true);
    public final ConfigHeader GROUP_TRIVIA_QUESTIONS_HARD = ConfigHeader.register(this, "group_trivia_questions_hard", "Hard Questions")
            .group("season.trivia.questions.hard").groupHeader(true);

    public final ConfigurableValue<Integer> WILDCARD_MOBSWAP_START_SPAWN_DELAY = ConfigurableValue.register(this, "wildcard_mobswap_start_spawn_delay_", 360, ConfigTypes.SECONDS)
            .bounded(1, null)
            .name("Session Start Spawn Delay")
            .description("The delay between mob spawns at the START of the session, in seconds.")
            .group("season.mobswap");
    public final ConfigurableValue<Integer> WILDCARD_MOBSWAP_END_SPAWN_DELAY = ConfigurableValue.register(this, "wildcard_mobswap_end_spawn_delay_", 120, ConfigTypes.SECONDS)
            .bounded(1, null)
            .name("Session End Spawn Delay")
            .description("The delay between mob spawns at the END of the session, in seconds.")
            .group("season.mobswap");
    public final ConfigurableValue<Integer> WILDCARD_MOBSWAP_SPAWN_MOBS = ConfigurableValue.register(this, "wildcard_mobswap_spawn_mobs", 250)
            .bounded(0, null)
            .name("Number of Mobs")
            .description("The number of mobs that spawn each cycle.")
            .group("season.mobswap");
    public final ConfigurableValue<Double> WILDCARD_MOBSWAP_BOSS_CHANCE_MULTIPLIER = ConfigurableValue.register(this, "wildcard_mobswap_boss_chance_multiplier", 1.0)
            .bounded(0.0, null)
            .name("Boss Chance Multiplier")
            .description("Multiplier for boss chance (wither / warden).")
            .group("season.mobswap");
    public final ConfigurableValue<Double> WILDCARD_MOBSWAP_BOSS_SPAWN_CUTOFF = ConfigurableValue.register(this, "wildcard_mobswap_boss_spawn_cutoff", 0.7, ConfigTypes.PERCENTAGE)
            //.bounded(0.0, 1.0) - automatic
            .name("Boss Spawn Session Percentage")
            .description("Controls after which point in the session bosses can spawn.")
            .group("season.mobswap");

    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_GARDEN_RANDOM = ConfigurableValue.register(this, "wildcard_superpowers_garden_random", false)
            .name("Include Garden Powers in Random Rolls")
            .description("Allows implemented Garden superpowers to be randomly assigned. Manual assignments are always available.")
            .group("season.superpowers");
    public final ConfigurableValue<List<String>> WILDCARD_SUPERPOWERS_POWER_BLACKLIST = ConfigurableValue.register(this, "wildcard_superpowers_power_blacklist", List.of(), ConfigTypes.stringListOf(() -> Superpowers.getAllStr()))
            .name("Blacklisted Powers")
            .description("List of superpowers that cannot be rolled randomly.")
            .group("season.superpowers");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_DISABLE_INTRO_THEME = ConfigurableValue.register(this, "wildcard_superpowers_disable_intro_theme", false)
            .name("Disable Intro Theme")
            .description("Disables the theme music that plays when this wildcard is activated.")
            .group("season.superpowers");

    public final ConfigurableValue<Boolean> SUPERPOWER_GUIDES_ENABLED = ConfigurableValue.register(this, "superpower_guides_enabled", true)
            .name("Enable Garden Power Guides")
            .description("Allows players to claim a written guide for their own assigned Garden superpower.")
            .group("season.superpowers");
    public final ConfigurableValue<Integer> SUPERPOWER_GUIDES_DELAY = ConfigurableValue.register(this, "superpower_guides_delay", 1200, ConfigTypes.SECONDS)
            .name("Garden Power Guide Delay")
            .description("Gameplay seconds after a power is assigned before its guide can be claimed. Zero allows immediate access.")
            .group("season.superpowers");

    // Animal Disguise
    public final ConfigHeader SUPERPOWER_ANIMAL_DISGUISE = ConfigHeader.register(this, "superpower_animal_disguise", "Animal Disguise")
            .group("season.superpowers.animal_disguise").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_ANIMAL_DISGUISE = ConfigurableValue.register(this, "superpower_cooldown_animal_disguise", 1, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Animal Disguise Power Cooldown")
            .group("season.superpowers.animal_disguise");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_ANIMALDISGUISE_ARMOR = ConfigurableValue.register(this, "wildcard_superpowers_animaldisguise_armor", false)
            .name("Show Armor")
            .description("Controls whether armor is seen on players disguised as mobs.")
            .group("season.superpowers.animal_disguise");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_ANIMALDISGUISE_HANDS = ConfigurableValue.register(this, "wildcard_superpowers_animaldisguise_hands", true)
            .name("Show Hand Items")
            .description("Controls whether hand items are seen on players disguised as mobs.")
            .group("season.superpowers.animal_disguise");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_ANIMAL_DISGUISE_DAMAGE_CANCELS = ConfigurableValue.register(this, "wildcard_superpowers_animal_disguise_damage_cancels", true)
            .name("Damage Cancels Disguise")
            .description("Controls if your disguise ends when you take damage.")
            .group("season.superpowers.animal_disguise");

    // Astral Projection
    public final ConfigHeader SUPERPOWER_ASTRAL_PROJECTION = ConfigHeader.register(this, "superpower_astral_projection", "Astral Projection")
            .group("season.superpowers.astral_projection").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_ASTRAL_PROJECTION = ConfigurableValue.register(this, "superpower_cooldown_astral_projection", 5, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Astral Projection Power Cooldown")
            .group("season.superpowers.astral_projection");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_ASTRAL_PROJECTION_DAMAGE_CANCELS = ConfigurableValue.register(this, "wildcard_superpowers_astral_projection_damage_cancels", true)
            .name("Damage Cancels Projection")
            .description("Controls if your projection ends when you take damage.")
            .group("season.superpowers.astral_projection");

    // Bloodlust
    public final ConfigHeader SUPERPOWER_BLOODLUST = ConfigHeader.register(this, "superpower_bloodlust", "Bloodlust")
            .group("season.superpowers.bloodlust").groupHeader(true);
    public final ConfigurableValue<Double> SUPERPOWER_BLOODLUST_DECAY = ConfigurableValue.register(this, "superpower_bloodlust_decay", 2.0)
            .name("Bloodlust Lost Per Minute at 50%")
            .description("Base decay in percentage points per minute at 50% bloodlust.")
            .group("season.superpowers.bloodlust");
    public final ConfigurableValue<Double> SUPERPOWER_BLOODLUST_DECAY_CURVE = ConfigurableValue.register(this, "superpower_bloodlust_decay_curve", 3.0)
            .name("Bloodlust Decay Curve")
            .description("Extra decay multiplier at 100% compared with 50%. 3 means four times as fast at 100%; 0 disables the curve.")
            .group("season.superpowers.bloodlust");
    public final ConfigurableValue<Double> SUPERPOWER_BLOODLUST_HOSTILE_GAIN = ConfigurableValue.register(this, "superpower_bloodlust_hostile_gain", 5.0)
            .name("Hostile Mob Kill Gain")
            .group("season.superpowers.bloodlust");
    public final ConfigurableValue<Double> SUPERPOWER_BLOODLUST_PASSIVE_GAIN = ConfigurableValue.register(this, "superpower_bloodlust_passive_gain", 3.0)
            .name("Other Mob Kill Gain")
            .group("season.superpowers.bloodlust");
    public final ConfigurableValue<Double> SUPERPOWER_BLOODLUST_PLAYER_GAIN = ConfigurableValue.register(this, "superpower_bloodlust_player_gain", 35.0)
            .name("Player Kill Gain")
            .group("season.superpowers.bloodlust");
    public final ConfigurableValue<Double> SUPERPOWER_BLOODLUST_FRENZY_HEAL = ConfigurableValue.register(this, "superpower_bloodlust_frenzy_heal", 2.0)
            .name("Frenzy Kill Healing (Health Points)")
            .group("season.superpowers.bloodlust");

    // Checkpoint
    public final ConfigHeader SUPERPOWER_CHECKPOINT = ConfigHeader.register(this, "superpower_checkpoint", "Checkpoint")
            .group("season.superpowers.checkpoint").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_CHECKPOINT = ConfigurableValue.register(this, "superpower_cooldown_checkpoint", 60, ConfigTypes.SECONDS)
            .name("Checkpoint Cooldown")
            .description("Cooldown after recalling or losing a checkpoint.")
            .group("season.superpowers.checkpoint");
    public final ConfigurableValue<Integer> SUPERPOWER_CHECKPOINT_DURATION = ConfigurableValue.register(this, "superpower_checkpoint_duration", 30, ConfigTypes.SECONDS)
            .name("Checkpoint Duration")
            .group("season.superpowers.checkpoint");
    public final ConfigurableValue<Integer> SUPERPOWER_CHECKPOINT_RANGE = ConfigurableValue.register(this, "superpower_checkpoint_range", 128)
            .name("Maximum Recall Distance")
            .group("season.superpowers.checkpoint");
    public final ConfigurableValue<Boolean> SUPERPOWER_CHECKPOINT_RESTORE_VITALS = ConfigurableValue.register(this, "superpower_checkpoint_restore_vitals", true)
            .name("Restore Health and Hunger")
            .group("season.superpowers.checkpoint");

    // Creaking
    public final ConfigHeader SUPERPOWER_CREAKING = ConfigHeader.register(this, "superpower_creaking", "Creaking")
            .group("season.superpowers.creaking").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_CREAKING = ConfigurableValue.register(this, "superpower_cooldown_creaking", 10, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Creaking Power Cooldown")
            .group("season.superpowers.creaking");
    public final ConfigurableValue<Integer> WILDCARD_SUPERPOWERS_CREAKING_AMOUNT = ConfigurableValue.register(this, "wildcard_superpowers_creaking_amount", 3)
            .bounded(0, null)
            .name("Creaking Amount")
            .description("Controls the number of creakings that spawn.")
            .group("season.superpowers.creaking");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_CREAKING_PARTICLES = ConfigurableValue.register(this, "wildcard_superpowers_creaking_particles", true)
            .name("Show Trail Particles")
            .description("Controls whether the trail particles towards the creaking show up.")
            .group("season.superpowers.creaking");

    // Dungeon Master
    public final ConfigHeader SUPERPOWER_DUNGEON_MASTER = ConfigHeader.register(this, "superpower_dungeon_master", "Dungeon Master")
            .group("season.superpowers.dungeon_master").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_DUNGEON_MASTER = ConfigurableValue.register(this, "superpower_cooldown_dungeon_master", 60, ConfigTypes.SECONDS)
            .name("Individual Summon Cooldown")
            .group("season.superpowers.dungeon_master");
    public final ConfigurableValue<Integer> SUPERPOWER_DUNGEON_MASTER_DURATION = ConfigurableValue.register(this, "superpower_dungeon_master_duration", 30, ConfigTypes.SECONDS)
            .name("Summon Duration")
            .group("season.superpowers.dungeon_master");

    // Egguh
    public final ConfigHeader SUPERPOWER_EGGUH = ConfigHeader.register(this, "superpower_egguh", "Egguh!")
            .group("season.superpowers.egguh").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_EGGUH = ConfigurableValue.register(this, "superpower_cooldown_egguh", 30, ConfigTypes.SECONDS)
            .name("Sanctuary Cooldown").group("season.superpowers.egguh");
    public final ConfigurableValue<Integer> SUPERPOWER_EGGUH_LOOT_COOLDOWN = ConfigurableValue.register(this, "superpower_egguh_loot_cooldown", 360, ConfigTypes.SECONDS)
            .name("Gift Cooldown").group("season.superpowers.egguh");
    public final ConfigurableValue<Integer> SUPERPOWER_EGGUH_DURATION = ConfigurableValue.register(this, "superpower_egguh_duration", 30, ConfigTypes.SECONDS)
            .name("Sanctuary Duration").group("season.superpowers.egguh");

    // Fallen Angel
    public final ConfigHeader SUPERPOWER_FALLEN_ANGEL = ConfigHeader.register(this, "superpower_fallen_angel", "Fallen Angel")
            .group("season.superpowers.fallen_angel").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_FALLEN_ANGEL = ConfigurableValue.register(this, "superpower_cooldown_fallen_angel", 60, ConfigTypes.SECONDS)
            .name("Transformation Cooldown")
            .group("season.superpowers.fallen_angel");
    public final ConfigurableValue<Integer> SUPERPOWER_FALLEN_ANGEL_DURATION = ConfigurableValue.register(this, "superpower_fallen_angel_duration", 15, ConfigTypes.SECONDS)
            .name("Transformation Duration")
            .group("season.superpowers.fallen_angel");
    public final ConfigurableValue<Double> SUPERPOWER_FALLEN_ANGEL_HEAL = ConfigurableValue.register(this, "superpower_fallen_angel_heal", 6.0)
            .name("Angel Healing (Health Points)")
            .group("season.superpowers.fallen_angel");
    public final ConfigurableValue<Integer> SUPERPOWER_FALLEN_ANGEL_HEAL_RADIUS = ConfigurableValue.register(this, "superpower_fallen_angel_heal_radius", 6)
            .name("Angel Healing Radius")
            .group("season.superpowers.fallen_angel");
    public final ConfigurableValue<Double> SUPERPOWER_FALLEN_ANGEL_DASH_STRENGTH = ConfigurableValue.register(this, "superpower_fallen_angel_dash_strength", 1.8)
            .name("Demon Dash Strength")
            .group("season.superpowers.fallen_angel");
    public final ConfigurableValue<Integer> SUPERPOWER_FALLEN_ANGEL_DASH_COOLDOWN = ConfigurableValue.register(this, "superpower_fallen_angel_dash_cooldown", 4, ConfigTypes.SECONDS)
            .name("Demon Dash Cooldown")
            .group("season.superpowers.fallen_angel");

    // Flight
    public final ConfigHeader SUPERPOWER_FLIGHT = ConfigHeader.register(this, "superpower_flight", "Flight")
            .group("season.superpowers.flight").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_FLIGHT = ConfigurableValue.register(this, "superpower_cooldown_flight", 45, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Flight Power Cooldown")
            .group("season.superpowers.flight");
    public final ConfigurableValue<Integer> WILDCARD_SUPERPOWERS_FLIGHT_JUMP_AMPLIFIER = ConfigurableValue.register(this, "wildcard_superpowers_flight_jump_amplifier", 54)
            .bounded(0, 255)
            .name("Jump Boost Amplifier")
            .description("Controls the jump boost amplifier.")
            .group("season.superpowers.flight");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_FLIGHT_ELYTRA_LAUNCH_NEEDED = ConfigurableValue.register(this, "wildcard_superpowers_flight_elytra_launch_needed", true)
            .name("Needs Launch To Use Elytra")
            .group("season.superpowers.flight");

    // Invisibility
    public final ConfigHeader SUPERPOWER_INVISIBILITY = ConfigHeader.register(this, "superpower_invisibility", "Invisibility")
            .group("season.superpowers.invisibility").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_INVISIBILITY = ConfigurableValue.register(this, "superpower_cooldown_invisibility", 1, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Invisibility Power Cooldown")
            .group("season.superpowers.invisibility");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_INVISIBILITY_DAMAGE_CANCELS = ConfigurableValue.register(this, "wildcard_superpowers_invisibility_damage_cancels", true)
            .name("Taking Damage Cancels Invis")
            .group("season.superpowers.invisibility");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_INVISIBILITY_ATTACK_CANCELS = ConfigurableValue.register(this, "wildcard_superpowers_invisibility_attack_cancels", true)
            .name("Attacking Cancels Invis")
            .group("season.superpowers.invisibility");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_INVISIBILITY_SHOW_PARTICLES = ConfigurableValue.register(this, "wildcard_superpowers_invisibility_show_particles", true)
            .name("Show Transluscent Particles")
            .group("season.superpowers.invisibility");

    // Life Link
    public final ConfigHeader SUPERPOWER_LIFE_LINK = ConfigHeader.register(this, "superpower_life_link", "Life Link")
            .group("season.superpowers.life_link").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_LIFE_LINK = ConfigurableValue.register(this, "superpower_cooldown_life_link", 15, ConfigTypes.SECONDS)
            .name("Partner Dash Cooldown").group("season.superpowers.life_link");
    public final ConfigurableValue<Integer> SUPERPOWER_LIFE_LINK_REUNION_DURATION = ConfigurableValue.register(this, "superpower_life_link_reunion_duration", 30, ConfigTypes.SECONDS)
            .name("Respawn Reunion Window").group("season.superpowers.life_link");
    public final ConfigurableValue<Integer> SUPERPOWER_LIFE_LINK_RANGE = ConfigurableValue.register(this, "superpower_life_link_range", 16)
            .name("Link Range (Blocks)").group("season.superpowers.life_link");
    public final ConfigurableValue<Integer> SUPERPOWER_LIFE_LINK_CHANGE_COOLDOWN = ConfigurableValue.register(this, "superpower_life_link_change_cooldown", 300, ConfigTypes.SECONDS)
            .name("Partner Change Cooldown").group("season.superpowers.life_link");
    public final ConfigurableValue<Integer> SUPERPOWER_LIFE_LINK_GUARD_COOLDOWN = ConfigurableValue.register(this, "superpower_life_link_guard_cooldown", 60, ConfigTypes.SECONDS)
            .name("Emergency Guard Cooldown").group("season.superpowers.life_link");

    // Listening
    public final ConfigHeader SUPERPOWER_LISTENING = ConfigHeader.register(this, "superpower_listening", "Listening")
            .group("season.superpowers.listening").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_LISTENING = ConfigurableValue.register(this, "superpower_cooldown_listening", 1, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Listening Power Cooldown")
            .group("season.superpowers.listening");

    // Wildheart
    public final ConfigHeader SUPERPOWER_WILDHEART = ConfigHeader.register(this, "superpower_wildheart", "Wildheart")
            .group("season.superpowers.wildheart").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_INITIAL = ConfigurableValue.register(this, "superpower_wildheart_initial", 40)
            .bounded(0, 100).name("Starting Bond Energy").group("season.superpowers.wildheart");
    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_DISCOVERY = ConfigurableValue.register(this, "superpower_wildheart_discovery", 12)
            .bounded(0, 100).name("New Species Bond Gain").group("season.superpowers.wildheart");
    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_CARE = ConfigurableValue.register(this, "superpower_wildheart_care", 4)
            .bounded(0, 100).name("Animal Care Bond Gain").group("season.superpowers.wildheart");
    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_TRAVEL = ConfigurableValue.register(this, "superpower_wildheart_travel", 3)
            .bounded(0, 100).name("Horseback Travel Bond Gain").group("season.superpowers.wildheart");
    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_REPEAT_CAP = ConfigurableValue.register(this, "superpower_wildheart_repeat_cap", 20)
            .bounded(0, 100).name("Repeatable Bond Gain Per Minute").group("season.superpowers.wildheart");
    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_FINALE_GAIN = ConfigurableValue.register(this, "superpower_wildheart_finale_gain", 2)
            .bounded(0, 100).name("Finale Bond Gain Every 5 Seconds").group("season.superpowers.wildheart");
    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_COOLDOWN = ConfigurableValue.register(this, "superpower_wildheart_cooldown", 12, ConfigTypes.SECONDS)
            .bounded(0, 3600).name("Shared Ability Cooldown").group("season.superpowers.wildheart");

    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_FREEDOM_COST = ConfigurableValue.register(this, "superpower_wildheart_freedom_cost", 20)
            .bounded(1, 100).name("Mahonia's Freedom Cost").group("season.superpowers.wildheart");
    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_ESCAPE_COST = ConfigurableValue.register(this, "superpower_wildheart_escape_cost", 25)
            .bounded(1, 100).name("Ninus' Escape Cost").group("season.superpowers.wildheart");
    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_GUARD_COST = ConfigurableValue.register(this, "superpower_wildheart_guard_cost", 30)
            .bounded(1, 100).name("Ruddie & Bailey's Instinct Cost").group("season.superpowers.wildheart");
    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_HEAL_COST = ConfigurableValue.register(this, "superpower_wildheart_heal_cost", 20)
            .bounded(1, 100).name("Veterinarian's Touch Cost").group("season.superpowers.wildheart");
    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_FREEDOM_DURATION = ConfigurableValue.register(this, "superpower_wildheart_freedom_duration", 12, ConfigTypes.SECONDS)
            .bounded(1, 60).name("Mahonia's Freedom Duration").group("season.superpowers.wildheart");
    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_ESCAPE_DURATION = ConfigurableValue.register(this, "superpower_wildheart_escape_duration", 4, ConfigTypes.SECONDS)
            .bounded(1, 60).name("Ninus' Slow Falling Duration").group("season.superpowers.wildheart");
    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_GUARD_DURATION = ConfigurableValue.register(this, "superpower_wildheart_guard_duration", 12, ConfigTypes.SECONDS)
            .bounded(1, 60).name("Ruddie & Bailey's Instinct Duration").group("season.superpowers.wildheart");
    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_NIGHT_VISION_DURATION = ConfigurableValue.register(this, "superpower_wildheart_night_vision_duration", 30, ConfigTypes.SECONDS)
            .bounded(1, 60).name("Ruddie & Bailey's Night Vision Duration").group("season.superpowers.wildheart");
    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_HEAL_AMOUNT = ConfigurableValue.register(this, "superpower_wildheart_heal_amount", 6)
            .bounded(1, 20).name("Veterinarian's Touch Animal Healing (Health Points)").group("season.superpowers.wildheart");
    public final ConfigurableValue<Integer> SUPERPOWER_WILDHEART_HEAL_RADIUS = ConfigurableValue.register(this, "superpower_wildheart_heal_radius", 6)
            .bounded(1, 16).name("Veterinarian's Touch Radius (Blocks)").group("season.superpowers.wildheart");
    public final ConfigurableValue<Double> SUPERPOWER_WILDHEART_HEAL_SELF_RATIO = ConfigurableValue.register(this, "superpower_wildheart_heal_self_ratio", 0.25, ConfigTypes.PERCENTAGE)
            .name("Veterinarian's Touch Self-Heal Fraction").group("season.superpowers.wildheart");

    // Wildcard
    public final ConfigHeader SUPERPOWER_WILDCARD = ConfigHeader.register(this, "superpower_wildcard", "Wildcard")
            .group("season.superpowers.wildcard").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_WILDCARD_INTERVAL = ConfigurableValue.register(this, "superpower_wildcard_interval", 300, ConfigTypes.SECONDS)
            .name("Power Rotation Interval").group("season.superpowers.wildcard");
    public final ConfigurableValue<List<String>> SUPERPOWER_WILDCARD_BLACKLIST = ConfigurableValue.register(this, "superpower_wildcard_blacklist", List.of(), ConfigTypes.stringListOf(() -> Superpowers.getAllStr()))
            .name("Excluded Rotation Powers")
            .description("Additional exclusions from Wildcard rolls. Mimicry and Wildcard are always excluded; the global power blacklist also applies.")
            .group("season.superpowers.wildcard");

    // Mimicry
    public final ConfigHeader SUPERPOWER_MIMICRY = ConfigHeader.register(this, "superpower_mimicry", "Mimicry")
            .group("season.superpowers.mimicry").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_MIMICRY = ConfigurableValue.register(this, "superpower_cooldown_mimicry", 300, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Mimicry Power Cooldown")
            .group("season.superpowers.mimicry");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_MIMICRY_DISABLE_OTHER_POWER = ConfigurableValue.register(this, "wildcard_superpowers_mimicry_disable_other_power", false)
            .name("Disable Stolen Power")
            .description("Disables the power of the person you mimic for the duration of the effect.")
            .group("season.superpowers.mimicry");

    // Necromancy
    public final ConfigHeader SUPERPOWER_NECROMANCY = ConfigHeader.register(this, "superpower_necromancy", "Necromancy")
            .group("season.superpowers.necromancy").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_NECROMANCY = ConfigurableValue.register(this, "superpower_cooldown_necromancy", 300, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Necromancy Power Cooldown")
            .group("season.superpowers.necromancy");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_ZOMBIES_FIRST_SPAWN_CLEAR_ITEMS = ConfigurableValue.register(this, "wildcard_superpowers_zombies_first_spawn_clear_items", true)
            .name("Zombies First Spawn Clear Items")
            .description("Controls whether zombies get cleared when they first get respawned.")
            .group("season.superpowers.necromancy");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_ZOMBIES_KEEP_INVENTORY = ConfigurableValue.register(this, "wildcard_superpowers_zombies_keep_inventory", true)
            .name("Zombies Keep Inventory")
            .description("Controls whether zombies keep their items when they die.")
            .group("season.superpowers.necromancy");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_ZOMBIES_REVIVE_BY_KILLING_DARK_GREEN = ConfigurableValue.register(this, "wildcard_superpowers_zombies_revive_by_killing_dark_green", false)
            .name("Zombies Can Revive")
            .description("Controls whether zombies can be revived (gain a life) by killing a dark green player.")
            .group("season.superpowers.necromancy");
    public final ConfigurableValue<Integer> WILDCARD_SUPERPOWERS_ZOMBIES_HEALTH = ConfigurableValue.register(this, "wildcard_superpowers_zombies_health", 8)
            .bounded(1, 1024)
            .name("Zombie Health Amount")
            .description("Controls how much health zombies will have.")
            .group("season.superpowers.necromancy");

    // Player Disguise
    public final ConfigHeader SUPERPOWER_PLAYER_DISGUISE = ConfigHeader.register(this, "superpower_player_disguise", "Player Disguise")
            .group("season.superpowers.player_disguise").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_PLAYER_DISGUISE = ConfigurableValue.register(this, "superpower_cooldown_player_disguise", 10, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Player Disguise Power Cooldown")
            .group("season.superpowers.player_disguise");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_PLAYER_DISGUISE_DAMAGE_CANCELS = ConfigurableValue.register(this, "wildcard_superpowers_player_disguise_damage_cancels", true)
            .name("Damage Cancels Disguise")
            .description("Controls if your disguise ends when you take damage.")
            .group("season.superpowers.player_disguise");

    // Shadow Play
    public final ConfigHeader SUPERPOWER_SHADOW_PLAY = ConfigHeader.register(this, "superpower_shadow_play", "Shadow Play")
            .group("season.superpowers.shadow_play").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_SHADOW_PLAY = ConfigurableValue.register(this, "superpower_cooldown_shadow_play", 30, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Shadow Play Power Cooldown")
            .group("season.superpowers.shadow_play");
    public final ConfigurableValue<Integer> WILDCARD_SUPERPOWERS_SHADOW_PLAY_BLIND_RANGE = ConfigurableValue.register(this, "wildcard_superpowers_shadow_play_blind_range", 10)
            .bounded(0, null)
            .name("Blind Range")
            .description("Controls the range in which players are blinded.")
            .group("season.superpowers.shadow_play");
    public final ConfigurableValue<Integer> WILDCARD_SUPERPOWERS_SHADOW_PLAY_BLIND_TIME = ConfigurableValue.register(this, "wildcard_superpowers_shadow_play_blind_time", 5, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Blind Time")
            .description("Controls the time for which players are blinded.")
            .group("season.superpowers.shadow_play");

    // Spirit Blossom
    public final ConfigHeader SUPERPOWER_SPIRIT_BLOSSOM = ConfigHeader.register(this, "superpower_spirit_blossom", "Spirit Blossom")
            .group("season.superpowers.spirit_blossom").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_SPIRIT_BLOSSOM = ConfigurableValue.register(this, "superpower_cooldown_spirit_blossom", 45, ConfigTypes.SECONDS)
            .name("Spirit Cooldown")
            .description("Cooldown after a spirit expires or is dismissed.")
            .group("season.superpowers.spirit_blossom");
    public final ConfigurableValue<Integer> SUPERPOWER_SPIRIT_BLOSSOM_DURATION = ConfigurableValue.register(this, "superpower_spirit_blossom_duration", 30, ConfigTypes.SECONDS)
            .name("Spirit Duration")
            .group("season.superpowers.spirit_blossom");
    public final ConfigurableValue<Integer> SUPERPOWER_SPIRIT_BLOSSOM_DAMAGE_WINDOW = ConfigurableValue.register(this, "superpower_spirit_blossom_damage_window", 8, ConfigTypes.SECONDS)
            .name("Recent Damage Window")
            .description("How recently damage must have occurred for Beegs to answer.")
            .group("season.superpowers.spirit_blossom");
    public final ConfigurableValue<Double> SUPERPOWER_SPIRIT_BLOSSOM_BEEGS_HEAL = ConfigurableValue.register(this, "superpower_spirit_blossom_beegs_heal", 4.0)
            .name("Beegs Healing (Health Points)")
            .group("season.superpowers.spirit_blossom");

    // Super Punch
    public final ConfigHeader SUPERPOWER_SUPER_PUNCH = ConfigHeader.register(this, "superpower_super_punch", "Super Punch")
            .group("season.superpowers.super_punch").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_SUPER_PUNCH = ConfigurableValue.register(this, "superpower_cooldown_super_punch", 1, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Super Punch Power Cooldown")
            .group("season.superpowers.super_punch");
    public final ConfigurableValue<Double> WILDCARD_SUPERPOWERS_SUPER_PUNCH_THORNS_DAMAGE = ConfigurableValue.register(this, "wildcard_superpowers_super_punch_thorns_damage", 1.0)
            .bounded(0.0, null)
            .name("Thorns Damage")
            .description("Controls the damage others take when they hit you.")
            .group("season.superpowers.super_punch");
    public final ConfigurableValue<Double> WILDCARD_SUPERPOWERS_SUPER_PUNCH_KNOCKBACK_STRENGTH = ConfigurableValue.register(this, "wildcard_superpowers_super_punch_knockback_strength", 3.0)
            .bounded(0.0, null)
            .name("Knockback Strength")
            .description("Controls the knockback strength when you punch someone.")
            .group("season.superpowers.super_punch");

    // Superspeed
    public final ConfigHeader SUPERPOWER_SUPERSPEED = ConfigHeader.register(this, "superpower_superspeed", "Superspeed")
            .group("season.superpowers.superspeed").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_SUPERSPEED = ConfigurableValue.register(this, "superpower_cooldown_superspeed", 3, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Superspeed Power Cooldown")
            .group("season.superpowers.superspeed");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_SUPERSPEED_STEP = ConfigurableValue.register(this, "wildcard_superpowers_superspeed_step", false)
            .name("Step Up Blocks")
            .description("Controls whether players with the superspeed power active can step up blocks without jumping (like when riding a horse).")
            .group("season.superpowers.superspeed");
    public final ConfigurableValue<Integer> WILDCARD_SUPERPOWERS_SUPERSPEED_FROST_WALKER_LEVEL = ConfigurableValue.register(this, "wildcard_superpowers_superspeed_frost_walker_level", 3)
            .bounded(0, null)
            .name("Frost Walker Level")
            .description("Controls the frost walker enchant level.")
            .group("season.superpowers.superspeed");
    public final ConfigurableValue<Integer> WILDCARD_SUPERPOWERS_SUPERSPEED_HUNGER_LEVEL = ConfigurableValue.register(this, "wildcard_superpowers_superspeed_hunger_level", 5)
            .bounded(0, 256)
            .name("Hunger Level")
            .description("Controls the hunger level amplifier.")
            .group("season.superpowers.superspeed");
    public final ConfigurableValue<Double> WILDCARD_SUPERPOWERS_SUPERSPEED_TARGET_SPEED = ConfigurableValue.register(this, "wildcard_superpowers_superspeed_target_speed", 0.35)
            .bounded(0.0, null)
            .name("Maximum Speed")
            .description("Controls the maximum speed.")
            .group("season.superpowers.superspeed");

    // Teleportation
    public final ConfigHeader SUPERPOWER_TELEPORTATION = ConfigHeader.register(this, "superpower_teleportation", "Teleportation")
            .group("season.superpowers.teleportation").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_TELEPORTATION = ConfigurableValue.register(this, "superpower_cooldown_teleportation", 5, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Teleportation Power Cooldown")
            .group("season.superpowers.teleportation");
    public final ConfigurableValue<Integer> WILDCARD_SUPERPOWERS_TELEPORTATION_SWAP_DISTANCE = ConfigurableValue.register(this, "wildcard_superpowers_teleportation_swap_distance", 100)
            .bounded(0, null)
            .name("Max Swap Distance")
            .description("Controls the max player swap distance.\nVery high numbers may cause performance issues.")
            .group("season.superpowers.teleportation");
    public final ConfigurableValue<Integer> WILDCARD_SUPERPOWERS_TELEPORTATION_TP_DISTANCE = ConfigurableValue.register(this, "wildcard_superpowers_teleportation_tp_distance", 100)
            .bounded(0, null)
            .name("Max Teleport Distance")
            .description("Controls the max teleport distance.\nVery high numbers may cause performance issues.")
            .group("season.superpowers.teleportation");
    public final ConfigurableValue<Boolean> WILDCARD_SUPERPOWERS_TELEPORTATION_GIVE_PEARLS = ConfigurableValue.register(this, "wildcard_superpowers_teleportation_give_pearls", true)
            .name("Give Ender Pearls")
            .description("Controls whether players with this power continually get ender pearls.")
            .setNew(true)
            .group("season.superpowers.teleportation");

    // Time Control
    public final ConfigHeader SUPERPOWER_TIME_CONTROL = ConfigHeader.register(this, "superpower_time_control", "Time Control")
            .group("season.superpowers.time_control").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_TIME_CONTROL = ConfigurableValue.register(this, "superpower_cooldown_time_control", 300, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Time Control Power Cooldown")
            .group("season.superpowers.time_control");
    public final ConfigurableValue<Integer> WILDCARD_SUPERPOWERS_TIME_DILATION_TICK_RATE = ConfigurableValue.register(this, "wildcard_superpowers_time_dilation_tick_rate", 4)
            .bounded(1, null)
            .name("Target Tick Rate")
            .description("Controls the target tick rate.")
            .group("season.superpowers.time_control");
    public final ConfigurableValue<Integer> WILDCARD_SUPERPOWERS_TIME_DILATION_DURATION = ConfigurableValue.register(this, "wildcard_superpowers_time_dilation_duration", 70)
            .bounded(0, null)
            .name("Slow Duration")
            .description("Controls the slowdown duration.")
            .group("season.superpowers.time_control");

    // Triple Jump
    public final ConfigHeader SUPERPOWER_TRIPLE_JUMP = ConfigHeader.register(this, "superpower_triple_jump", "Triple Jump")
            .group("season.superpowers.triple_jump").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_TRIPLE_JUMP = ConfigurableValue.register(this, "superpower_cooldown_triple_jump", 1, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Triple Jump Power Cooldown")
            .group("season.superpowers.triple_jump");
    public final ConfigurableValue<Integer> WILDCARD_SUPERPOWERS_TRIPLE_JUMP_JUMPS = ConfigurableValue.register(this, "wildcard_superpowers_triple_jump_jumps", 3)
            .bounded(0, null)
            .name("Max Jump Amount")
            .description("Controls the maximum jump amount.")
            .group("season.superpowers.triple_jump");

    // Wind Charge
    public final ConfigHeader SUPERPOWER_WIND_CHARGE = ConfigHeader.register(this, "superpower_wind_charge", "Wind Charge")
            .group("season.superpowers.wind_charge").groupHeader(true);
    public final ConfigurableValue<Integer> SUPERPOWER_COOLDOWN_WIND_CHARGE = ConfigurableValue.register(this, "superpower_cooldown_wind_charge", 1, ConfigTypes.SECONDS)
            .bounded(0, null)
            .name("Wind Charge Power Cooldown")
            .group("season.superpowers.wind_charge");
    public final ConfigurableValue<Integer> WILDCARD_SUPERPOWERS_WINDCHARGE_MAX_MACE_DAMAGE = ConfigurableValue.register(this, "wildcard_superpowers_windcharge_max_mace_damage", 2)
            .bounded(0, null)
            .name("Max Mace Damage")
            .description("The max amount of damage you can deal with a mace while using the Wind Charge superpower.")
            .group("season.superpowers.wind_charge");
    public final ConfigurableValue<Double> WILDCARD_SUPERPOWERS_WIND_CHARGE_EXPLOSION_POWER = ConfigurableValue.register(this, "wildcard_superpowers_wind_charge_explosion_power", 3.0)
            .bounded(0.0, null)
            .name("Wind Charge Explosion Power")
            .description("Controls the explosion power of wind charges.")
            .group("season.superpowers.wind_charge");

    public final ConfigurableValue<List<String>> WILDCARD_CALLBACK_WILDCARDS_BLACKLIST = ConfigurableValue.register(this, "wildcard_callback_wildcards_blacklist", List.of("hunger"), ConfigTypes.stringListOf(() -> Wildcards.getWildcardsStr()))
            .name("Blacklisted Wildcards")
            .description("List of wildcards that cannot be activated in Callback.")
            .group("season.callback");
    public final ConfigurableValue<Double> WILDCARD_CALLBACK_TURN_OFF = ConfigurableValue.register(this, "wildcard_callback_turn_off", 0.75, ConfigTypes.PERCENTAGE)
            //.bounded(0.0, 1.0) - automatic
            .name("Turn Off In Session")
            .description("Controls when in the session the callback wildcard turns off (percentage).")
            .group("season.callback");
    public final ConfigurableValue<Boolean> WILDCARD_CALLBACK_NERFED_WILDCARDS = ConfigurableValue.register(this, "wildcard_callback_nerfed_wildcards", true)
            .name("Nerfed Wildcards")
            .description("Controls whether wildcards are nerfed in callback (recommended).")
            .group("season.callback");
    public final ConfigurableValue<Integer> WILDCARD_CALLBACK_INITIAL_ACTIVATION_INTERVAL = ConfigurableValue.register(this, "wildcard_callback_initial_activation_interval", 300, ConfigTypes.SECONDS)
            .bounded(1, null)
            .name("Initial Activation Interval")
            .description("Controls in what intervals will the wildcards get activated (it speeds up throughout the session). Changing this mid-session might have unexpected consequences.")
            .group("season.callback");

    public final ConfigurableValue<Integer> SPONSOR_MIN_INTERVAL = ConfigurableValue.register(this, "sponsor_min_interval", 30, ConfigTypes.SECONDS)
            .name("Minimum Drop Interval").group("season.sponsors");
    public final ConfigurableValue<Integer> SPONSOR_MAX_INTERVAL = ConfigurableValue.register(this, "sponsor_max_interval", 60, ConfigTypes.SECONDS)
            .name("Maximum Drop Interval").group("season.sponsors");
    public final ConfigurableValue<Integer> SPONSOR_RECIPIENT_COOLDOWN = ConfigurableValue.register(this, "sponsor_recipient_cooldown", 600, ConfigTypes.SECONDS)
            .name("Recipient Cooldown").description("Minimum session seconds between packages for the same recipient (at least 600).")
            .group("season.sponsors");
    public final ConfigurableValue<Double> SPONSOR_LOYALTY = ConfigurableValue.register(this, "sponsor_loyalty", 0.50, ConfigTypes.PERCENTAGE)
            .name("Sponsor Loyalty Chance").group("season.sponsors");
    public final ConfigurableValue<Integer> SPONSOR_EXCLUSIVE = ConfigurableValue.register(this, "sponsor_exclusive", 30, ConfigTypes.SECONDS)
            .name("Recipient Exclusive Access").group("season.sponsors");
    public final ConfigurableValue<Integer> SPONSOR_LIFETIME = ConfigurableValue.register(this, "sponsor_lifetime", 120, ConfigTypes.SECONDS)
            .name("Package Lifetime").group("season.sponsors");
    public final ConfigurableValue<Boolean> SPONSOR_PUBLIC = ConfigurableValue.register(this, "sponsor_public", true)
            .name("Public Access After Protection").group("season.sponsors");
    public final ConfigurableValue<Integer> SPONSOR_MID_GAME = ConfigurableValue.register(this, "sponsor_mid_game", 1200, ConfigTypes.SECONDS)
            .name("Midgame Start").group("season.sponsors");
    public final ConfigurableValue<Integer> SPONSOR_LATE_GAME = ConfigurableValue.register(this, "sponsor_late_game", 2700, ConfigTypes.SECONDS)
            .name("Late Game Start").group("season.sponsors");
    public final ConfigurableValue<Boolean> SPONSOR_THEMED = ConfigurableValue.register(this, "sponsor_themed", true)
            .name("Guarantee Themed Reward").group("season.sponsors");

    public WildLifeConfig() {
        super(Seasons.WILD_LIFE);
        removeEntry(NO_SEASON_SPECIFIC);
        //? if < 1.21.2 {
        /*removeEntry(SUPERPOWER_CREAKING);
        removeEntry(SUPERPOWER_COOLDOWN_CREAKING);
        removeEntry(WILDCARD_SUPERPOWERS_CREAKING_AMOUNT);
        removeEntry(WILDCARD_SUPERPOWERS_CREAKING_PARTICLES);
        removeEntry(SUPERPOWER_FLIGHT);
        removeEntry(SUPERPOWER_COOLDOWN_FLIGHT);
        removeEntry(WILDCARD_SUPERPOWERS_FLIGHT_JUMP_AMPLIFIER);
        removeEntry(WILDCARD_SUPERPOWERS_FLIGHT_ELYTRA_LAUNCH_NEEDED);
        *///?}
        //? if <= 1.20.3 {
        /*removeEntry(SUPERPOWER_SUPERSPEED);
        removeEntry(SUPERPOWER_COOLDOWN_SUPERSPEED);
        removeEntry(WILDCARD_SUPERPOWERS_SUPERSPEED_STEP);
        removeEntry(WILDCARD_SUPERPOWERS_SUPERSPEED_FROST_WALKER_LEVEL);
        removeEntry(WILDCARD_SUPERPOWERS_SUPERSPEED_HUNGER_LEVEL);
        removeEntry(WILDCARD_SUPERPOWERS_SUPERSPEED_TARGET_SPEED);
        *///?}
        //? if < 1.20.3 {
        /*removeEntry(SUPERPOWER_TIME_CONTROL);
        removeEntry(SUPERPOWER_COOLDOWN_TIME_CONTROL);
        removeEntry(WILDCARD_SUPERPOWERS_TIME_DILATION_TICK_RATE);
        removeEntry(WILDCARD_SUPERPOWERS_TIME_DILATION_DURATION);
        *///?}
        //? if < 1.21 {
        /*removeEntry(SUPERPOWER_WIND_CHARGE);
        removeEntry(SUPERPOWER_COOLDOWN_WIND_CHARGE);
        removeEntry(WILDCARD_SUPERPOWERS_WINDCHARGE_MAX_MACE_DAMAGE);
        removeEntry(WILDCARD_SUPERPOWERS_WIND_CHARGE_EXPLOSION_POWER);
        *///?}
        if (!CompatibilityManager.voicechatLoaded()) {
            removeEntry(SUPERPOWER_LISTENING);
            removeEntry(SUPERPOWER_COOLDOWN_LISTENING);
        }

        CUSTOM_ENCHANTER_ALGORITHM.defaultValue(true);
        BLACKLIST_ITEMS.defaultValue(BLACKLISTED_ITEMS);
        BLACKLIST_BLOCKS.defaultValue(BLACKLISTED_BLOCKS);
        BLACKLIST_CLAMPED_ENCHANTS_LEVEL_1.defaultValue(CLAMPED_ENCHANTMENTS);
        DEFAULT_LIVES.defaultValue(6);
        SPAWN_EGG_ALLOW_ON_SPAWNER.defaultValue(true);
        SPAWNER_RECIPE.defaultValue(true);
        TAB_LIST_SHOW_LIVES.defaultValue(true);

        net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors.SponsorGames.ensureDefaults();
        new TriviaQuestionManager("./config/lifeseries/wildlife","easy-trivia.json");
        new TriviaQuestionManager("./config/lifeseries/wildlife","normal-trivia.json");
        new TriviaQuestionManager("./config/lifeseries/wildlife","hard-trivia.json");
    }

    @Override
    public List<ConfigGuiEntry> buildGuiEntries() {
        List<ConfigGuiEntry> entries = super.buildGuiEntries();
        // A selected folder may have been removed since the cached config was loaded.
        for (ConfigGuiEntry entry : entries) {
            if (entry.key.equals(WILDCARD_TRIVIA_QUESTION_PACK.getKey())
                    && !entry.options().contains(entry.value())) {
                entry.args.set(0, TriviaQuestionPacks.DEFAULT);
            }
        }
        return entries;
    }

    public static WildLifeConfig get() {
        return getActive(WildLifeConfig.class, WildLifeConfig::new);
    }
}
