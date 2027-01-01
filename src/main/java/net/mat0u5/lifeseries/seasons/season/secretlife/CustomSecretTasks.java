package net.mat0u5.lifeseries.seasons.season.secretlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import com.google.gson.Gson;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLife;
import net.mat0u5.lifeseries.seasons.subin.SubInManager;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.lifeseries.utils.world.ItemSpawner;
import net.mat0u5.matlib.utils.other.Time;
import net.mat0u5.matlib.utils.world.ItemStackUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Runs Secret Keeper tasks with normal Minecraft health and an independent session clock. */
public final class CustomSecretTasks implements Twist {
    public static final String ID = TwistIds.SECRET_TASKS;
    private static final String BOOK_RUN = "CustomLifeTaskRun";
    private static final Gson GSON = new Gson();
    private final CustomLife season;
    private UUID generation = UUID.randomUUID();
    private State restored;
    private TwistActivationContext context;
    private long assignmentTick;
    private ItemSpawner loot;

    public CustomSecretTasks(CustomLife season) {
        this.season = season;
    }

    public static CustomSecretTasks active() {
        return LifeSeries.currentSeason instanceof CustomLife custom ? custom.secretTasks() : null;
    }

    public static boolean canConfigure() {
        return LifeSeries.currentSeason instanceof CustomLife custom && custom.hasSecretTasksConfigured();
    }

    @Override public String id() {
        return ID;
    }

    @Override public void activate(TwistActivationContext activation) {
        context = activation;
        assignmentTick = Time.minutes(TaskManager.ASSIGN_TASKS_MINUTE.get()).getTicks();
        loot = SecretLife.createTaskItemSpawner();
        if (restored == null) {
            new SecretTasks().resetForSession();
            TaskManager.assignedTasks.clear();
            TaskManager.infectedPlayers.clear();
            SecretKeeper.pendingConfirmationTasks.clear();
        } else {
            TaskManager.tasksChosen = restored.chosen();
            TaskManager.tasksChosenFor = new HashSet<>(restored.chosenFor());
            TaskManager.submittedOrFailed = new HashSet<>(restored.completed());
            TaskManager.infectedPlayers = new HashSet<>(restored.infected());
            TaskManager.assignedTasks = new HashMap<>(restored.assigned());
            TaskManager.preAssignedTasks = new HashMap<>(restored.preAssigned());
            TaskManager.appendTask = new HashMap<>(restored.appends());
            TaskManager.taskGuesses = new HashMap<>(restored.guesses());
            SecretKeeper.pendingConfirmationTasks.clear();
            SecretKeeper.pendingConfirmationTasks.addAll(restored.pending());
            restored = null;
        }
        SecretKeeper.secretKeeperBeingUsed = false;
        season.setSecretTasks(this);
        context.own(() -> {
            season.setSecretTasks(null);
            SecretKeeper.secretKeeperBeingUsed = false;
            TaskScheduler.schedulePriorityTask(1, () -> PlayerUtils.getAllPlayers().forEach(CustomSecretTasks::removeExpiredBooks));
        });
        PlayerUtils.getAllPlayers().forEach(CustomSecretTasks::removeExpiredBooks);
    }

    @Override public void onSessionTick() {
        SecretKeeper.tick();
        if (context.clock().elapsedTicks() < assignmentTick) return;
        TaskManager.tasksChosen = true;
        for (ServerPlayer player : LifeSeries.livesManager.getAlivePlayers()) {
            UUID id = SubInManager.getOrSub(player);
            if (!TaskManager.tasksChosenFor.contains(id) && TaskManager.getPlayersTaskBook(player) == null) {
                TaskManager.chooseTasks(List.of(player), null);
            }
        }
    }

    @Override public String saveState() {
        return GSON.toJson(new State(generation, TaskManager.tasksChosen, Set.copyOf(TaskManager.tasksChosenFor),
                Set.copyOf(TaskManager.submittedOrFailed), Set.copyOf(TaskManager.infectedPlayers),
                Map.copyOf(TaskManager.assignedTasks), Map.copyOf(TaskManager.preAssignedTasks),
                Map.copyOf(TaskManager.appendTask), Map.copyOf(TaskManager.taskGuesses),
                List.copyOf(SecretKeeper.pendingConfirmationTasks)));
    }

    @Override public void restoreState(String state) {
        restored = GSON.fromJson(state, State.class);
        generation = restored.generation();
    }

    public boolean isInfected(ServerPlayer player) {
        return TaskManager.infectedPlayers.contains(SubInManager.getOrSub(player));
    }

    public void onPlayerRespawn(ServerPlayer player) {
        UUID id = SubInManager.getOrSub(player);
        if (((IPlayer) player).ls$isOnLastLife(false) && TaskManager.submittedOrFailed.contains(id)
                && TaskManager.getPlayersTaskBook(player) == null && !LifeSeries.currentSession.isFinale()) {
            TaskManager.chooseTasks(List.of(player), TaskTypes.RED);
        }
    }

    static void markBook(ItemStack book) {
        var active = active();
        if (active != null) ItemStackUtils.setCustomComponentString(book, BOOK_RUN, active.generation.toString());
    }

    static boolean acceptsBook(ItemStack book) {
        if (!ItemStackUtils.hasCustomComponentEntry(book, "SecretTask")) return false;
        String id = ItemStackUtils.getCustomComponentString(book, BOOK_RUN);
        var active = active();
        if (LifeSeries.currentSeason instanceof CustomLife) return active != null && active.generation.toString().equals(id);
        return id == null || id.isEmpty();
    }

    public static void removeExpiredBooks(ServerPlayer player) {
        List<ItemStack> stale = new ArrayList<>();
        for (ItemStack book : PlayerUtils.getPlayerInventory(player)) {
            if (ItemStackUtils.hasCustomComponentEntry(book, BOOK_RUN) && !acceptsBook(book)) stale.add(book);
        }
        stale.forEach(book -> PlayerUtils.clearItemStack(player, book));
    }

    ItemSpawner loot() {
        return loot;
    }

    static void penalize(ServerPlayer player, int amount) {
        if (amount >= 0 || !player.isAlive()) return;
        float remaining = player.getHealth() + amount;
        if (remaining > 0) {
            player.setHealth(remaining);
            return;
        }
        //? if <= 1.21 {
        /*player.kill();
        *///?} else {
        player.kill(((IPlayer) player).ls$getServerLevel());
        //?}
    }

    private record State(UUID generation, boolean chosen, Set<UUID> chosenFor, Set<UUID> completed,
                         Set<UUID> infected, Map<UUID, Task> assigned, Map<UUID, Task> preAssigned,
                         Map<UUID, String> appends, Map<UUID, List<TaskManager.TaskGuess>> guesses,
                         List<UUID> pending) {}
}
