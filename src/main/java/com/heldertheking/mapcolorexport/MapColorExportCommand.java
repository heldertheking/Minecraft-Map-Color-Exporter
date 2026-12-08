package com.heldertheking.mapcolorexport;

import com.google.gson.GsonBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

@EventBusSubscriber(modid = "mapcolorexporter", value = Dist.CLIENT)
public final class MapColorExportCommand {

    private record Entry(int id, String name, String rgb, Set<String> blocks) {}

    private MapColorExportCommand() {}

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("mapcolorexporter")
                        .then(Commands.literal("exporter")
                                // Optional: defaults to <minecraft_dir>/mapcolorexporter if <out_dir> is omitted
                                .executes(ctx -> export(ctx, FMLPaths.GAMEDIR.get().resolve("mapcolorexporter")))
                                // With explicit <out_dir> argument
                                .then(Commands.argument("out_dir", StringArgumentType.greedyString())
                                        .executes(ctx -> {
                                            String rawPath = StringArgumentType.getString(ctx, "out_dir").trim();
                                            // Strip surrounding quotes if the user typed "/mapcolorexporter exporter \"C:/my path\""
                                            if (rawPath.startsWith("\"") && rawPath.endsWith("\"") && rawPath.length() >= 2) {
                                                rawPath = rawPath.substring(1, rawPath.length() - 1);
                                            }

                                            try {
                                                Path outDir = Paths.get(rawPath);
                                                // Resolve relative paths against the Minecraft instance directory
                                                if (!outDir.isAbsolute()) {
                                                    outDir = FMLPaths.GAMEDIR.get().resolve(outDir);
                                                }
                                                return export(ctx, outDir.normalize());
                                            } catch (InvalidPathException e) {
                                                ctx.getSource().sendFailure(
                                                        Component.literal("Invalid output path: " + e.getMessage())
                                                );
                                                return 0;
                                            }
                                        })
                                )
                        )
        );
    }

    private static int export(CommandContext<CommandSourceStack> context, Path outDir) {
        CommandSourceStack source = context.getSource();

        try {
            // Collect the blocks for each color ID, checking every block state
            Map<Integer, Set<String>> blocksById = new HashMap<>();
            for (Block block : BuiltInRegistries.BLOCK) {
                String blockName = BuiltInRegistries.BLOCK.getKey(block).toString();

                for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                    MapColor color = state.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
                    blocksById.computeIfAbsent(color.id, k -> new TreeSet<>()).add(blockName);
                }
            }

            // MapColor has no name property, so read the constant names
            List<Entry> entries = new ArrayList<>();
            for (Field field : MapColor.class.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) || field.getType() != MapColor.class) {
                    continue;
                }

                MapColor color = (MapColor) field.get(null);
                entries.add(new Entry(
                        color.id,
                        field.getName(),
                        String.format("#%06X", color.col),
                        blocksById.getOrDefault(color.id, Set.of())));
            }
            entries.sort(Comparator.comparingInt(Entry::id));

            outDir = outDir.toAbsolutePath();
            Files.createDirectories(outDir);
            Path file = outDir.resolve("map_colors.json");
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(entries));

            source.sendSuccess(() -> Component.literal("Wrote " + file), false);
            return 1;
        } catch (IOException | IllegalAccessException e) {
            source.sendFailure(Component.literal("Export failed: " + e.getMessage()));
            return 0;
        }
    }
}