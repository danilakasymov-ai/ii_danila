package ru.danila.companion;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class DanilaCompanion implements ModInitializer {
    public static final String MOD_ID = "danila_ai_companion";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final ResourceKey<EntityType<?>> DANILA_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(MOD_ID, "danila")
    );

    public static final EntityType<DanilaEntity> DANILA_ENTITY = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            DANILA_KEY,
            EntityType.Builder.of(DanilaEntity::new, MobCategory.CREATURE)
                    .sized(0.6f, 1.8f)
                    .build(DANILA_KEY)
    );

    private static MinecraftServer currentServer;
    private static DanilaVoiceHttpServer httpServer;

    @Override
    public void onInitialize() {
        FabricDefaultAttributeRegistry.register(DANILA_ENTITY, DanilaEntity.createAttributes());

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            currentServer = server;
            httpServer = new DanilaVoiceHttpServer(8765);
            httpServer.start();
            LOGGER.info("Danila Voice HTTP Server запущен на порту 8765");
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            if (httpServer != null) {
                httpServer.stop();
                httpServer = null;
            }
            currentServer = null;
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(Commands.literal("danila")
                    .then(Commands.literal("spawn").executes(ctx -> {
                        ServerPlayer player = ctx.getSource().getPlayerOrException();
                        ServerLevel level = player.serverLevel();
                        DanilaEntity danila = new DanilaEntity(DANILA_ENTITY, level);
                        danila.setPos(player.getX() + 1.5, player.getY(), player.getZ() + 1.5);
                        danila.setOwnerUUID(player.getUUID());
                        danila.setCustomName(Component.literal("Данила"));
                        danila.setCustomNameVisible(true);
                        level.addFreshEntity(danila);
                        player.sendSystemMessage(Component.literal("§a[Данила] Здарова! Я тут. Говори в микрофон или пиши /danila say <текст>"));
                        return 1;
                    }))
                    .then(Commands.literal("tp").executes(ctx -> {
                        ServerPlayer player = ctx.getSource().getPlayerOrException();
                        DanilaEntity danila = findDanila(player.serverLevel());
                        if (danila != null) {
                            danila.teleportTo(player.getX() + 1, player.getY(), player.getZ() + 1);
                            player.sendSystemMessage(Component.literal("§a[Данила] Телепортировался к тебе!"));
                        } else {
                            player.sendSystemMessage(Component.literal("§cДанила не найден. Напиши /danila spawn"));
                        }
                        return 1;
                    }))
                    .then(Commands.literal("say")
                            .then(Commands.argument("text", StringArgumentType.greedyString())
                                    .executes(ctx -> {
                                        ServerPlayer player = ctx.getSource().getPlayerOrException();
                                        String text = StringArgumentType.getString(ctx, "text");
                                        player.sendSystemMessage(Component.literal("§7[Ты -> Даниле]: §f" + text));
                                        DanilaAI.askAsync(text, player.serverLevel(), reply -> {
                                            handleVoiceOrChatInteraction(text, reply);
                                        });
                                        return 1;
                                    }))));
        });
    }

    public static void handleVoiceOrChatInteraction(String playerSaid, String reply) {
        if (currentServer == null) return;
        currentServer.execute(() -> {
            for (ServerPlayer player : currentServer.getPlayerList().getPlayers()) {
                if (playerSaid != null && !playerSaid.isBlank()) {
                    player.sendSystemMessage(Component.literal("§e[Микрофон]: §f" + playerSaid));
                }
                if (reply != null && !reply.isBlank()) {
                    player.sendSystemMessage(Component.literal("§b[Данила]: §f" + reply));
                }
                DanilaEntity danila = findDanila(player.serverLevel());
                if (danila != null) {
                    danila.executeVoiceCommand(playerSaid + " " + reply, player);
                }
            }
        });
    }

    public static DanilaEntity findDanila(ServerLevel level) {
        List<? extends DanilaEntity> list = level.getEntities(DANILA_ENTITY, e -> true);
        return list.isEmpty() ? null : list.get(0);
    }
}
