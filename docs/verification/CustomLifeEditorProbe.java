package net.mat0u5.lifeseries.events;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLife;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.InBetweenInstance;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.InBetweenManager;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.trivia.InBetweenTriviaManager;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileCodec;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.mat0u5.lifeseries.seasons.twist.EditorAction;
import net.mat0u5.lifeseries.seasons.twist.EditorActionType;
import net.mat0u5.lifeseries.seasons.twist.EditorReview;
import net.mat0u5.lifeseries.seasons.twist.EditorState;
import net.mat0u5.lifeseries.seasons.twist.EditorTwist;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.util.SeasonChanger;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.matlib.network.packets.StringListPayload;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.ServerConnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundClientInformationPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.configuration.ClientConfigurationPacketListener;
import net.minecraft.network.protocol.configuration.ConfigurationProtocols;
import net.minecraft.network.protocol.configuration.ServerboundFinishConfigurationPacket;
import net.minecraft.network.protocol.configuration.ServerboundSelectKnownPacks;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.network.protocol.login.ClientLoginPacketListener;
import net.minecraft.network.protocol.login.ClientboundCustomQueryPacket;
import net.minecraft.network.protocol.login.ClientboundSetupCompressionPacket;
import net.minecraft.network.protocol.login.ServerboundCustomQueryAnswerPacket;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.network.protocol.login.ServerboundLoginAcknowledgedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.EventLoopGroupHolder;

import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Sends the executor GUI's packets from headless clients and checks what the server answers and changes. */
final class CustomLifeEditorProbe {
    private static final String STATE = "CUSTOM_LIFE_EDITOR_STATE";
    private static final String REVIEW = "CUSTOM_LIFE_EDITOR_REVIEW";
    private static final String REQUEST = "CUSTOM_LIFE_EDITOR_REQUEST";
    private static final String ADMIN = "EditorAdmin";
    private static final String GUEST = "EditorGuest";

    private final MinecraftServer server;
    private final Map<String, Connection> clients = new HashMap<>();
    private final Map<String, Map<String, List<String>>> received = new HashMap<>();
    private final Deque<Step> steps = new ArrayDeque<>();

    private CustomLifeEditorProbe(MinecraftServer server) {
        this.server = server;
    }

    static void start(MinecraftServer server) {
        var probe = new CustomLifeEditorProbe(server);

        probe.then(40, () -> LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false));
        probe.join(ADMIN);
        probe.join(GUEST);
        probe.then(5, () -> probe.command("op " + ADMIN));
        probe.planAuthorization();
        probe.planRevisions();
        probe.planValidation();
        probe.planPreview();
        probe.planBindings();
        probe.planReopen();
        probe.planActions();
        probe.planStrategies();
        probe.planPreset();
        probe.runNext();
    }

    private void planAuthorization() {
        then(5, () -> request(GUEST, apply(0, base())));
        then(10, () -> {
            check(profiles().isEmpty(), "an ordinary player cannot apply");
            check(!received.containsKey(GUEST) || !received.get(GUEST).containsKey(REVIEW), "an ordinary player gets no answer");
            request(GUEST, List.of("OPEN"));
        });
        then(10, () -> {
            check(!received.containsKey(GUEST) || !received.get(GUEST).containsKey(STATE), "an ordinary player sees no state");
            passed("non-admin packets are ignored");
        });
    }

    private void planRevisions() {
        open();
        then(10, () -> {
            var state = state();
            check(state.revision() == 0, "no profile means revision 0");
            check(state.warnings().stream().anyMatch(line -> line.startsWith("No profile is saved")), "missing profile warning");
            check(state.profile().containsKey("ownership.count_based_lives"), "a draft is offered");
            request(ADMIN, apply(0, base()));
        });
        then(10, () -> {
            check(review().applied(), "first apply: " + review().lines());
            check(revision() == 1 && state().revision() == 1, "revision 1 is created and sent back");
            passed("first apply creates revision 1");
            request(ADMIN, apply(0, base().with("time_dilation", TwistOwnership.PERSISTENT)));
        });
        then(10, () -> {
            check(!review().applied() && mentions("changed since"), "stale apply is refused: " + review().lines());
            check(revision() == 1 && saved().equals(base().profile()), "stale apply changes nothing");
            request(ADMIN, preview(0, base()));
        });
        then(10, () -> {
            check(!review().valid() && mentions("changed since"), "stale preview reports the conflict");
            passed("stale revision is refused");
        });
    }

    private void planValidation() {
        refuse("conflict", base().with("time_based_lives", TwistOwnership.PERSISTENT));
        refuse("missing dependency", base().without("earned_abilities"));
        refuse("bad value", base().setting("earned_abilities", "equip_cap", new CustomLifeProfile.WholeNumber(-1)));
        then(1, () -> passed("invalid drafts change nothing"));
    }

    private void refuse(String label, Draft draft) {
        then(1, () -> request(ADMIN, preview(1, draft)));
        then(10, () -> {
            check(!review().valid() && !review().lines().isEmpty(), label + " fails preview: " + review().lines());
            request(ADMIN, apply(1, draft));
        });
        then(10, () -> {
            check(!review().applied(), label + " fails apply");
            check(revision() == 1 && saved().equals(base().profile()), label + " changes nothing");
        });
    }

    private void planPreview() {
        then(1, () -> request(ADMIN, preview(1, base().with("time_dilation", TwistOwnership.PERSISTENT))));
        then(10, () -> {
            check(review().valid() && !review().applied(), "valid preview: " + review().lines());
            check(mentions("time_dilation: disabled -> persistent"), "preview describes the change");
            check(revision() == 1 && saved().equals(base().profile()), "preview changes nothing");
            passed("preview changes nothing");
            request(ADMIN, preview(1, base().without("in_between").without("trivia_bot")));
        });
        then(10, () -> {
            check(mentions("Warning: open In-Between visits"), "visit warning: " + review().lines());
            check(mentions("Warning: unanswered Trivia Bot"), "Trivia warning: " + review().lines());
            passed("preview warns about cancellations");
        });
    }

    private void planBindings() {
        then(1, () -> request(ADMIN, apply(1, base().with("boogeyman", TwistOwnership.ROTATING))));
        then(10, () -> {
            check(!review().applied() && mentions("persistent ownership"), "persistent-only twist: " + review().lines());
            check(modes("boogeyman").equals(List.of(TwistOwnership.DISABLED, TwistOwnership.PERSISTENT)), "no rotating offer");
            check(modes("time_dilation").contains(TwistOwnership.ROTATING), "rotatable twist offers rotation");
            passed("persistent-only twists offer no invalid ownership");
            checkOfferedBindings(new ArrayDeque<>(offers()));
        });
    }

    private List<Offer> offers() {
        List<Offer> offers = new ArrayList<>();
        for (EditorTwist twist : state().twists()) {
            for (TwistOwnership mode : twist.modes()) {
                if (mode != TwistOwnership.DISABLED) offers.add(new Offer(twist.id(), mode));
            }
        }
        check(offers.size() >= state().twists().size(), "every twist offers a mode on this version");
        return offers;
    }

    private void checkOfferedBindings(Deque<Offer> offers) {
        var offer = offers.poll();
        if (offer == null) {
            steps.addFirst(new Step(1, () -> passed("every offered twist mode has a runtime binding")));
            return;
        }
        var draft = offer.twist().equals("time_based_lives")
                ? base().without("count_based_lives").without("earned_abilities").without("in_between").without("trivia_bot")
                : base();
        var candidate = draft.with(offer.twist(), offer.mode());

        if (offer.twist().equals("red_winter")) candidate = candidate.with("winter_progression", TwistOwnership.PERSISTENT);

        if (offer.twist().equals("callback")) {
            candidate = candidate
                    .put(CustomLifeProfileCodec.ROTATION_ENABLED, Boolean.toString(true))
                    .with("time_dilation", TwistOwnership.ROTATING);
        }
        request(ADMIN, preview(1, candidate));
        steps.addFirst(new Step(10, () -> {
            check(review().valid(), offer + " previews as valid: " + review().lines());
            checkOfferedBindings(offers);
        }));
    }

    private void planReopen() {
        var draft = base()
                .with("time_dilation", TwistOwnership.PERSISTENT)
                .setting("earned_abilities", "equip_cap", new CustomLifeProfile.WholeNumber(2));
        then(1, () -> request(ADMIN, apply(1, draft)));
        then(10, () -> check(review().applied(), "settings apply: " + review().lines()));
        then(1, () -> received.clear());
        open();
        then(10, () -> {
            check(state().revision() == 2 && state().profile().equals(draft.entries()), "reopened: " + state().profile());
            passed("a saved profile reopens unchanged");
        });
    }

    private void planActions() {
        var actions = base()
                .with("boogeyman", TwistOwnership.PERSISTENT)
                .with("nice_naughty_voting", TwistOwnership.PERSISTENT);
        then(1, () -> request(ADMIN, apply(2, actions)));
        then(10, () -> {
            check(review().applied(), "action profile: " + review().lines());
            check(LifeSeries.currentSession.sessionStart(), "session starts");
            LifeSeries.livesManager.setPlayerLives(player(ADMIN), 4);
            LifeSeries.livesManager.setPlayerLives(player(GUEST), 4);
        });
        then(5, () -> request(ADMIN, preview(3, actions
                .without("count_based_lives")
                .with("time_based_lives", TwistOwnership.PERSISTENT))));
        then(10, () -> {
            check(!review().valid() && mentions("requires a new session"), "life unit change: " + review().lines());
            check(revision() == 3 && saved().equals(actions.profile()), "a refused live preview changes nothing");
            passed("a running session refuses a life unit change");
        });
        join("EditorVictim");
        open();
        then(10, () -> {
            check(offered(EditorActionType.OBJECTIVE) && offered(EditorActionType.VOTE), "choices: " + state().actions());
            request(ADMIN, List.of("ACTION", "OBJECTIVE", "boogeyman"));
        });
        then(10, () -> {
            check(revision() == 4, "an objective choice saves a new revision, revision " + revision());
            request(ADMIN, List.of("ACTION", "VOTE", "true"));
        });
        then(10, () -> {
            check(custom().openVote(player(ADMIN)), "the vote opens");
            passed("objective and vote buttons act");
        });

        die("EditorVictim", 0);
        then(5, () -> request(GUEST, List.of("ACTION", "CANCEL_VISIT", id("EditorVictim").toString())));
        then(10, () -> {
            check(inside("EditorVictim"), "an ordinary player cannot cancel a visit");
            request(ADMIN, List.of("OPEN"));
        });
        then(10, () -> {
            check(offered(EditorActionType.CANCEL_VISIT), "cancel visit is offered: " + state().actions());
            request(ADMIN, List.of("ACTION", "CANCEL_VISIT", id("EditorVictim").toString()));
        });
        then(10, () -> {
            check(!inside("EditorVictim"), "the visit is cancelled");
            check(!offered(EditorActionType.CANCEL_VISIT), "the refreshed state drops the action");
            passed("a visit can be cancelled");
        });

        die("EditorVictim", 2);
        then(5, () -> {
            var instance = instance("EditorVictim");
            instance.loadedTicks = InBetweenTriviaManager.INTRO_DELAY;
            instance.triviaTicks = InBetweenTriviaManager.LIGHTS_ON - 1;
        });
        then(5, () -> instance("EditorVictim").triviaTicks = InBetweenTriviaManager.BOT_SPAWN - 1);
        then(10, () -> {
            check(InBetweenTriviaManager.blocksExit(instance("EditorVictim")), "a Trivia Bot blocks the exit");
            request(ADMIN, List.of("ACTION", "CANCEL_TRIVIA", id("EditorVictim").toString()));
        });
        then(10, () -> {
            check(!InBetweenTriviaManager.blocksExit(instance("EditorVictim")), "cancelling Trivia opens the exit");
            passed("a Trivia Bot can be cancelled");
            custom().cancelVisit(player("EditorVictim"));
            LifeSeries.currentSession.sessionEnd();
        });
    }

    private void planStrategies() {
        var nighttimeOff = CustomLifeProfileCodec.settingKey("trivia_bot", "nighttime");
        var disabled = CustomLifeProfileCodec.flag(false);

        then(20, () -> request(ADMIN, apply(revision(), base())));
        then(10, () -> {
            check(review().applied(), "strategy base: " + review().lines());
            request(ADMIN, preview(revision(), base().put(nighttimeOff, disabled)));
        });
        then(10, () -> {
            check(mentions("Warning: nighttime Trivia"), "turned off strategy warns: " + review().lines());
            request(ADMIN, apply(revision(), base().without("trivia_bot")));
        });
        then(10, () -> {
            check(review().applied(), "Trivia removed: " + review().lines());
            request(ADMIN, preview(revision(), base().put(nighttimeOff, disabled)));
        });
        then(10, () -> {
            check(review().valid() && !mentions("Warning: nighttime Trivia"), "new Trivia cancels nothing: " + review().lines());
            passed("only a kept Trivia Bot warns about a turned off strategy");
        });
    }

    private void planPreset() {
        then(20, () -> {
            clients.remove("EditorVictim").disconnect(Component.literal("Probe switches season"));
            SeasonChanger.initializeSeason(Seasons.LIMITED_LIFE);
            LifeSeries.currentSeason.initialize();
            received.clear();
            request(ADMIN, List.of("OPEN"));
        });
        then(10, () -> {
            check(state().warnings().stream().anyMatch(line -> line.startsWith("Custom Life is not selected")), "preset warning");
            check(state().actions().isEmpty(), "a preset offers no actions");
            request(ADMIN, apply(state().revision(), base()));
        });
        then(10, () -> {
            check(review().applied() && saved().equals(base().profile()), "the profile is saved: " + review().lines());
            check(LifeSeries.currentSeason.getSeason() == Seasons.LIMITED_LIFE, "the preset keeps running");
            passed("apply under a preset only saves");
            System.out.println("CUSTOM_LIFE_EDITOR_PASS");
            stop();
        });
    }

    private static Draft base() {
        Map<String, String> entries = new LinkedHashMap<>();
        entries.put(CustomLifeProfileCodec.SCHEMA, Integer.toString(CustomLifeProfile.CURRENT_SCHEMA_VERSION));
        entries.put(CustomLifeProfileCodec.ID, "editor-probe");
        entries.put(CustomLifeProfileCodec.ROTATION_ENABLED, Boolean.toString(false));
        entries.put(CustomLifeProfileCodec.ROTATION_MAX, Integer.toString(1));
        return new Draft(entries)
                .with("count_based_lives", TwistOwnership.PERSISTENT)
                .with("earned_abilities", TwistOwnership.PERSISTENT)
                .with("in_between", TwistOwnership.PERSISTENT)
                .with("trivia_bot", TwistOwnership.PERSISTENT);
    }

    private static List<String> preview(long revision, Draft draft) { return draft.request("PREVIEW", revision); }

    private static List<String> apply(long revision, Draft draft) { return draft.request("APPLY", revision); }

    private void open() {
        then(1, () -> request(ADMIN, List.of("OPEN")));
    }

    private void request(String name, List<String> body) {
        var payload = new StringListPayload(REQUEST, new ArrayList<>(body));
        clients.get(name).send(new ServerboundCustomPayloadPacket(payload));
    }

    private EditorState state() {
        return EditorState.decode(answer(STATE));
    }

    private EditorReview review() {
        return EditorReview.decode(answer(REVIEW));
    }

    private List<String> answer(String type) {
        var answer = received.getOrDefault(ADMIN, Map.of()).get(type);
        check(answer != null, "the server answered with " + type);
        return answer;
    }

    private boolean mentions(String text) {
        return review()
                .lines()
                .stream()
                .anyMatch(line -> line.contains(text));
    }

    private boolean offered(EditorActionType type) {
        return state()
                .actions()
                .stream()
                .map(EditorAction::type)
                .anyMatch(type::equals);
    }

    private List<TwistOwnership> modes(String twist) {
        return state()
                .twists()
                .stream()
                .filter(value -> value.id().equals(twist))
                .findFirst()
                .orElseThrow()
                .modes();
    }

    private java.util.Optional<CustomLifeProfileStore.SavedProfile> profiles() {
        try {
            return CustomLifeProfileConfig
                    .profiles(server)
                    .read();
        } catch (IOException failure) {
            throw new AssertionError(failure);
        }
    }

    private long revision() {
        return profiles()
                .map(CustomLifeProfileStore.SavedProfile::revision)
                .orElse(0L);
    }

    private CustomLifeProfile saved() {
        return profiles()
                .orElseThrow()
                .profile();
    }

    private static CustomLife custom() {
        return (CustomLife) LifeSeries.currentSeason;
    }

    private ServerPlayer player(String name) {
        return server.getPlayerList().getPlayerByName(name);
    }

    private UUID id(String name) {
        return player(name).getUUID();
    }

    private boolean inside(String name) {
        return InBetweenManager.isInInBetween(player(name));
    }

    private InBetweenInstance instance(String name) {
        return InBetweenManager.getInstance(player(name));
    }

    private void command(String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }

    private void die(String name, int deathsBefore) {
        then(20, () -> {
            var player = player(name);
            LifeSeries.livesManager.setPlayerLives(player, 4);
            custom().setDeaths(player, deathsBefore);
        });
        then(20, () -> {
            var player = player(name);
            player.hurtServer(player.level(), player.damageSources().genericKill(), 1000);
        });
        then(5, () -> respawn(name));
        then(5, () -> respawn(name));
        then(30, () -> check(inside(name), "a death enters the In-Between"));
    }

    private void respawn(String name) {
        var player = player(name);
        if (player == null || player.isAlive()) return;
        player.connection.handleClientCommand(
                new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
    }

    private void join(String name) {
        then(1, () -> {
            connect(name);
            awaitLoaded(name, 15);
        });
    }

    private void awaitLoaded(String name, int attempts) {
        steps.addFirst(new Step(20, () -> {
            var player = player(name);

            if (player == null || !player.connection.hasClientLoaded()) {
                check(attempts > 0, "client joins: " + name);
                awaitLoaded(name, attempts - 1);
            }
        }));
    }

    private void then(int ticks, Checked task) {
        steps.add(new Step(ticks, task));
    }

    private void runNext() {
        var step = steps.poll();
        if (step == null) return;
        TaskScheduler.schedulePriorityTask(step.ticks(), () -> {
            try {
                step.task().run();
                runNext();
            } catch (Throwable failure) {
                System.out.println("CUSTOM_LIFE_EDITOR_FAILED");
                failure.printStackTrace();
                stop();
            }
        });
    }

    private void stop() {
        clients.values().forEach(connection -> connection.disconnect(Component.literal("Probe finished")));
        server.halt(false);
    }

    private static void passed(String label) {
        System.out.println("CUSTOM_LIFE_EDITOR_OK " + label);
    }

    private static void check(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }

    private void connect(String name) {
        var address = new InetSocketAddress("127.0.0.1", server.getPort());
        Connection connection = Connection.connectToServer(address, EventLoopGroupHolder.remote(false), null);
        clients.put(name, connection);
        connection.initiateServerboundPlayConnection(ServerConnectionDetails.plain(address),
                listener(ClientLoginPacketListener.class, (method, packet) -> {
                    switch (method) {
                        case "handleCustomQuery" -> connection.send(new ServerboundCustomQueryAnswerPacket(
                                ((ClientboundCustomQueryPacket) packet).transactionId(), null));
                        case "handleCompression" -> connection.setupCompression(
                                ((ClientboundSetupCompressionPacket) packet).compressionThreshold(), false);
                        case "handleLoginFinished" -> configure(name, connection);
                        default -> { }
                    }
                }));
        connection.send(new ServerboundHelloPacket(name, UUID.randomUUID()));
    }

    private void configure(String name, Connection connection) {
        connection.setupInboundProtocol(ConfigurationProtocols.CLIENTBOUND,
                listener(ClientConfigurationPacketListener.class, (method, packet) -> {
                    switch (method) {
                        case "handleSelectKnownPacks" -> connection.send(new ServerboundSelectKnownPacks(List.of()));
                        case "handleConfigurationFinished" -> enterPlay(name, connection);
                        case "handleKeepAlive" -> connection.send(
                                new ServerboundKeepAlivePacket(((ClientboundKeepAlivePacket) packet).getId()));
                        default -> { }
                    }
                }));
        connection.send(ServerboundLoginAcknowledgedPacket.INSTANCE);
        connection.setupOutboundProtocol(ConfigurationProtocols.SERVERBOUND);
        connection.send(new ServerboundClientInformationPacket(ClientInformation.createDefault()));
    }

    private void enterPlay(String name, Connection connection) {
        var decorator = RegistryFriendlyByteBuf.decorator(server.registryAccess());
        connection.setupInboundProtocol(GameProtocols.CLIENTBOUND_TEMPLATE.bind(decorator),
                listener(ClientGamePacketListener.class, (method, packet) -> {
                    switch (method) {
                        case "handleLogin" -> connection.send(new ServerboundPlayerLoadedPacket());
                        case "handleMovePlayer" -> {
                            var teleport = (ClientboundPlayerPositionPacket) packet;
                            var pos = teleport.change().position();
                            connection.send(new ServerboundAcceptTeleportationPacket(teleport.id(),
                                    pos.x, pos.y, pos.z, teleport.change().yRot(), teleport.change().xRot()));
                        }
                        case "handleKeepAlive" -> connection.send(
                                new ServerboundKeepAlivePacket(((ClientboundKeepAlivePacket) packet).getId()));
                        case "handleCustomPayload" -> record(name, (ClientboundCustomPayloadPacket) packet);
                        default -> { }
                    }
                }));
        connection.send(ServerboundFinishConfigurationPacket.INSTANCE);
        connection.setupOutboundProtocol(GameProtocols.SERVERBOUND_TEMPLATE.bind(decorator, new GameProtocols.Context() {
            @Override public boolean hasInfiniteMaterials() { return false; }
            @Override public boolean canUseCommandBlocks() { return false; }
        }));
    }

    /** Packets arrive on the network thread, the steps read them on the server thread. */
    private void record(String name, ClientboundCustomPayloadPacket packet) {
        if (!(packet.payload() instanceof StringListPayload payload)) return;
        server.execute(() -> received
                .computeIfAbsent(name, ignored -> new HashMap<>())
                .put(payload.name(), List.copyOf(payload.value())));
    }

    @SuppressWarnings("unchecked")
    private static <T> T listener(Class<T> type, PacketHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
            return switch (method.getName()) {
                case "flow" -> PacketFlow.CLIENTBOUND;
                case "isAcceptingMessages" -> true;
                case "onPacketError" -> throw (Exception) args[1];
                case "toString" -> type.getSimpleName() + " probe";
                default -> {
                    handler.handle(method.getName(), args == null ? null : args[0]);
                    yield null;
                }
            };
        });
    }

    private record Draft(Map<String, String> entries) {
        private Draft with(String twist, TwistOwnership ownership) {
            return put(CustomLifeProfileCodec.OWNERSHIP_PREFIX + twist, ownership.name());
        }

        private Draft without(String twist) {
            var next = new LinkedHashMap<>(entries);
            next.remove(CustomLifeProfileCodec.OWNERSHIP_PREFIX + twist);
            return new Draft(next);
        }

        private Draft setting(String twist, String key, CustomLifeProfile.WholeNumber value) {
            return put(CustomLifeProfileCodec.settingKey(twist, key), CustomLifeProfileCodec.whole(Long.toString(value.value())));
        }

        private Draft put(String key, String value) {
            var next = new LinkedHashMap<>(entries);
            next.put(key, value);
            return new Draft(next);
        }

        private CustomLifeProfile profile() {
            return CustomLifeProfileCodec.fromEntries(entries);
        }

        private List<String> request(String type, long revision) {
            List<String> request = new ArrayList<>();
            request.add(type);
            request.add(Long.toString(revision));
            entries.forEach((key, value) -> request.add(key + "=" + value));
            return request;
        }
    }

    private record Offer(
            String twist,
            TwistOwnership mode) {}

    private record Step(
            int ticks,
            Checked task) {}

    private interface Checked {
        void run() throws Exception;
    }

    private interface PacketHandler {
        void handle(String method, Object packet);
    }
}
