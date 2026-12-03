package tr.nova.tiktokbox;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.command.argument.BlockStateArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class NovaTikTokBox implements ModInitializer {
    private static final Map<String, BoxData> BOXES = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> AUTO_REPLACE = new ConcurrentHashMap<>();

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                registerCommands(dispatcher, registryAccess));
    }

    private static void registerCommands(CommandDispatcher<ServerCommandSource> d,
                                          net.minecraft.command.CommandRegistryAccess registryAccess) {
        var root = CommandManager.literal("novabox").requires(s -> s.hasPermissionLevel(2));

        root.then(CommandManager.literal("create")
                .then(CommandManager.argument("width", IntegerArgumentType.integer(3, 64))
                .then(CommandManager.argument("height", IntegerArgumentType.integer(5, 64))
                .executes(ctx -> create(ctx.getSource(),
                        IntegerArgumentType.getInteger(ctx, "width"),
                        IntegerArgumentType.getInteger(ctx, "height"))))));

        root.then(CommandManager.literal("layer")
                .then(CommandManager.argument("index", IntegerArgumentType.integer(1, 3))
                .then(CommandManager.argument("block", BlockStateArgumentType.blockState(registryAccess))
                .executes(ctx -> setLayer(ctx.getSource(),
                        IntegerArgumentType.getInteger(ctx, "index"),
                        BlockStateArgumentType.getBlockState(ctx, "block").getBlockState())))));

        root.then(CommandManager.literal("fill").executes(ctx -> fill(ctx.getSource())));
        root.then(CommandManager.literal("clear").executes(ctx -> clear(ctx.getSource(), false)));
        root.then(CommandManager.literal("stop").executes(ctx -> clear(ctx.getSource(), false)));
        root.then(CommandManager.literal("delete").executes(ctx -> clear(ctx.getSource(), true)));
        root.then(CommandManager.literal("reset").executes(ctx -> reset(ctx.getSource())));
        root.then(CommandManager.literal("status").executes(ctx -> status(ctx.getSource())));
        root.then(CommandManager.literal("edit").executes(ctx -> help(ctx.getSource())));
        root.then(CommandManager.literal("autoreplace").executes(ctx -> toggleAutoReplace(ctx.getSource())));

        root.then(CommandManager.literal("fillblock")
                .then(CommandManager.argument("index", IntegerArgumentType.integer(1, 3))
                .then(CommandManager.argument("block", BlockStateArgumentType.blockState(registryAccess))
                .executes(ctx -> setLayer(ctx.getSource(),
                        IntegerArgumentType.getInteger(ctx, "index"),
                        BlockStateArgumentType.getBlockState(ctx, "block").getBlockState())))));

        root.then(CommandManager.literal("glass").executes(ctx -> quickLayer(ctx.getSource(), Blocks.GLASS.getDefaultState())));
        root.then(CommandManager.literal("wood").executes(ctx -> quickLayer(ctx.getSource(), Blocks.OAK_PLANKS.getDefaultState())));
        root.then(CommandManager.literal("rock").executes(ctx -> quickLayer(ctx.getSource(), Blocks.STONE.getDefaultState())));

        root.then(CommandManager.literal("tnt").executes(ctx -> summon(ctx.getSource(), "minecraft:tnt")));
        root.then(CommandManager.literal("weaktnt").executes(ctx -> summon(ctx.getSource(), "minecraft:tnt")));
        root.then(CommandManager.literal("supertnt").executes(ctx -> summon(ctx.getSource(), "minecraft:tnt")));
        root.then(CommandManager.literal("faketnt").executes(ctx -> fakeTnt(ctx.getSource())));
        root.then(CommandManager.literal("lightning").executes(ctx -> summon(ctx.getSource(), "minecraft:lightning_bolt")));
        root.then(CommandManager.literal("fireworks").executes(ctx -> summon(ctx.getSource(), "minecraft:firework_rocket")));
        root.then(CommandManager.literal("tp").executes(ctx -> teleportToBox(ctx.getSource())));
        root.then(CommandManager.literal("jail").executes(ctx -> jail(ctx.getSource())));
        root.then(CommandManager.literal("timer")
                .then(CommandManager.argument("seconds", IntegerArgumentType.integer(1, 300))
                .executes(ctx -> ctx.getSource().sendFeedback(
                        () -> Text.literal("Geri sayım isteği alındı: " +
                                IntegerArgumentType.getInteger(ctx, "seconds") + " saniye. TikFinity zamanlayıcısını bu komuta bağlayabilirsin."),
                        false))));

        d.register(root);
    }

    private static int create(ServerCommandSource source, int width, int height) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        ServerWorld world = source.getWorld();
        BlockPos origin = player.getBlockPos();
        int minX = origin.getX() - width / 2;
        int minY = origin.getY() + 1;
        int minZ = origin.getZ() - width / 2;
        BlockState[] layers = new BlockState[] {
                Blocks.SLIME_BLOCK.getDefaultState(),
                Blocks.GOLD_BLOCK.getDefaultState(),
                Blocks.DIAMOND_BLOCK.getDefaultState()
        };
        BoxData box = new BoxData(world.getRegistryKey().getValue().toString(), minX, minY, minZ, width, height, layers);
        BOXES.put(key(world), box);
        build(world, box);
        source.sendFeedback(() -> Text.literal("NOVA kutusu oluşturuldu: " + width + "x" + height +
                ". 3 katman hazır; blokları /novabox layer komutuyla değiştirebilirsin."), true);
        return 1;
    }

    private static void build(ServerWorld world, BoxData box) {
        BlockState shell = Blocks.GLASS.getDefaultState();
        for (int x = 0; x < box.width; x++) {
            for (int y = 0; y < box.height; y++) {
                for (int z = 0; z < box.width; z++) {
                    boolean edge = x == 0 || x == box.width - 1 || y == 0 ||
                            y == box.height - 1 || z == 0 || z == box.width - 1;
                    BlockState state;
                    if (edge) {
                        state = shell;
                    } else {
                        int innerHeight = box.height - 2;
                        int layer = Math.min(2, ((y - 1) * 3) / innerHeight);
                        state = box.layers[layer];
                    }
                    world.setBlockState(new BlockPos(box.minX + x, box.minY + y, box.minZ + z), state, Block.NOTIFY_ALL);
                }
            }
        }
    }

    private static int setLayer(ServerCommandSource source, int index, BlockState state) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        BoxData box = getBox(source);
        if (box == null) return noBox(source);
        box.layers[index - 1] = state;
        fillLayer(source.getWorld(), box, index - 1);
        source.sendFeedback(() -> Text.literal(index + ". katman güncellendi: " + state.getBlock().getName().getString()), true);
        return 1;
    }

    private static void fillLayer(ServerWorld world, BoxData box, int layer) {
        int innerHeight = box.height - 2;
        for (int y = 1; y <= innerHeight; y++) {
            int currentLayer = Math.min(2, ((y - 1) * 3) / innerHeight);
            if (currentLayer != layer) continue;
            for (int x = 1; x < box.width - 1; x++) {
                for (int z = 1; z < box.width - 1; z++) {
                    world.setBlockState(new BlockPos(box.minX + x, box.minY + y, box.minZ + z),
                            box.layers[layer], World setBlockStateFlags.NOTIFY_ALL);
                }
            }
        }
    }

    private static int fill(ServerCommandSource source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        BoxData box = getBox(source);
        if (box == null) return noBox(source);
        build(source.getWorld(), box);
        source.sendFeedback(() -> Text.literal("Kutu tamamen dolduruldu. Üç katmanın tamamı seçili bloklarla yenilendi."), true);
        return 1;
    }

    private static int clear(ServerCommandSource source, boolean delete) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        BoxData box = getBox(source);
        if (box == null) return noBox(source);
        ServerWorld world = source.getWorld();
        for (int x = 0; x < box.width; x++) {
            for (int y = 0; y < box.height; y++) {
                for (int z = 0; z < box.width; z++) {
                    world.setBlockState(new BlockPos(box.minX + x, box.minY + y, box.minZ + z),
                            Blocks.AIR.getDefaultState(), World setBlockStateFlags.NOTIFY_ALL);
                }
            }
        }
        if (delete) BOXES.remove(key(world));
        source.sendFeedback(() -> Text.literal(delete ? "NOVA kutusu silindi." : "NOVA kutusu temizlendi."), true);
        return 1;
    }

    private static int reset(ServerCommandSource source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        BoxData box = getBox(source);
        if (box == null) return noBox(source);
        box.layers[0] = Blocks.SLIME_BLOCK.getDefaultState();
        box.layers[1] = Blocks.GOLD_BLOCK.getDefaultState();
        box.layers[2] = Blocks.DIAMOND_BLOCK.getDefaultState();
        build(source.getWorld(), box);
        source.sendFeedback(() -> Text.literal("Kutu varsayılan üç katmana döndürüldü."), true);
        return 1;
    }

    private static int status(ServerCommandSource source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        BoxData box = getBox(source);
        if (box == null) return noBox(source);
        source.sendFeedback(() -> Text.literal("NOVA kutusu aktif: " + box.width + "x" + box.height +
                " | Katman 1: " + box.layers[0].getBlock().getName().getString() +
                " | Katman 2: " + box.layers[1].getBlock().getName().getString() +
                " | Katman 3: " + box.layers[2].getBlock().getName().getString()), false);
        return 1;
    }

    private static int help(ServerCommandSource source) {
        source.sendFeedback(() -> Text.literal("Komutlar: create <genişlik> <yükseklik>, layer <1-3> <blok>, fill, clear, delete, reset, status, glass, wood, rock, tnt, fireworks, lightning, jail, tp, autoreplace."), false);
        return 1;
    }

    private static int toggleAutoReplace(ServerCommandSource source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        String k = key(source.getWorld());
        boolean next = !AUTO_REPLACE.getOrDefault(k, false);
        AUTO_REPLACE.put(k, next);
        source.sendFeedback(() -> Text.literal("Otomatik yenileme: " + (next ? "AÇIK" : "KAPALI")), true);
        return 1;
    }

    private static int quickLayer(ServerCommandSource source, BlockState state) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return setLayer(source, 1, state);
    }

    private static int summon(ServerCommandSource source, String entity) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        BlockPos p = player.getBlockPos().offset(player.getHorizontalFacing(), 2);
        String command = "summon " + entity + " " + (p.getX() + 0.5) + " " + (p.getY() + 1) + " " + (p.getZ() + 0.5);
        int result = source.getServer().getCommandManager().executeWithPrefix(source, command);
        source.sendFeedback(() -> Text.literal(entity + " çağırma komutu gönderildi."), true);
        return result;
    }

    private static int fakeTnt(ServerCommandSource source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        BlockPos p = player.getBlockPos().offset(player.getHorizontalFacing(), 2);
        source.getWorld().setBlockState(p, Blocks.TNT.getDefaultState(), World setBlockStateFlags.NOTIFY_ALL);
        source.sendFeedback(() -> Text.literal("Sahte TNT bloğu yerleştirildi; otomatik patlatılmaz."), true);
        return 1;
    }

    private static int teleportToBox(ServerCommandSource source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        BoxData box = getBox(source);
        if (box == null) return noBox(source);
        ServerPlayerEntity player = source.getPlayerOrThrow();
        player.teleport(source.getWorld(), box.minX + box.width / 2.0 + 0.5,
                box.minY + 1.0, box.minZ + box.width / 2.0 + 0.5,
                java.util.Set.of(), player.getYaw(), player.getPitch());
        source.sendFeedback(() -> Text.literal("Kutunun içine ışınlandın."), false);
        return 1;
    }

    private static int jail(ServerCommandSource source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        BlockPos p = player.getBlockPos();
        for (int x = -1; x <= 1; x++) {
            for (int y = 0; y <= 3; y++) {
                for (int z = -1; z <= 1; z++) {
                    if (Math.abs(x) == 1 || Math.abs(z) == 1 || y == 3) {
                        source.getWorld().setBlockState(p.add(x, y, z), Blocks.GLASS.getDefaultState(), World setBlockStateFlags.NOTIFY_ALL);
                    }
                }
            }
        }
        source.sendFeedback(() -> Text.literal("Cam hapis oluşturuldu."), true);
        return 1;
    }

    private static BoxData getBox(ServerCommandSource source) {
        return BOXES.get(key(source.getWorld()));
    }

    private static String key(ServerWorld world) {
        return world.getRegistryKey().getValue().toString();
    }

    private static int noBox(ServerCommandSource source) {
        source.sendError(Text.literal("Önce /novabox create <genişlik> <yükseklik> kullan."));
        return 0;
    }

    private static final class BoxData {
        final String dimension;
        final int minX, minY, minZ, width, height;
        final BlockState[] layers;

        BoxData(String dimension, int minX, int minY, int minZ, int width, int height, BlockState[] layers) {
            this.dimension = dimension;
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;
            this.width = width;
            this.height = height;
            this.layers = layers;
        }
    }
}
