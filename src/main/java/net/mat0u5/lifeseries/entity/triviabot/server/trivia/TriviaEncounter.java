package net.mat0u5.lifeseries.entity.triviabot.server.trivia;

import net.mat0u5.lifeseries.entity.triviabot.TriviaBot;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.trivia.InBetweenTriviaHandler;

import java.util.function.Function;

/** Selects the strategy and presentation for a Trivia Bot encounter. */
public enum TriviaEncounter {
    SCHEDULED(WildLifeTriviaHandler::new),
    NIGHTTIME(NiceLifeTriviaHandler::new),
    IN_BETWEEN(InBetweenTriviaHandler::new);

    private final Function<TriviaBot, TriviaHandler> createHandler;

    TriviaEncounter(Function<TriviaBot, TriviaHandler> createHandler) {
        this.createHandler = createHandler;
    }

    public static TriviaEncounter forPreset(Seasons season) {
        if (season == Seasons.NICE_LIFE) return NIGHTTIME;
        if (season == Seasons.FINAL_LIFE) return IN_BETWEEN;
        return SCHEDULED;
    }

    public TriviaHandler attachTo(TriviaBot bot) {
        TriviaHandler handler = createHandler.apply(bot);
        bot.setSantaBot(this == NIGHTTIME);
        bot.setInBetweenBot(this == IN_BETWEEN);
        return handler;
    }
}
