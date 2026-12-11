package com.ilkham.headless.events;

import com.ilkham.headless.entity.HeadlessEntity;
import com.ilkham.headless.init.ModEntities;
import com.ilkham.headless.world.HeadlessStructures;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.IServerWorld;
import net.minecraft.world.gen.Heightmap;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.event.entity.player.PlayerWakeUpEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;
import java.util.Random;

public class HeadlessDirectorEvents {

    private int directorTimer = 0;
    private boolean ilkhamJoinedAnnounced = false;
    private int pendingChatDelay = -1;
    private String pendingChatText = "";

    private static final String[] CHAT_MESSAGES = new String[]{
            "ЗРЯ ВЫ ЭТО СДЕЛАЛИ",
            "Я ПРИДУ",
            "ТОПОР УЖЕ НАТОЧЕН",
            "ОБЕРНИСЬ",
            "ГДЕ МОЯ ГОЛОВА?",
            "НЕ ЛОЖИСЬ СПАТЬ",
            "Я ВИЖУ ТЕБЯ В ШАХТЕ",
            "КРОВАТЬ ТЕБЯ НЕ СПАСЕТ"
    };

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        MinecraftServer server = net.minecraftforge.fml.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;

        List<ServerPlayerEntity> players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) return;

        Random rand = server.overworld().random;

        // Handle delayed chat message right after "Ilkham joined the game"
        if (pendingChatDelay > 0) {
            pendingChatDelay--;
            if (pendingChatDelay == 0) {
                server.getPlayerList().broadcastMessage(
                        new StringTextComponent("<Ilkham> " + pendingChatText),
                        net.minecraft.util.text.ChatType.CHAT,
                        net.minecraft.util.Util.NIL_UUID
                );
                pendingChatDelay = -1;
            }
        }

        directorTimer++;
        // Check every 15 seconds (300 ticks)
        if (directorTimer < 300) return;
        directorTimer = 0;

        ServerPlayerEntity target = players.get(rand.nextInt(players.size()));
        if (target.isCreative() || target.isSpectator()) return;

        ServerWorld world = target.getLevel();
        long day = world.getDayTime() / 24000L;

        // 1. Announce "Ilkham joined the game" in yellow text (can happen right on Day 1!)
        if (!ilkhamJoinedAnnounced && world.getDayTime() > 1200L && rand.nextFloat() < 0.35F) {
            triggerFakeJoinAndMessage(server, rand);
            ilkhamJoinedAnnounced = true;
            return;
        }

        // Periodic fake join / creepy chat message
        if (rand.nextFloat() < 0.08F) {
            triggerFakeJoinAndMessage(server, rand);
        }

        // Check if a Headless is already active near the player
        List<HeadlessEntity> existing = world.getEntitiesOfClass(HeadlessEntity.class, target.getBoundingBox().inflate(80.0D));
        if (!existing.isEmpty()) return;

        // 2. Build creepy structures or leave signs around player (works in caves, surface, any biome!)
        if (rand.nextFloat() < 0.25F) {
            HeadlessStructures.buildRandomCreepyStructure(world, target, rand);
            return;
        }

        // 3. Break bed near player occasionally when player is away or at night
        if (rand.nextFloat() < 0.12F) {
            if (HeadlessStructures.destroyNearbyBed(world, target.blockPosition(), 18)) {
                world.playSound(null, target.blockPosition(), SoundEvents.AMBIENT_CAVE, SoundCategory.HOSTILE, 0.9F, 0.5F);
                return;
            }
        }

        // 4. Spawn Headless Dweller (active from Day 1!)
        // Day 0: 35% chance per check to stalk, 8% of those to attack immediately
        // Day 1+: higher chance to stalk and attack
        float spawnChance = (day == 0) ? 0.35F : Math.min(0.65F, 0.40F + day * 0.04F);
        if (rand.nextFloat() < spawnChance) {
            spawnHeadlessNearPlayer(world, target, rand, day);
        }
    }

    private void triggerFakeJoinAndMessage(MinecraftServer server, Random rand) {
        // Exact vanilla yellow join message format
        StringTextComponent joinMsg = new StringTextComponent("Ilkham joined the game");
        joinMsg.withStyle(TextFormatting.YELLOW);
        server.getPlayerList().broadcastMessage(
                joinMsg,
                net.minecraft.util.text.ChatType.SYSTEM,
                net.minecraft.util.Util.NIL_UUID
        );

        // Schedule creepy chat text 2-4 seconds later
        pendingChatDelay = 40 + rand.nextInt(45);
        pendingChatText = CHAT_MESSAGES[rand.nextInt(CHAT_MESSAGES.length)];
    }

    private void spawnHeadlessNearPlayer(ServerWorld world, ServerPlayerEntity player, Random rand, long day) {
        for (int attempt = 0; attempt < 12; attempt++) {
            double angle = rand.nextDouble() * Math.PI * 2;
            int dist = 16 + rand.nextInt(18);
            int x = (int) (player.getX() + Math.cos(angle) * dist);
            int z = (int) (player.getZ() + Math.sin(angle) * dist);

            BlockPos spawnPos;
            if (world.canSeeSky(player.blockPosition())) {
                int y = world.getHeight(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
                spawnPos = new BlockPos(x, y, z);
            } else {
                // Works deep in caves / mineshafts / Nether / End / any biome
                spawnPos = findCaveSpawn(world, new BlockPos(x, (int) player.getY(), z));
            }

            if (spawnPos != null && world.isEmptyBlock(spawnPos) && world.isEmptyBlock(spawnPos.above())
                    && world.getBlockState(spawnPos.below()).getMaterial().isSolid()) {

                HeadlessEntity headless = ModEntities.HEADLESS.get().create(world);
                if (headless != null) {
                    headless.moveTo(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
                    headless.finalizeSpawn((IServerWorld) world, world.getCurrentDifficultyAt(spawnPos), SpawnReason.EVENT, null, null);

                    // Day 1: very low direct attack chance (8%), mostly stalks. Later days: higher chance
                    float directAttackChance = (day == 0) ? 0.08F : Math.min(0.45F, 0.15F + day * 0.05F);
                    if (rand.nextFloat() < directAttackChance) {
                        headless.setAiMode(1);
                        world.playSound(null, player.blockPosition(), SoundEvents.AMBIENT_CAVE, SoundCategory.HOSTILE, 1.0F, 0.45F);
                    } else {
                        headless.setAiMode(0);
                    }

                    world.addFreshEntity(headless);
                    return;
                }
            }
        }
    }

    private BlockPos findCaveSpawn(ServerWorld world, BlockPos center) {
        for (int dy = 8; dy >= -8; dy--) {
            BlockPos check = center.offset(0, dy, 0);
            if (world.isEmptyBlock(check) && world.isEmptyBlock(check.above())
                    && world.getBlockState(check.below()).getMaterial().isSolid()) {
                return check;
            }
        }
        return null;
    }

    // Spawn Headless right beside the bed to stare at the sleeping player!
    @SubscribeEvent
    public void onPlayerSleep(PlayerSleepInBedEvent event) {
        if (event.getPlayer().level.isClientSide) return;
        if (!(event.getPlayer().level instanceof ServerWorld)) return;

        ServerWorld world = (ServerWorld) event.getPlayer().level;
        Random rand = world.random;

        // 50% chance to appear and stare at sleeping player
        if (rand.nextFloat() < 0.50F) {
            BlockPos bedPos = event.getPos();
            BlockPos[] offsets = new BlockPos[]{
                    bedPos.north(2), bedPos.south(2), bedPos.east(2), bedPos.west(2),
                    bedPos.north(3), bedPos.south(3)
            };

            for (BlockPos pos : offsets) {
                if (world.isEmptyBlock(pos) && world.isEmptyBlock(pos.above())
                        && world.getBlockState(pos.below()).getMaterial().isSolid()) {
                    HeadlessEntity watcher = ModEntities.HEADLESS.get().create(world);
                    if (watcher != null) {
                        watcher.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0, 0);
                        watcher.finalizeSpawn((IServerWorld) world, world.getCurrentDifficultyAt(pos), SpawnReason.EVENT, null, null);
                        watcher.setAiMode(2); // BED_WATCHER mode
                        world.addFreshEntity(watcher);
                        break;
                    }
                }
            }
        }
    }

    // Immediately vanish all bed-watching Headless entities when player wakes up
    @SubscribeEvent
    public void onPlayerWakeUp(PlayerWakeUpEvent event) {
        if (event.getPlayer().level.isClientSide) return;
        List<HeadlessEntity> watchers = event.getPlayer().level.getEntitiesOfClass(
                HeadlessEntity.class, event.getPlayer().getBoundingBox().inflate(24.0D));
        for (HeadlessEntity h : watchers) {
            if (h.getAiMode() == 2) {
                h.vanishWithSmoke(true);
            }
        }
    }
}
