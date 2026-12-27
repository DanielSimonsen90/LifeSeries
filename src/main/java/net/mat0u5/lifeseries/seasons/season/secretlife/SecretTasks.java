package net.mat0u5.lifeseries.seasons.season.secretlife;

import net.mat0u5.lifeseries.config.modifiable.ModifiableText;
import net.mat0u5.lifeseries.seasons.session.SessionAction;
import net.mat0u5.lifeseries.seasons.subin.SubInManager;
import net.mat0u5.lifeseries.seasons.twist.SessionObjective;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.utils.other.ActionText;
import net.mat0u5.matlib.utils.other.Time;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static net.mat0u5.lifeseries.LifeSeries.currentSession;
import static net.mat0u5.lifeseries.LifeSeries.livesManager;

/** Owns Secret Life's per-session task assignment, warnings, and unfinished-task reporting. */
public final class SecretTasks implements SessionObjective {
    private final SessionAction taskWarningAction = new SessionAction.Invisible(Time.minutes(-5).add(Time.seconds(1)), "Task end 5 minute warning") {
        @Override
        public void trigger() {
            PlayerUtils.broadcastMessage(ModifiableText.SECRETLIFE_TASK_WARNING_5MIN.get());
        }
    };
    private final SessionAction taskWarningAction2 = new SessionAction.Invisible(Time.minutes(-30).add(Time.seconds(1)), "Task end 30 minute warning") {
        @Override
        public void trigger() {
            PlayerUtils.broadcastMessage(ModifiableText.SECRETLIFE_TASK_WARNING_30MIN.get());
        }
    };

    @Override
    public String id() {
        return "secret_tasks";
    }

    void prepareSession() {
        TaskManager.infectedPlayers.clear();
        TaskScheduler.scheduleTask(200, () -> {
            PlayerUtils.broadcastMessageToAdmins(ModifiableText.SECRETLIFE_SESSION_START_INFO.get(ActionText.hereTextOpenURL("https://mat0u5.github.io/LifeSeries-docs/seasons/secret-life.html#task-selection")));
        });
    }

    @Override
    public void resetForSession() {
        SecretLifeCommands.playersGiven.clear();
        TaskManager.tasksChosen = false;
        TaskManager.tasksChosenFor.clear();
        TaskManager.submittedOrFailed.clear();
        TaskManager.taskGuesses.clear();
    }

    @Override
    public void addSessionActions() {
        currentSession.addSessionAction(new SessionAction(Time.minutes(TaskManager.ASSIGN_TASKS_MINUTE.get()), ModifiableText.SESSION_ACTION_TASKS.getString()) {
            @Override
            public void trigger() {
                TaskManager.chooseTasks(livesManager.getAlivePlayers(), null);
                TaskManager.tasksChosen = true;
            }
        });
        currentSession.addSessionActionIfTime(taskWarningAction);
        currentSession.addSessionActionIfTime(taskWarningAction2);
    }

    @Override
    public void sessionEnd() {
        List<String> playersWithTaskBooks = new ArrayList<>();
        for (ServerPlayer player : livesManager.getNonRedPlayers()) {
            UUID uuid = SubInManager.getOrSub(player);
            if (((IPlayer) player).ls$isDead()) continue;
            if (TaskManager.submittedOrFailed.contains(uuid)) continue;
            if (TaskManager.infectedPlayers.contains(uuid)) continue;
            if (TaskManager.CONSTANT_TASKS.get()) continue;
            playersWithTaskBooks.add(player.getScoreboardName());
        }
        if (!playersWithTaskBooks.isEmpty()) {
            boolean isOne = playersWithTaskBooks.size() == 1;
            String playerNames = String.join(", ", playersWithTaskBooks);
            PlayerUtils.broadcastMessageToAdmins(ModifiableText.SECRETLIFE_TASK_NOT_SUBMITTED.get(playerNames, (isOne?"has":"have")));
        }
        TaskManager.infectedPlayers.clear();
    }
}
