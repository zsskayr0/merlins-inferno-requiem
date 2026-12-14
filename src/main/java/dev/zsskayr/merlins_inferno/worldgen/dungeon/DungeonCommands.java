package dev.zsskayr.merlins_inferno.worldgen.dungeon;

import java.util.List;
import java.util.Optional;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

/**
 * {@code /merlins_inferno dungeon <structure> [seed]}: builds a dungeon structure (surface and all) with its surface on the
 * block under the caller, from a chosen seed, so the same layout can be walked again. {@code /place structure} gives a random one.
 */
public final class DungeonCommands {
    private DungeonCommands() {
    }

    public static void registerRegistry(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(DungeonProfile.REGISTRY_KEY, DungeonProfile.CODEC);
    }

    private static final SuggestionProvider<CommandSourceStack> DUNGEONS = (ctx, builder) -> SharedSuggestionProvider.suggestResource(
            ctx.getSource().registryAccess().registryOrThrow(Registries.STRUCTURE).entrySet().stream()
                    .filter(e -> e.getValue() instanceof DungeonStructure).map(e -> e.getKey().location()), builder);

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("merlins_inferno")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("dungeon")
                        .then(Commands.argument("structure", ResourceLocationArgument.id()).suggests(DUNGEONS)
                                .executes(ctx -> build(ctx, RandomSource.create().nextLong()))
                                .then(Commands.argument("seed", LongArgumentType.longArg())
                                        .executes(ctx -> build(ctx, LongArgumentType.getLong(ctx, "seed")))))));
    }

    private static int build(CommandContext<CommandSourceStack> ctx, long seed) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();
        ResourceLocation id = ResourceLocationArgument.getId(ctx, "structure");
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id);
        if (!(structure instanceof DungeonStructure dungeon)) {
            source.sendFailure(Component.literal(id + " is not a dungeon structure"));
            return 0;
        }
        RandomSource random = RandomSource.create(seed);
        Optional<ResourceLocation> top = dungeon.surface().getRandomValue(random);
        Rotation rotation = Rotation.getRandom(random);
        BlockPos ground = BlockPos.containing(source.getPosition()).below();
        List<StructurePiece> pieces = dungeon.build(level.registryAccess(), level.getStructureManager(), top.orElse(null), rotation, ground,
                random.nextLong(), level.getMinBuildHeight());
        if (pieces == null) {
            source.sendFailure(Component.literal("No layout fits here (too close to the bottom of the world, or the profile is missing)."));
            return 0;
        }
        StructureStart start = new StructureStart(dungeon, new ChunkPos(ground), 0, new PiecesContainer(pieces));
        BoundingBox box = start.getBoundingBox();
        ChunkPos a = new ChunkPos(SectionPos.blockToSectionCoord(box.minX()), SectionPos.blockToSectionCoord(box.minZ()));
        ChunkPos b = new ChunkPos(SectionPos.blockToSectionCoord(box.maxX()), SectionPos.blockToSectionCoord(box.maxZ()));
        ChunkPos.rangeClosed(a, b).forEach(cp -> {
            level.getChunk(cp.x, cp.z);
            start.placeInChunk(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                    new BoundingBox(cp.getMinBlockX(), level.getMinBuildHeight(), cp.getMinBlockZ(), cp.getMaxBlockX(), level.getMaxBuildHeight(),
                            cp.getMaxBlockZ()), cp);
        });
        long rooms = pieces.stream().filter(p -> p instanceof DungeonRoomPiece r && !"corridor".equals(r.kind())).count();
        StructurePiece stair = pieces.stream().filter(p -> p instanceof DungeonShapedPiece.Stair).findFirst().orElse(null);
        BlockPos at = stair != null ? stair.getBoundingBox().getCenter() : ground;
        String tp = "/tp @s " + at.getX() + " " + (ground.getY() + 1) + " " + at.getZ();
        source.sendSuccess(() -> Component.literal("Built " + id + " (seed " + seed + "): " + rooms + " rooms, " + pieces.size() + " pieces. ")
                .append(Component.literal("[stair]").withStyle(s -> s.withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, tp))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(tp))))), true);
        return 1;
    }
}
