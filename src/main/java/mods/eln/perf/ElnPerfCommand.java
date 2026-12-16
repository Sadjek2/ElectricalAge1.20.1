package mods.eln.perf;

import com.mojang.brigadier.CommandDispatcher;
import mods.eln.ElnMod;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Locale;
import java.util.Map;

/**
 * Registers {@code /eln perf} and {@code /eln perf reset} server commands for TPS diagnostics.
 */
@Mod.EventBusSubscriber(modid = ElnMod.MOD_ID)
public final class ElnPerfCommand {
    private ElnPerfCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("eln")
                .then(Commands.literal("perf")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> showPerf(ctx.getSource()))
                        .then(Commands.literal("reset")
                                .executes(ctx -> {
                                    TickPerformanceMonitor.reset();
                                    ctx.getSource().sendSuccess(() -> Component.literal("[ELN Perf] Metrics reset."), false);
                                    return 1;
                                }))));
    }

    private static int showPerf(CommandSourceStack source) {
        Map<String, TickPerformanceMonitor.Snapshot> snapshots = TickPerformanceMonitor.getSnapshots();
        if (snapshots.isEmpty()) {
            source.sendSuccess(() -> Component.literal("[ELN Perf] No samples recorded yet."), false);
            return 1;
        }
        source.sendSuccess(() -> Component.literal("[ELN Perf] Subsystem tick timings:"), false);
        for (TickPerformanceMonitor.Snapshot snap : snapshots.values()) {
            source.sendSuccess(() -> Component.literal(String.format(
                    Locale.ROOT,
                    "  %s: avg=%.4f ms, peak=%.4f ms (%d samples)",
                    snap.subsystem(), snap.avgMs(), snap.peakMs(), snap.samples()
            )), false);
        }
        return snapshots.size();
    }
}
