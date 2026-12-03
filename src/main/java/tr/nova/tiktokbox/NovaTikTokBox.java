package tr.nova.tiktokbox;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.BlockState;
import net.minecraft.command.argument.BlockStateArgumentType;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.World;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.Arrays;

public class NovaTikTokBox implements ModInitializer {
    private static final BoxState BOX = new BoxState();

    @Override public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(CommandManager.literal("novabox")
                .requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.literal("create")
                    .then(CommandManager.argument("width", IntegerArgumentType.integer(5,  forty()))
                    .then(CommandManager.argument("height", IntegerArgumentType.integer(3, 128))
                    .executes(ctx -> create(ctx.getSource(), IntegerArgumentType.getInteger(ctx,"width"), IntegerArgumentType.getInteger(ctx,"height"))))))
                .then(CommandManager.literal("layer")
                    .then(CommandManager.argument("number", IntegerArgumentType.integer(1,3))
                    .then(CommandManager.argument("block", BlockStateArgumentType.blockState(registryAccess))
                    .then(CommandManager.argument("height", IntegerArgumentType.integer(1,128))
                    .executes(ctx -> setLayer(ctx.getSource(), IntegerArgumentType.getInteger(ctx,"number"), BlockStateArgumentType.getBlockState(ctx,"block").getBlockState(), IntegerArgumentType.getInteger(ctx,"height")))))))
                .then(CommandManager.literal("wall")
                    .then(CommandManager.argument("block", BlockStateArgumentType.blockState(registryAccess))
                    .executes(ctx -> { BOX.wall = BlockStateArgumentType.getBlockState(ctx,"block").getBlockState(); ctx.getSource().sendFeedback(() -> Text.literal("Kutu duvarı: " + Registries.BLOCK.getId(BOX.wall.getBlock())), true); return 1; })))
                .then(CommandManager.literal("clear").executes(ctx -> { BOX.clear(ctx.getSource().getWorld()); ctx.getSource().sendFeedback(() -> Text.literal("Kutu alanı temizlendi."), true); return 1; }))
                .then(CommandManager.literal("status").executes(ctx -> status(ctx.getSource())))
            );
        });

        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world.isClient || !BOX.active || !(player instanceof ServerPlayerEntity sp)) return ActionResult.PASS;
            BlockPos target = hit.getBlockPos().offset(hit.getSide());
            if (!BOX.inside(target) || !world.getBlockState(target).isReplaceable()) return ActionResult.PASS;
            int layer = BOX.layerAt(target.getY());
            if (layer < 0) return ActionResult.PASS;
            BlockState chosen = BOX.layers[layer];
            if (chosen == null) return ActionResult.PASS;
            if (!chosen.getBlock().canPlaceAt(chosen, world, target)) return ActionResult.PASS;
            if (!world.getBlockState(target).isReplaceable()) return ActionResult.PASS;
            if (!world.isClient) {
                world.setBlockState(target, chosen, World.NO_REDRAW);
                world.playSound(null, target, chosen.getSoundGroup().getPlaceSound(), net.minecraft.sound.SoundCategory.BLOCKS, 0.8f, 1.0f);
                sp.sendMessage(Text.literal("Katman " + (layer + 1) + " • " + Registries.BLOCK.getId(chosen.getBlock())), true);
            }
            return ActionResult.SUCCESS;
        });
    }

    private static int forty() { return 64; }
    private static int create(ServerCommandSource src, int width, int height) {
        ServerWorld world = src.getWorld();
        BlockPos p = BlockPos.ofFloored(src.getPosition());
        int half = width / 2;
        BOX.min = new BlockPos(p.getX()-half, p.getY(), p.getZ()-half);
        BOX.width = width; BOX.height = height; BOX.active = true;
        int a = height / 3, b = height / 3, c = height - a - b;
        BOX.heights = new int[]{a,b,c};
        for (int x=0;x<width;x++) for (int z=0;z<width;z++) for (int y=0;y<height+2;y++) {
            boolean edge = x==0 || z==0 || x==width-1 || z==width-1 || y==0 || y==height+1;
            if (edge) world.setBlockState(BOX.min.add(x,y,z), BOX.wall, 3);
        }
        src.sendFeedback(() -> Text.literal("NOVA kutusu oluşturuldu: " + width + "x" + height + "x" + width + ". Katmanları /novabox layer ile seç."), true);
        return 1;
    }
    private static int setLayer(ServerCommandSource src, int n, BlockState state, int h) {
        BOX.layers[n-1]=state; BOX.heights[n-1]=h;
        src.sendFeedback(() -> Text.literal("Katman " + n + " = " + Registries.BLOCK.getId(state.getBlock()) + " / yükseklik " + h), true);
        return 1;
    }
    private static int status(ServerCommandSource src) {
        if (!BOX.active) { src.sendFeedback(() -> Text.literal("Aktif kutu yok."), false); return 0; }
        src.sendFeedback(() -> Text.literal("Kutu: " + BOX.width + "x" + BOX.height + " | Katman yükseklikleri: " + Arrays.toString(BOX.heights)), false); return 1;
    }

    private static final class BoxState {
        BlockPos min = BlockPos.ORIGIN; int width, height; boolean active;
        BlockState wall = Registries.BLOCK.get(net.minecraft.util.Identifier.ofVanilla("glass")).getDefaultState();
        BlockState[] layers = new BlockState[3]; int[] heights = {1,1,1};
        boolean inside(BlockPos p) { return active && p.getX()>min.getX() && p.getX()<min.getX()+width-1 && p.getZ()>min.getZ() && p.getZ()<min.getZ()+width-1 && p.getY()>min.getY() && p.getY()<min.getY()+height+1; }
        int layerAt(int y) { int rel=y-min.getY()-1, sum=0; for(int i=0;i<3;i++){ sum+=heights[i]; if(rel<sum) return i; } return -1; }
        void clear(ServerWorld world) { if(!active)return; for(int x=0;x<width;x++)for(int z=0;z<width;z++)for(int y=0;y<height+2;y++) world.setBlockState(min.add(x,y,z), net.minecraft.block.Blocks.AIR.getDefaultState(),3); active=false; }
    }
}
