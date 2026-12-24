package mchorse.mclib.commands.model;

import com.mojang.brigadier.arguments.*;
import net.minecraft.command.arguments.EntityArgument;
import net.minecraft.command.arguments.BlockPosArgument;
import net.minecraft.command.arguments.Vec3Argument;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;

public final class Arguments
{
    private Arguments() {}
    public static ArgumentSpec<ServerPlayerEntity> player(String name)
    { return ArgumentSpec.resolved(name, EntityArgument.player(), ServerPlayerEntity.class, EntityArgument::getPlayer); }
    public static ArgumentSpec<Entity> entity(String name)
    { return ArgumentSpec.resolved(name, EntityArgument.entity(), Entity.class, EntityArgument::getEntity); }
    public static ArgumentSpec<BlockPos> loadedBlockPos(String name)
    { return ArgumentSpec.resolved(name, BlockPosArgument.blockPos(), BlockPos.class, BlockPosArgument::getLoadedBlockPos); }
    public static ArgumentSpec<Vector3d> vec3(String name)
    { return ArgumentSpec.resolved(name, Vec3Argument.vec3(), Vector3d.class, Vec3Argument::getVec3); }
    public static ArgumentSpec<String> word(String name)
    { return ArgumentSpec.of(name, StringArgumentType.word(), String.class); }
    public static ArgumentSpec<String> string(String name)
    { return ArgumentSpec.of(name, StringArgumentType.string(), String.class); }
    public static ArgumentSpec<String> greedyString(String name)
    { return ArgumentSpec.of(name, StringArgumentType.greedyString(), String.class).terminal(); }
    public static ArgumentSpec<Integer> integer(String name, int min, int max)
    {
        if (min > max) throw new IllegalArgumentException("Invalid integer range");
        return ArgumentSpec.of(name, IntegerArgumentType.integer(min, max), Integer.class);
    }
    public static ArgumentSpec<Double> decimal(String name, double min, double max)
    {
        if (!Double.isFinite(min) || !Double.isFinite(max) || min > max)
            throw new IllegalArgumentException("Invalid decimal range");
        return ArgumentSpec.of(name, DoubleArgumentType.doubleArg(min, max), Double.class);
    }
    public static ArgumentSpec<Boolean> bool(String name)
    { return ArgumentSpec.of(name, BoolArgumentType.bool(), Boolean.class); }
}
