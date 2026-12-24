package tr.nova.tiktokbox;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.command.argument.BlockStateArgumentType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public final class NovaTikTokBox implements ModInitializer {
    private static final Map<String, BoxData> BOXES = new ConcurrentHashMap<>();
    private static final Map<String, String> EVENT_BINDINGS = new ConcurrentHashMap<>();
    private static final Map<String, Integer> FOLLOWERS = new ConcurrentHashMap<>();
    private static final Map<String, Integer> GIFTERS = new ConcurrentHashMap<>();
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private static final AtomicBoolean CONNECTING = new AtomicBoolean(false);
    private static volatile WebSocket socket;
    private static volatile boolean connected = false;
    private static volatile boolean enabled = true;
    private static volatile String endpoint = "ws://127.0.0.1:21213/";
    private static Path configFile;
    private static int reconnectTicks = 0;

    @Override
    public void onInitialize() {
        loadConfig();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            var root = CommandManager.literal("novabox").requires(s -> s.hasPermissionLevel(2));

            root.then(CommandManager.literal("create")
                    .then(CommandManager.argument("width", IntegerArgumentType.integer(3, 32))
                    .then(CommandManager.argument("height", IntegerArgumentType.integer(5, 32))
                    .executes(ctx -> create(ctx.getSource(),
                            IntegerArgumentType.getInteger(ctx, "width"),
                            IntegerArgumentType.getInteger(ctx, "height"))))));

            root.then(CommandManager.literal("layer")
                    .then(CommandManager.argument("index", IntegerArgumentType.integer(1, 3))
                    .then(CommandManager.argument("block", BlockStateArgumentType.blockState(registryAccess))
                    .executes(ctx -> setLayer(ctx.getSource(),
                            IntegerArgumentType.getInteger(ctx, "index"),
                            BlockStateArgumentType.getBlockState(ctx, "block").getBlockState())))));

            root.then(CommandManager.literal("wall")
                    .then(CommandManager.argument("block", BlockStateArgumentType.blockState(registryAccess))
                    .executes(ctx -> setShell(ctx.getSource(), 0,
                            BlockStateArgumentType.getBlockState(ctx, "block").getBlockState()))));
            root.then(CommandManager.literal("floor")
                    .then(CommandManager.argument("block", BlockStateArgumentType.blockState(registryAccess))
                    .executes(ctx -> setShell(ctx.getSource(), 1,
                            BlockStateArgumentType.getBlockState(ctx, "block").getBlockState()))));
            root.then(CommandManager.literal("ceiling")
                    .then(CommandManager.argument("block", BlockStateArgumentType.blockState(registryAccess))
                    .executes(ctx -> setShell(ctx.getSource(), 2,
                            BlockStateArgumentType.getBlockState(ctx, "block").getBlockState()))));

            root.then(CommandManager.literal("fill").executes(ctx -> fill(ctx.getSource())));
            root.then(CommandManager.literal("clear").executes(ctx -> clear(ctx.getSource(), false)));
            root.then(CommandManager.literal("stop").executes(ctx -> clear(ctx.getSource(), false)));
            root.then(CommandManager.literal("delete").executes(ctx -> clear(ctx.getSource(), true)));
            root.then(CommandManager.literal("reset").executes(ctx -> reset(ctx.getSource())));
            root.then(CommandManager.literal("status").executes(ctx -> status(ctx.getSource())));
            root.then(CommandManager.literal("autoreplace").executes(ctx -> toggleAutoReplace(ctx.getSource())));
            root.then(CommandManager.literal("glass").executes(ctx -> setLayer(ctx.getSource(), 1, Blocks.GLASS.getDefaultState())));
            root.then(CommandManager.literal("wood").executes(ctx -> setLayer(ctx.getSource(), 1, Blocks.OAK_PLANKS.getDefaultState())));
            root.then(CommandManager.literal("rock").executes(ctx -> setLayer(ctx.getSource(), 1, Blocks.STONE.getDefaultState())));

            root.then(CommandManager.literal("bind")
                    .then(CommandManager.argument("event", StringArgumentType.string())
                    .then(CommandManager.argument("action", StringArgumentType.word())
                    .executes(ctx -> bind(ctx.getSource(),
                            StringArgumentType.getString(ctx, "event"),
                            StringArgumentType.getString(ctx, "action"))))));

            root.then(CommandManager.literal("connect").executes(ctx -> connectCommand(ctx.getSource())));
            root.then(CommandManager.literal("disconnect").executes(ctx -> disconnectCommand(ctx.getSource())));
            root.then(CommandManager.literal("leaderboard").executes(ctx -> leaderboard(ctx.getSource())));
            root.then(CommandManager.literal("burst").executes(ctx -> runAction(ctx.getSource(), "burst", "Komut")));
            root.then(CommandManager.literal("sparkburst").executes(ctx -> runAction(ctx.getSource(), "sparkburst", "Komut")));
            root.then(CommandManager.literal("rainbow").executes(ctx -> runAction(ctx.getSource(), "rainbow", "Komut")));
            root.then(CommandManager.literal("jail").executes(ctx -> runAction(ctx.getSource(), "prison", "Komut")));
            root.then(CommandManager.literal("tp").executes(ctx -> teleportToBox(ctx.getSource())));
            root.then(CommandManager.literal("help").executes(ctx -> help(ctx.getSource())));
            dispatcher.register(root);
        });

        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!(world instanceof ServerWorld serverWorld)) return ActionResult.PASS;
            BoxData box = BOXES.get(serverWorld.getRegistryKey().getValue().toString());
            if (box == null || !box.autoReplace) return ActionResult.PASS;
            BlockPos target = hit.getBlockPos().offset(hit.getSide());
            if (!box.isInsideInterior(target)) return ActionResult.PASS;
            int layer = box.layerAt(target.getY());
            serverWorld.setBlockState(target, box.layers[layer], Block.NOTIFY_ALL);
            return ActionResult.SUCCESS;
        });

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            reconnectTicks = 0;
            connect(server);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> disconnect());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (enabled && !connected && !CONNECTING.get() && ++reconnectTicks >= 100) {
                reconnectTicks = 0;
                connect(server);
            }
        });
    }

    private static int create(ServerCommandSource source, int width, int height) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        ServerWorld world = source.getWorld();
        BlockPos origin = player.getBlockPos();
        int minX = origin.getX() - width / 2;
        int minY = origin.getY() + 1;
        int minZ = origin.getZ() - width / 2;
        BoxData box = new BoxData(minX, minY, minZ, width, height);
        BOXES.put(key(world), box);
        build(world, box);
        source.sendFeedback(() -> Text.literal("§aNOVA TikTok kutusu kuruldu: " + width + "x" + height + "x" + width + " | 3 katman | otomatik blok yenileme açık."), true);
        return 1;
    }

    private static void build(ServerWorld world, BoxData box) {
        int innerHeight = box.height - 2;
        for (int x = 0; x < box.width; x++) {
            for (int y = 0; y < box.height; y++) {
                for (int z = 0; z < box.width; z++) {
                    BlockState state;
                    if (y == 0) state = box.floor;
                    else if (y == box.height - 1) state = box.ceiling;
                    else if (x == 0 || x == box.width - 1 || z == 0 || z == box.width - 1) state = box.wall;
                    else state = box.layers[Math.min(2, ((y - 1) * 3) / innerHeight)];
                    world.setBlockState(new BlockPos(box.minX + x, box.minY + y, box.minZ + z), state, Block.NOTIFY_ALL);
                }
            }
        }
    }

    private static int setLayer(ServerCommandSource source, int index, BlockState state) {
        BoxData box = getBox(source);
        if (box == null) return noBox(source);
        box.layers[index - 1] = state;
        fillLayer(source.getWorld(), box, index - 1);
        source.sendFeedback(() -> Text.literal("§a" + index + ". katman: " + state.getBlock().getName().getString()), true);
        return 1;
    }

    private static int setShell(ServerCommandSource source, int part, BlockState state) {
        BoxData box = getBox(source);
        if (box == null) return noBox(source);
        if (part == 0) box.wall = state;
        else if (part == 1) box.floor = state;
        else box.ceiling = state;
        build(source.getWorld(), box);
        source.sendFeedback(() -> Text.literal("§aKutu dış yapısı güncellendi: " + state.getBlock().getName().getString()), true);
        return 1;
    }

    private static void fillLayer(ServerWorld world, BoxData box, int layer) {
        int innerHeight = box.height - 2;
        for (int y = 1; y <= innerHeight; y++) {
            if (Math.min(2, ((y - 1) * 3) / innerHeight) != layer) continue;
            for (int x = 1; x < box.width - 1; x++) {
                for (int z = 1; z < box.width - 1; z++) {
                    world.setBlockState(new BlockPos(box.minX + x, box.minY + y, box.minZ + z), box.layers[layer], Block.NOTIFY_ALL);
                }
            }
        }
    }

    private static int fill(ServerCommandSource source) {
        BoxData box = getBox(source);
        if (box == null) return noBox(source);
        build(source.getWorld(), box);
        source.sendFeedback(() -> Text.literal("§aKutu üç seçili katmanla tamamen dolduruldu."), true);
        return 1;
    }

    private static int clear(ServerCommandSource source, boolean delete) {
        BoxData box = getBox(source);
        if (box == null) return noBox(source);
        ServerWorld world = source.getWorld();
        for (int x = 0; x < box.width; x++) for (int y = 0; y < box.height; y++) for (int z = 0; z < box.width; z++) {
            world.setBlockState(new BlockPos(box.minX + x, box.minY + y, box.minZ + z), Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
        }
        if (delete) BOXES.remove(key(world));
        source.sendFeedback(() -> Text.literal(delete ? "§cKutu kaldırıldı." : "§eKutu temizlendi."), true);
        return 1;
    }

    private static int reset(ServerCommandSource source) {
        BoxData box = getBox(source);
        if (box == null) return noBox(source);
        box.layers[0] = Blocks.SLIME_BLOCK.getDefaultState();
        box.layers[1] = Blocks.GOLD_BLOCK.getDefaultState();
        box.layers[2] = Blocks.DIAMOND_BLOCK.getDefaultState();
        build(source.getWorld(), box);
        source.sendFeedback(() -> Text.literal("§aVarsayılan slime/altın/elmas katmanları geri yüklendi."), true);
        return 1;
    }

    private static int status(ServerCommandSource source) {
        BoxData box = getBox(source);
        if (box == null) return noBox(source);
        source.sendFeedback(() -> Text.literal("§bNOVA BOX §7| " + box.width + "x" + box.height + "x" + box.width
                + " | 1: " + box.layers[0].getBlock().getName().getString()
                + " | 2: " + box.layers[1].getBlock().getName().getString()
                + " | 3: " + box.layers[2].getBlock().getName().getString()
                + " | AutoReplace: " + (box.autoReplace ? "AÇIK" : "KAPALI")
                + " | TikFinity: " + (connected ? "BAĞLI" : "BAĞLANTI BEKLİYOR")), false);
        return 1;
    }

    private static int toggleAutoReplace(ServerCommandSource source) {
        BoxData box = getBox(source);
        if (box == null) return noBox(source);
        box.autoReplace = !box.autoReplace;
        source.sendFeedback(() -> Text.literal("§eOtomatik katman bloklama: " + (box.autoReplace ? "AÇIK" : "KAPALI")), true);
        return 1;
    }

    private static int bind(ServerCommandSource source, String event, String action) {
        Set<String> allowed = Set.of("layer1", "layer2", "layer3", "fill", "reset", "prison", "burst", "sparkburst", "rainbow");
        if (!allowed.contains(action.toLowerCase())) {
            source.sendError(Text.literal("Geçersiz eylem. İzin verilenler: " + String.join(", ", allowed)));
            return 0;
        }
        EVENT_BINDINGS.put(event.toLowerCase(), action.toLowerCase());
        saveConfig();
        source.sendFeedback(() -> Text.literal("§aTikFinity eşlemesi: " + event + " -> " + action), true);
        return 1;
    }

    private static int connectCommand(ServerCommandSource source) {
        enabled = true;
        connect(source.getServer());
        source.sendFeedback(() -> Text.literal("§eTikFinity bağlantısı başlatıldı: " + endpoint), false);
        return 1;
    }

    private static int disconnectCommand(ServerCommandSource source) {
        enabled = false;
        disconnect();
        source.sendFeedback(() -> Text.literal("§cTikFinity bağlantısı kapatıldı."), true);
        return 1;
    }

    private static int leaderboard(ServerCommandSource source) {
        source.sendFeedback(() -> Text.literal("§dTakipçi tablosu:"), false);
        FOLLOWERS.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(5)
                .forEach(e -> source.sendFeedback(() -> Text.literal("§7" + e.getKey() + " §f" + e.getValue() + " takip"), false));
        source.sendFeedback(() -> Text.literal("§6Hediye gönderenler:"), false);
        GIFTERS.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(5)
                .forEach(e -> source.sendFeedback(() -> Text.literal("§7" + e.getKey() + " §f" + e.getValue() + " hediye"), false));
        return 1;
    }

    private static int runAction(ServerCommandSource source, String action, String sender) {
        BoxData box = getBox(source);
        if (box == null) return noBox(source);
        applyAction(source.getWorld(), box, action, sender);
        source.sendFeedback(() -> Text.literal("§dNOVA etkinliği çalıştırıldı: " + action), true);
        return 1;
    }

    private static void applyAction(ServerWorld world, BoxData box, String action, String sender) {
        switch (action) {
            case "layer1" -> fillLayer(world, box, 0);
            case "layer2" -> fillLayer(world, box, 1);
            case "layer3" -> fillLayer(world, box, 2);
            case "fill" -> build(world, box);
            case "reset" -> {
                box.layers[0] = Blocks.SLIME_BLOCK.getDefaultState();
                box.layers[1] = Blocks.GOLD_BLOCK.getDefaultState();
                box.layers[2] = Blocks.DIAMOND_BLOCK.getDefaultState();
                build(world, box);
            }
            case "prison" -> jailNearest(world, box);
            case "burst" -> visualBurst(world, box, sender, 36);
            case "sparkburst" -> visualBurst(world, box, sender, 72);
            case "rainbow" -> {
                box.layers[0] = Blocks.RED_WOOL.getDefaultState();
                box.layers[1] = Blocks.YELLOW_WOOL.getDefaultState();
                box.layers[2] = Blocks.BLUE_WOOL.getDefaultState();
                build(world, box);
            }
            default -> { }
        }
    }

    private static void visualBurst(ServerWorld world, BoxData box, String sender, int count) {
        double x = box.minX + box.width / 2.0 + 0.5;
        double y = box.minY + box.height + 1.0;
        double z = box.minZ + box.width / 2.0 + 0.5;
        world.spawnParticles(net.minecraft.particle.ParticleTypes.END_ROD, x, y, z, count, 0.8, 0.7, 0.8, 0.08);
        world.getPlayers().forEach(p -> p.sendMessage(Text.literal("§d[TikTok] §f" + sender + " §7görsel efekt etkinliği gönderdi!"), false));
    }

    private static void jailNearest(ServerWorld world, BoxData box) {
        ServerPlayerEntity target = world.getPlayers().stream()
                .min(Comparator.comparingDouble(p -> p.squaredDistanceTo(box.minX + box.width / 2.0, box.minY, box.minZ + box.width / 2.0)))
                .orElse(null);
        if (target == null) return;
        BlockPos center = target.getBlockPos();
        for (int x = -1; x <= 1; x++) for (int y = 0; y <= 3; y++) for (int z = -1; z <= 1; z++) {
            if (Math.abs(x) == 1 || Math.abs(z) == 1 || y == 3) {
                world.setBlockState(center.add(x, y, z), Blocks.GLASS.getDefaultState(), Block.NOTIFY_ALL);
            }
        }
        target.sendMessage(Text.literal("§bTikTok etkinliği: cam kafes!"), false);
    }

    private static int teleportToBox(ServerCommandSource source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        BoxData box = getBox(source);
        if (box == null) return noBox(source);
        ServerPlayerEntity player = source.getPlayerOrThrow();
        player.teleport(source.getWorld(), box.minX + box.width / 2.0 + 0.5, box.minY + 1.0,
                box.minZ + box.width / 2.0 + 0.5, Set.of(), player.getYaw(), player.getPitch(), false);
        return 1;
    }

    private static int help(ServerCommandSource source) {
        source.sendFeedback(() -> Text.literal("§bNOVA TikTok Box komutları: /novabox create 9 9, layer <1-3> <blok>, wall/floor/ceiling <blok>, fill, clear, delete, reset, status, autoreplace, bind "gift:Rose" sparkburst, connect, disconnect, leaderboard, burst, sparkburst, rainbow, jail, tp."), false);
        return 1;
    }

    private static BoxData getBox(ServerCommandSource source) {
        return BOXES.get(key(source.getWorld()));
    }

    private static String key(ServerWorld world) {
        return world.getRegistryKey().getValue().toString();
    }

    private static int noBox(ServerCommandSource source) {
        source.sendError(Text.literal("Önce /novabox create 9 9 komutunu kullan."));
        return 0;
    }

    private static void connect(MinecraftServer server) {
        if (!enabled || connected || !CONNECTING.compareAndSet(false, true)) return;
        try {
            HTTP.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(4))
                    .buildAsync(URI.create(endpoint), new WebSocket.Listener() {
                        private final StringBuilder fragments = new StringBuilder();

                        @Override
                        public void onOpen(WebSocket webSocket) {
                            socket = webSocket;
                            connected = true;
                            CONNECTING.set(false);
                            webSocket.request(1);
                            server.execute(() -> server.getPlayerManager().broadcast(Text.literal("§a[NOVA] TikFinity bağlantısı kuruldu."), false));
                        }

                        @Override
                        public CompletableFuture<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                            fragments.append(data);
                            if (last) {
                                String message = fragments.toString();
                                fragments.setLength(0);
                                server.execute(() -> handleTikFinityEvent(server, message));
                            }
                            webSocket.request(1);
                            return CompletableFuture.completedFuture(null);
                        }

                        @Override
                        public CompletableFuture<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                            connected = false;
                            socket = null;
                            CONNECTING.set(false);
                            return CompletableFuture.completedFuture(null);
                        }

                        @Override
                        public void onError(WebSocket webSocket, Throwable error) {
                            connected = false;
                            socket = null;
                            CONNECTING.set(false);
                        }
                    }).exceptionally(error -> {
                        connected = false;
                        CONNECTING.set(false);
                        return null;
                    });
        } catch (Exception ignored) {
            CONNECTING.set(false);
        }
    }

    private static void disconnect() {
        connected = false;
        WebSocket current = socket;
        socket = null;
        if (current != null) current.sendClose(WebSocket.NORMAL_CLOSURE, "NOVA mod stopped");
        CONNECTING.set(false);
    }

    private static void handleTikFinityEvent(MinecraftServer server, String message) {
        try {
            JsonObject root = JsonParser.parseString(message).getAsJsonObject();
            if (!root.has("event") || !root.has("data") || !root.get("data").isJsonObject()) return;

            String event = root.get("event").getAsString().toLowerCase();
            JsonObject data = root.getAsJsonObject("data");
            String sender = first(data, "nickname", "uniqueId", "userName", "username", "sender", "userId");
            String gift = first(data, "giftName", "gift_name", "name");
            String giftId = first(data, "giftId", "gift_id", "id");
            if (sender.isBlank()) sender = "TikTok";

            boolean giftEvent = event.equals("gift") || event.equals("gift_received") || event.equals("giftreceived");
            int quantity = Math.max(1, number(data, "repeatCount", "repeat_count", "giftCount", "gift_count", "count"));
            if (event.equals("follow")) FOLLOWERS.merge(sender, 1, Integer::sum);
            if (giftEvent) GIFTERS.merge(sender, quantity, Integer::sum);

            String action = EVENT_BINDINGS.get(event);
            if (giftEvent) {
                if (!gift.isBlank()) action = EVENT_BINDINGS.getOrDefault("gift:" + gift.toLowerCase(), action);
                if (!giftId.isBlank()) action = EVENT_BINDINGS.getOrDefault("giftid:" + giftId.toLowerCase(), action);
            }

            String finalSender = sender;
            String finalEvent = event;
            String finalAction = action;
            String giftLabel = giftEvent
                    ? " §e" + quantity + "x " + (gift.isBlank() ? "hediye" : gift)
                    : "";
            for (ServerWorld world : server.getWorlds()) {
                BoxData box = BOXES.get(key(world));
                if (box == null) continue;
                if (finalAction != null) applyAction(world, box, finalAction, finalSender);
                String result = finalAction == null ? "olay alındı" : finalAction;
                world.getPlayers().forEach(p -> p.sendMessage(
                        Text.literal("§d[TikTok] §f" + finalSender + giftLabel + " §7→ " + finalEvent + " §8(" + result + ")"), false));
            }
        } catch (Exception ignored) {
            // Ignore malformed or unexpected TikFinity packets without stopping the game server.
        }
    }

    private static int number(JsonObject data, String... keys) {
        for (String key : keys) {
            if (!data.has(key) || data.get(key).isJsonNull()) continue;
            try {
                return Math.max(1, data.get(key).getAsInt());
            } catch (Exception ignored) {
                try {
                    return Math.max(1, Integer.parseInt(data.get(key).getAsString()));
                } catch (Exception ignoredAgain) { }
            }
        }
        return 1;
    }

    private static String first(JsonObject data, String... keys) {
        for (String k : keys) {
            if (data.has(k) && !data.get(k).isJsonNull()) {
                try {
                    String value = data.get(k).getAsString();
                    if (!value.isBlank()) return value;
                } catch (Exception ignored) { }
            }
        }
        return "";
    }

    private static void loadConfig() {
        try {
            configFile = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("nova-tiktok-box.json");
            if (!Files.exists(configFile)) {
                saveConfig();
                return;
            }
            JsonObject json = JsonParser.parseString(Files.readString(configFile)).getAsJsonObject();
            if (json.has("endpoint")) endpoint = json.get("endpoint").getAsString();
            if (json.has("enabled")) enabled = json.get("enabled").getAsBoolean();
            if (json.has("bindings") && json.get("bindings").isJsonObject()) {
                for (var entry : json.getAsJsonObject("bindings").entrySet()) {
                    EVENT_BINDINGS.put(entry.getKey(), entry.getValue().getAsString());
                }
            }
        } catch (Exception ignored) {
            endpoint = "ws://127.0.0.1:21213/";
        }
    }

    private static void saveConfig() {
        try {
            if (configFile == null) configFile = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("nova-tiktok-box.json");
            Files.createDirectories(configFile.getParent());
            JsonObject json = new JsonObject();
            json.addProperty("endpoint", endpoint);
            json.addProperty("enabled", enabled);
            JsonObject bindings = new JsonObject();
            EVENT_BINDINGS.forEach(bindings::addProperty);
            json.add("bindings", bindings);
            Files.writeString(configFile, new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(json));
        } catch (Exception ignored) { }
    }

    private static final class BoxData {
        final int minX, minY, minZ, width, height;
        final BlockState[] layers = new BlockState[] {
                Blocks.SLIME_BLOCK.getDefaultState(),
                Blocks.GOLD_BLOCK.getDefaultState(),
                Blocks.DIAMOND_BLOCK.getDefaultState()
        };
        BlockState wall = Blocks.GLASS.getDefaultState();
        BlockState floor = Blocks.GRAY_CONCRETE.getDefaultState();
        BlockState ceiling = Blocks.GLASS.getDefaultState();
        boolean autoReplace = true;

        BoxData(int minX, int minY, int minZ, int width, int height) {
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;
            this.width = width;
            this.height = height;
        }

        boolean isInsideInterior(BlockPos p) {
            return p.getX() > minX && p.getX() < minX + width - 1
                    && p.getY() > minY && p.getY() < minY + height - 1
                    && p.getZ() > minZ && p.getZ() < minZ + width - 1;
        }

        int layerAt(int y) {
            int relative = Math.max(0, Math.min(height - 3, y - minY - 1));
            return Math.min(2, (relative * 3) / (height - 2));
        }
    }
}
