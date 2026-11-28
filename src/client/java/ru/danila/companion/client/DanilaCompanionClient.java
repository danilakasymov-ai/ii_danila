package ru.danila.companion.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import ru.danila.companion.DanilaCompanion;
import ru.danila.companion.client.renderer.DanilaRenderer;

public class DanilaCompanionClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(DanilaCompanion.DANILA_ENTITY, DanilaRenderer::new);
    }
}
