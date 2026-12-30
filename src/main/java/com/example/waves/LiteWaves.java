package com.example.waves;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class LiteWaves implements ClientModInitializer {
    private static int height = 4;
    private static int speed = 2;
    private final Path config = FabricLoader.getInstance().getConfigDir().resolve("litewaves.txt");

    @Override
    public void onInitializeClient() {
        load();
        WorldRenderEvents.START.register(context -> {
            ShaderProgram program = GameRenderer.getRenderTypeTranslucentProgram();
            if (program == null) return;
            GlUniform h = program.getUniform("WaveHeight");
            GlUniform s = program.getUniform("WaveSpeed");
            if (h != null) h.set(height / 10f);
            if (s != null) s.set((float) speed);
        });

        ClientTickEvents.END_CLIENT_TICK.register(this::moveBoat);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
            dispatcher.register(literal("waves")
                .then(literal("height").then(argument("value", IntegerArgumentType.integer(0, 10))
                    .executes(c -> {
                        height = IntegerArgumentType.getInteger(c, "value");
                        save();
                        c.getSource().sendFeedback(Text.literal("ارتفاع الأمواج: " + height));
                        return 1;
                    })))
                .then(literal("speed").then(argument("value", IntegerArgumentType.integer(1, 5))
                    .executes(c -> {
                        speed = IntegerArgumentType.getInteger(c, "value");
                        save();
                        c.getSource().sendFeedback(Text.literal("سرعة الأمواج: " + speed));
                        return 1;
                    })))));
    }

    private static double wave(double x, double z, long time) {
        double k = Math.PI * 2 / 16;
        double t = (time % 24000) / 24000.0 * Math.PI * 2 * speed;
        double a = Math.sin(k * (x + z) + t * 100);
        double b = Math.sin(k * (2 * x - z) + t * 170);
        double c = Math.sin(k * (x + 3 * z) + t * 230);
        return (a * 0.5 + b * 0.3 + c * 0.2) * height / 10.0;
    }

    private void moveBoat(MinecraftClient client) {
        if (client.world == null || client.player == null || client.isPaused() || height == 0) return;
        if (!(client.player.getVehicle() instanceof BoatEntity boat)) return;

        BlockPos pos = BlockPos.ofFloored(boat.getX(), boat.getY() + 1.5, boat.getZ());
        for (int i = 0; i < 4; i++, pos = pos.down()) {
            if (!client.world.getFluidState(pos).isIn(FluidTags.WATER)) continue;
            double surface = pos.getY() + client.world.getFluidState(pos).getHeight(client.world, pos);
            double target = surface - 0.1 + wave(boat.getX(), boat.getZ(), client.world.getTime());
            Vec3d v = boat.getVelocity();
            boat.setVelocity(v.x, (target - boat.getY()) * 0.4, v.z);
            return;
        }
    }

    private void load() {
        try {
            String[] parts = Files.readString(config).trim().split(" ");
            height = Math.clamp(Integer.parseInt(parts[0]), 0, 10);
            speed = Math.clamp(Integer.parseInt(parts[1]), 1, 5);
        } catch (IOException | RuntimeException ignored) {
        }
    }

    private void save() {
        try {
            Files.writeString(config, height + " " + speed);
        } catch (IOException ignored) {
        }
    }
}
