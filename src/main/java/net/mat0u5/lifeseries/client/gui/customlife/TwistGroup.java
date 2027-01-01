package net.mat0u5.lifeseries.client.gui.customlife;

import java.util.List;
import java.util.Optional;

/** The sections of the twist list, in the order they are shown. */
enum TwistGroup {
    LIVES(
            "Lives",
            "How players are eliminated.",
            List.of(
                new TwistLabel(
                        "count_based_lives",
                        "Count-Based Lives",
                        "Players have a number of lives and lose one per death."),
                new TwistLabel(
                        "time_based_lives",
                        "Time-Based Lives (Limited Life)",
                        "Lives are a countdown. Time runs out during play, deaths cost time and kills give it back."),
                new TwistLabel(
                        "final_life_progression",
                        "Extended Colors",
                        "Six name colors, based on how many of the starting lives are left."))),
    WILDCARDS(
            "Wildcards",
            "Wild Life effects that change how the game plays. Each can be always on or rotate.",
            List.of(
                new TwistLabel(
                        "hunger",
                        "Hunger",
                        "Players stay hungry, almost any item is edible, and what each food does is scrambled."),
                new TwistLabel(
                        "size_shifting",
                        "Size Shifting",
                        "Sneak to shrink, hold jump to grow. Needs Minecraft 1.21.2 or newer."),
                new TwistLabel(
                        "time_dilation",
                        "Time Dilation",
                        "Over five minutes the game speeds up from half speed to one and a half times."),
                new TwistLabel(
                        "mob_swap",
                        "Mob Swap",
                        "Mobs regularly turn into other mobs, which get more dangerous over time."),
                new TwistLabel(
                        "snails",
                        "Snails",
                        "Each player is chased by their own deadly snail. Every player needs the mod."),
                new TwistLabel(
                        "trivia_bot",
                        "Trivia Bot",
                        "A bot asks a question. A right answer earns a reward, a wrong one a curse. Every player needs the mod."),
                new TwistLabel(
                        "superpowers",
                        "Superpowers",
                        "Every living player gets a random power, used with the superpower key. Every player needs the mod."),
                new TwistLabel(
                        "sponsor_games",
                        "Sponsor Games",
                        "Sponsors drop gift packages to random players. Needs Minecraft 1.20.5 or newer."),
                new TwistLabel(
                        "callback",
                        "Callback (rotation finale)",
                        "A build-up to a finale for Rotating wildcards. One runs at first, then they swap faster and more run at once. All of them end late in the session. Needs Rotation on (step 2)."),
                new TwistLabel(
                        "random_events",
                        "Random Events",
                        "Now and then one wildcard that is off switches on for a while, then off again. The Allow settings choose which ones it can pick."))),
    PLAYERS(
            "Bonds and abilities",
            "Links between players and powers they can earn.",
            List.of(
                new TwistLabel(
                        "soulmate_bond",
                        "Soulmate Bond (Double Life)",
                        "Players are paired up. Soulmates share their health and die together."),
                new TwistLabel(
                        "earned_abilities",
                        "Earned Abilities",
                        "Players can be given Final Life abilities. Every player needs the mod."),
                new TwistLabel(
                        "in_between",
                        "The In-Between",
                        "Dying with lives left sends you to a realm where you pick a new ability. Needs Earned Abilities."))),
    ROLES(
            "Roles and tasks",
            "Secret goals and votes that set players against each other.",
            List.of(
                new TwistLabel(
                        "boogeyman",
                        "Boogeyman",
                        "Randomly chosen players must kill someone to be cured, or be punished."),
                new TwistLabel(
                        "secret_society",
                        "Secret Society",
                        "A hidden group learns a secret word and has a kill goal to complete."),
                new TwistLabel(
                        "secret_tasks",
                        "Secret Tasks",
                        "Secret Life tasks. Success rewards health and items, failure costs health. Needs Secret Keeper locations."),
                new TwistLabel(
                        "nice_naughty_voting",
                        "Nice/Naughty Voting",
                        "Players vote each other onto the Nice List or the Naughty List. Start a vote from step 2."))),
    WORLD(
            "World",
            "Changes to the world itself.",
            List.of(
                new TwistLabel(
                        "simple_traders",
                        "Simple Traders",
                        "Wandering traders appear on the Simple Life schedule and sell items for dirt."),
                new TwistLabel(
                        "winter_progression",
                        "Winter Progression",
                        "Snow builds up in the overworld during the session."),
                new TwistLabel(
                        "red_winter",
                        "Red Winter",
                        "Heavier snow and a red sky once every surviving player is red. Needs Winter Progression.")));

    private final String title;
    private final String description;
    private final List<TwistLabel> twists;

    TwistGroup(String title, String description, List<TwistLabel> twists) {
        this.title = title;
        this.description = description;
        this.twists = twists;
    }

    public String title() { return title; }

    public String description() { return description; }

    public List<TwistLabel> twists() { return twists; }

    public Optional<TwistLabel> find(String id) {
        return twists
                .stream()
                .filter(label -> label.id().equals(id))
                .findFirst();
    }
}
