package mods.eln.core;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import mods.eln.solver.Equation;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * In-game diagnostic commands for ElectricalAge (/eln info, /eln eval <expr>).
 */
public final class ElnCommand {
    private ElnCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("eln")
                .then(Commands.literal("info")
                        .executes(ctx -> {
                            ctx.getSource().sendSuccess(
                                    () -> Component.translatable("command.eln.info"),
                                    false
                            );
                            return 1;
                        }))
                .then(Commands.literal("eval")
                        .then(Commands.argument("expression", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    String expr = StringArgumentType.getString(ctx, "expression");
                                    Equation equation = new Equation();
                                    equation.setUpDefaultOperatorAndMapper();
                                    equation.preProcess(expr);
                                    if (!equation.isValid()) {
                                        ctx.getSource().sendFailure(
                                                Component.translatable("command.eln.eval.invalid", expr)
                                        );
                                        return 0;
                                    }
                                    double result = equation.getValue();
                                    String formatted = String.format(Locale.ROOT, "%.4f", result);
                                    ctx.getSource().sendSuccess(
                                            () -> Component.translatable("command.eln.eval.result", expr, formatted),
                                            false
                                    );
                                    return 1;
                                })))
                .then(Commands.literal("showcase")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> {
                            var level = ctx.getSource().getLevel();
                            var origin = net.minecraft.core.BlockPos.containing(ctx.getSource().getPosition()).offset(2, 0, -14);
                            var caller = ctx.getSource().getPlayer();
                            ElnShowcaseBuilder.buildShowcase(level, origin, caller);
                            ctx.getSource().sendSuccess(
                                    () -> Component.literal("Выставочный стенд ElectricalAge построен (7 зон) рядом с вами!"),
                                    true
                            );
                            return 1;
                        })));
    }
}
