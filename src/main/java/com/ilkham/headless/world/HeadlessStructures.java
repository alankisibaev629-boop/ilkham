package com.ilkham.headless.world;

import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.StandingSignBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.tileentity.SignTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.gen.Heightmap;

import java.util.Random;

public class HeadlessStructures {

    private static final String[][] SIGN_MESSAGES = new String[][]{
            {"", "ЗРЯ ВЫ ЭТО", "СДЕЛАЛИ", ""},
            {"", "Я ПРИДУ", "", ""},
            {"", "ИЛЬХАМ", "", ""},
            {"", "ТОПОР", "", ""},
            {"Я ВИЖУ ТЕБЯ", "В ТЕМНОТЕ", "", ""},
            {"НЕ СПИ", "ОНО РЯДОМ", "", ""},
            {"БЕГИ", "ПОКА МОЖЕШЬ", "", ""},
            {"ГОЛОВЫ НЕТ", "НО Я СЛЫШУ", "", ""},
            {"ТЫ ЗДЕСЬ", "НЕ ОДИН", "ИЛЬХАМ", ""}
    };

    public static void placeCreepySign(World world, BlockPos pos, Random rand) {
        BlockPos target = findValidGround(world, pos);
        if (target == null) return;

        int rotation = rand.nextInt(16);
        BlockState signState = Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, rotation);
        world.setBlock(target, signState, 3);

        TileEntity te = world.getBlockEntity(target);
        if (te instanceof SignTileEntity) {
            SignTileEntity sign = (SignTileEntity) te;
            String[] lines = SIGN_MESSAGES[rand.nextInt(SIGN_MESSAGES.length)];
            for (int i = 0; i < 4; i++) {
                sign.setMessage(i, new StringTextComponent(lines[i]));
            }
            sign.setChanged();
            world.sendBlockUpdated(target, signState, signState, 3);
        }
    }

    public static boolean destroyNearbyBed(World world, BlockPos center, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos check = center.offset(dx, dy, dz);
                    BlockState state = world.getBlockState(check);
                    if (state.getBlock() instanceof BedBlock) {
                        world.destroyBlock(check, false);
                        placeCreepySign(world, check, world.random);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static void buildRandomCreepyStructure(World world, PlayerEntity player, Random rand) {
        double angle = rand.nextDouble() * Math.PI * 2;
        int dist = 16 + rand.nextInt(20);
        int x = (int) (player.getX() + Math.cos(angle) * dist);
        int z = (int) (player.getZ() + Math.sin(angle) * dist);
        int y = player.blockPosition().getY();

        BlockPos base;
        if (world.canSeeSky(player.blockPosition())) {
            y = world.getHeight(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            base = new BlockPos(x, y, z);
        } else {
            base = findCaveFloor(world, new BlockPos(x, y, z));
        }

        if (base == null || base.getY() < 5) return;

        int choice = rand.nextInt(4);
        switch (choice) {
            case 0:
                buildExecutionBlock(world, base, rand);
                break;
            case 1:
                buildHeadlessTotem(world, base, rand);
                break;
            case 2:
                buildObsidianAltar(world, base, rand);
                break;
            case 3:
                buildTorchTrail(world, base, player.blockPosition(), rand);
                break;
        }
    }

    // 1. Плаха с красным камнем (кровь) и табличкой "ТОПОР"
    private static void buildExecutionBlock(World world, BlockPos base, Random rand) {
        if (!world.getBlockState(base.below()).getMaterial().isSolid()) return;
        world.setBlock(base, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState(), 3);
        world.setBlock(base.north(), Blocks.REDSTONE_WIRE.defaultBlockState(), 3);
        world.setBlock(base.east(), Blocks.REDSTONE_WIRE.defaultBlockState(), 3);
        world.setBlock(base.south(), Blocks.REDSTONE_TORCH.defaultBlockState(), 3);
        placeCreepySign(world, base.west(), rand);
    }

    // 2. Безголовый тотем из обсидиана и черного бетона с факелом редстоуна
    private static void buildHeadlessTotem(World world, BlockPos base, Random rand) {
        if (!world.getBlockState(base.below()).getMaterial().isSolid()) return;
        world.setBlock(base, Blocks.BLACK_CONCRETE.defaultBlockState(), 3);
        world.setBlock(base.above(1), Blocks.BLACK_CONCRETE.defaultBlockState(), 3);
        world.setBlock(base.above(2), Blocks.REDSTONE_TORCH.defaultBlockState(), 3); // Instead of head
        world.setBlock(base.above(1).east(), Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);
        world.setBlock(base.above(1).west(), Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);
        placeCreepySign(world, base.north(), rand);
    }

    // 3. Крест / алтарь наблюдателя из булыжника и замшелого камня
    private static void buildObsidianAltar(World world, BlockPos base, Random rand) {
        if (!world.getBlockState(base.below()).getMaterial().isSolid()) return;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                world.setBlock(base.offset(dx, -1, dz), Blocks.COBBLESTONE.defaultBlockState(), 3);
            }
        }
        world.setBlock(base, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
        world.setBlock(base.above(), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
        placeCreepySign(world, base.south(), rand);
    }

    // 4. След из редстоуновых факелов и табличка в конце
    private static void buildTorchTrail(World world, BlockPos start, BlockPos toward, Random rand) {
        int dx = Integer.compare(toward.getX(), start.getX());
        int dz = Integer.compare(toward.getZ(), start.getZ());
        BlockPos cur = start;
        for (int i = 0; i < 4; i++) {
            BlockPos ground = findValidGround(world, cur);
            if (ground != null) {
                world.setBlock(ground, Blocks.REDSTONE_TORCH.defaultBlockState(), 3);
            }
            cur = cur.offset(dx * 2, 0, dz * 2);
        }
        placeCreepySign(world, cur, rand);
    }

    private static BlockPos findValidGround(World world, BlockPos pos) {
        for (int dy = 3; dy >= -3; dy--) {
            BlockPos check = pos.offset(0, dy, 0);
            if (world.isEmptyBlock(check) && world.getBlockState(check.below()).getMaterial().isSolid()) {
                return check;
            }
        }
        return null;
    }

    private static BlockPos findCaveFloor(World world, BlockPos pos) {
        for (int dy = 8; dy >= -8; dy--) {
            BlockPos check = pos.offset(0, dy, 0);
            if (world.isEmptyBlock(check) && world.isEmptyBlock(check.above())
                    && world.getBlockState(check.below()).getMaterial().isSolid()) {
                return check;
            }
        }
        return null;
    }
}
