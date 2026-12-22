
package ru.kiryuha.angrycreepers;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

import ru.kiryuha.angrycreepers.mixin.CreeperEntityAccessor;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class AngryCreepers implements ModInitializer {

    public static final String SPIDER = "КРИПЕР-ПАУК";
    public static final String ROCKET = "КРИПЕР-РАКЕТА";
    public static final String FAST = "БЫСТРЫЙ КРИПЕР";
    public static final String SLOW = "МЕДЛЕННЫЙ КРИПЕР";
    public static final String TNT = "КРИПЕР-ТНТ";
    public static final String COURIER = "КРИПЕР-КУРЬЕР";
    public static final String BLITZ = "КРИПЕР-ВСПЫШКА";

    private static final Random RANDOM = new Random();

    private static final String[] VARIANTS = {
        SPIDER, ROCKET, FAST, SLOW, TNT, BLITZ
    };

    private static int spawnTimer = 0;
    private static int courierTimer = 0;

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(
            AngryCreepers::onServerTick
        );
    }

    private static void onServerTick(MinecraftServer server) {
        spawnTimer++;
        courierTimer++;

        List<ServerPlayerEntity> players = new ArrayList<>(
            server.getPlayerManager().getPlayerList()
        );

        if (players.isEmpty()) return;

        if (spawnTimer >= 600) {
            spawnTimer = 0;

            ServerPlayerEntity chosen =
                players.get(RANDOM.nextInt(players.size()));

            ServerWorld world = chosen.getServerWorld();

            int amount = 2 + RANDOM.nextInt(2);

            for (int i = 0; i < amount; i++) {
                spawnVariant(world, chosen, randomVariant(), 8, 14);
            }

            chosen.sendMessage(
                Text.literal(
                    "СЛУЖБА ДОСТАВКИ: к вам направляется мутировавшая посылка."
                ).formatted(Formatting.GREEN, Formatting.BOLD),
                false
            );
        }

        if (courierTimer >= 2400) {
            courierTimer = 0;

            ServerPlayerEntity chosen =
                players.get(RANDOM.nextInt(players.size()));

            ServerWorld world = chosen.getServerWorld();

            CreeperEntity courier = spawnVariant(
                world, chosen, COURIER, 6, 6
            );

            if (courier != null) {
                courier.setTarget(chosen);
            }

            server.getPlayerManager().broadcast(
                Text.literal(
                    "ВНИМАНИЕ: КУРЬЕР УЖЕ У ДВЕРИ. ОТКРЫВАЙТЕ."
                ).formatted(Formatting.RED, Formatting.BOLD),
                false
            );
        }
    }

    private static String randomVariant() {
        return VARIANTS[RANDOM.nextInt(VARIANTS.length)];
    }

    private static CreeperEntity spawnVariant(
        ServerWorld world,
        ServerPlayerEntity player,
        String variant,
        int minDistance,
        int maxDistance
    ) {
        int distance = minDistance
            + RANDOM.nextInt(maxDistance - minDistance + 1);

        int dx = RANDOM.nextBoolean() ? distance : -distance;
        int dz = RANDOM.nextBoolean() ? distance : -distance;

        BlockPos pos = player.getBlockPos().add(dx, 0, dz);

        pos = world.getTopPosition(
            Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
            pos
        );

        CreeperEntity creeper = EntityType.CREEPER.create(world);

        if (creeper == null) return null;

        creeper.refreshPositionAndAngles(
            pos,
            RANDOM.nextFloat() * 360.0F,
            0.0F
        );

        applyVariant(creeper, world.getServer(), variant);

        world.spawnEntity(creeper);

        return creeper;
    }

    public static void applyVariant(
        CreeperEntity creeper,
        MinecraftServer server,
        String variant
    ) {
        Formatting color = switch (variant) {
            case SPIDER -> Formatting.DARK_PURPLE;
            case ROCKET -> Formatting.AQUA;
            case FAST -> Formatting.YELLOW;
            case SLOW -> Formatting.BLUE;
            case TNT -> Formatting.RED;
            case BLITZ -> Formatting.GOLD;
            default -> Formatting.GREEN;
        };

        creeper.setCustomName(
            Text.literal(variant).formatted(color, Formatting.BOLD)
        );

        creeper.setCustomNameVisible(true);
        creeper.setGlowing(true);

        if (variant.equals(BLITZ)) {
            ((CreeperEntityAccessor) creeper)
                .angryCreepers$setFuseTime(8);
        }

        Scoreboard scoreboard = server.getScoreboard();

        String teamName = "ac_" + variant.hashCode();

        Team team = scoreboard.getTeam(teamName);

        if (team == null) {
            team = scoreboard.addTeam(teamName);
        }

        team.setColor(color);

        scoreboard.addScoreHolderToTeam(
            creeper.getUuidAsString(),
            team
        );
    }
}
