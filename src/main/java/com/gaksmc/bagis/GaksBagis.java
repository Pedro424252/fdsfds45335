package com.gaksmc.bagis;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GaksBagis implements ClientModInitializer {
    public static BagisConfig CONFIG = new BagisConfig();

    /** /bagis test <seviye> için örnek miktarlar (0..5). */
    private static final long[] TEST_AMOUNTS = {25_000L, 750_000L, 1_500_000L, 3_500_000L, 7_500_000L, 12_500_000L};

    @Override
    public void onInitializeClient() {
        CONFIG = BagisConfig.load();

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> onMessage(message.getString()));

        HudElementRegistry.attachElementAfter(
                VanillaHudElements.MISC_OVERLAYS,
                Identifier.of("gaksbagis", "alert"),
                (context, tickCounter) -> AlertManager.render(context)
        );

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("bagis")
                        .then(ClientCommandManager.literal("test")
                                .then(ClientCommandManager.argument("seviye", IntegerArgumentType.integer(0, 5))
                                        .executes(ctx -> {
                                            int tier = IntegerArgumentType.getInteger(ctx, "seviye");
                                            AlertManager.push(selfName("Gaks_Test"), TEST_AMOUNTS[tier]);
                                            ctx.getSource().sendFeedback(Text.literal("Test bağışı gönderildi (seviye " + tier + ")."));
                                            return 1;
                                        })))
                        .then(ClientCommandManager.literal("temizle")
                                .executes(ctx -> {
                                    AlertManager.clear();
                                    ctx.getSource().sendFeedback(Text.literal("Bağış kuyruğu temizlendi."));
                                    return 1;
                                }))
                        .then(ClientCommandManager.literal("yenile")
                                .executes(ctx -> {
                                    CONFIG = BagisConfig.load();
                                    ctx.getSource().sendFeedback(Text.literal("Ayarlar yeniden yüklendi."));
                                    return 1;
                                }))
                        .then(ClientCommandManager.argument("isim", StringArgumentType.word())
                                .then(ClientCommandManager.argument("miktar", LongArgumentType.longArg(1))
                                        .executes(ctx -> {
                                            String name = StringArgumentType.getString(ctx, "isim");
                                            long amount = LongArgumentType.getLong(ctx, "miktar");
                                            AlertManager.push(name, amount);
                                            ctx.getSource().sendFeedback(Text.literal(name + " için bağış gösteriliyor: " + amount));
                                            return 1;
                                        })))));
    }

    private static String selfName(String fallback) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player != null ? mc.player.getName().getString() : fallback;
    }

    /** Sunucudan gelen her sistem mesajı buraya düşer; para mesajı kalıbına uyarsa bağış başlar. */
    private static void onMessage(String raw) {
        BagisConfig cfg = CONFIG;
        if (cfg == null || !cfg.enabled || raw == null || raw.isEmpty()) return;

        for (Pattern p : cfg.compiled()) {
            Matcher m = p.matcher(raw);
            if (!m.find()) continue;

            String name;
            String amountText;
            try {
                name = m.group("name");
                amountText = m.group("amount");
            } catch (IllegalArgumentException e) {
                continue; // regex'te name/amount grubu yok
            }
            if (name == null || amountText == null) continue;

            String digits = amountText.replaceAll("[^0-9]", "");
            if (digits.isEmpty() || digits.length() > 18) continue;
            long amount = Long.parseLong(digits);
            if (amount < cfg.minAmount) continue;
            if (cfg.ignoreSelf && name.equalsIgnoreCase(selfName(""))) return;

            AlertManager.push(name, amount);
            return;
        }
    }
}
