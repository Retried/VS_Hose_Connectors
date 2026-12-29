package com.mk2525.vsfluidlink.util;

import com.mk2525.vsfluidlink.VsFluidLinkConfig;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Vector3d;
import org.slf4j.Logger;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import java.util.function.Function;

public class VSLinkUtil {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean shipLookupFailed = false;
    private static final Set<BlockEntity> LINK_BLOCK_ENTITIES = Collections.newSetFromMap(new WeakHashMap<>());

    public static void registerLinkBlockEntity(BlockEntity blockEntity) {
        if (blockEntity != null && blockEntity.getLevel() != null && !blockEntity.getLevel().isClientSide) {
            LINK_BLOCK_ENTITIES.add(blockEntity);
        }
    }

    public static void unregisterLinkBlockEntity(BlockEntity blockEntity) {
        if (blockEntity != null) {
            LINK_BLOCK_ENTITIES.remove(blockEntity);
        }
    }

    public static <T extends BlockEntity> boolean clearReciprocalLink(Level level, BlockPos selfPos, BlockPos targetPos, Class<T> type, Function<T, BlockPos> targetGetter, BiConsumer<T, BlockPos> targetSetter) {
        T target = findReciprocalLink(level, selfPos, targetPos, type, targetGetter);
        if (target != null) {
            targetSetter.accept(target, null);
            return true;
        }
        return false;
    }

    public static <T extends BlockEntity> T findReciprocalLink(Level level, BlockPos selfPos, BlockPos targetPos, Class<T> type, Function<T, BlockPos> targetGetter) {
        T direct = getLinkedBlockEntity(level, targetPos, type);
        if (direct != null && selfPos.equals(targetGetter.apply(direct))) {
            return direct;
        }

        for (BlockEntity candidate : Set.copyOf(LINK_BLOCK_ENTITIES)) {
            if (!type.isInstance(candidate) || candidate.isRemoved() || candidate.getLevel() != level) {
                continue;
            }
            if (!candidate.getBlockPos().equals(targetPos)) {
                continue;
            }
            T typed = type.cast(candidate);
            if (selfPos.equals(targetGetter.apply(typed))) {
                return typed;
            }
        }
        return null;
    }

    public static <T extends BlockEntity> boolean isReciprocalLink(Level level, BlockPos selfPos, BlockPos targetPos, Class<T> type, Function<T, BlockPos> targetGetter) {
        return findReciprocalLink(level, selfPos, targetPos, type, targetGetter) != null;
    }

    /**
     * True while the other end is only unloaded, for example because the chunks of a ship load later than
     * the world around it. The link must be kept then, unless the ship is already out of range.
     */
    public static boolean isWaitingForTarget(Level level, BlockPos selfPos, BlockPos targetPos) {
        if (level.isLoaded(targetPos)) return false;
        double maxDist = VsFluidLinkConfig.linkDisconnectionDistance();
        return getWorldPos(level, selfPos).distanceToSqr(getWorldPos(level, targetPos)) <= maxDist * maxDist;
    }

    private static <T extends BlockEntity> T getLinkedBlockEntity(Level level, BlockPos pos, Class<T> type) {
        if (level == null || pos == null || !level.isLoaded(pos)) {
            return null;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        return type.isInstance(blockEntity) ? type.cast(blockEntity) : null;
    }

    private static Object getShipManagingPos(Level level, BlockPos pos) {
        if (level == null) return null;
        try {
            // Called directly: listing the methods of VSGameUtilsKt by reflection fails on a
            // dedicated server, because some of their signatures contain client classes.
            return VSGameUtilsKt.getShipManagingPos(level, pos);
        } catch (RuntimeException | LinkageError e) {
            if (!shipLookupFailed) {
                shipLookupFailed = true;
                LOGGER.error("[VS Fluid Link] Failed to get ship for pos: " + pos, e);
            }
            return null;
        }
    }

    public static Long getShipId(Level level, BlockPos pos) {
        Object ship = getShipManagingPos(level, pos);
        if (ship != null) {
            try {
                Method getId = ship.getClass().getMethod("getId");
                return (Long) getId.invoke(ship);
            } catch (Exception e) {
                LOGGER.error("[VS Fluid Link] Failed to get ship ID for pos: " + pos, e);
            }
        }
        return null;
    }

    public static Vec3 getWorldPos(Level level, BlockPos pos) {
        Object ship = getShipManagingPos(level, pos);
        if (ship != null) {
            try {
                Method getTransform = ship.getClass().getMethod("getTransform");
                Object transform = getTransform.invoke(ship);

                Method getShipToWorld = transform.getClass().getMethod("getShipToWorld");
                Object shipToWorldMatrix = getShipToWorld.invoke(transform);

                Vector3d posInShip = new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);

                Class<?> matrix4dcClass = Class.forName("org.joml.Matrix4dc");
                Method transformPosition = matrix4dcClass.getMethod("transformPosition", Vector3d.class);
                transformPosition.invoke(shipToWorldMatrix, posInShip);

                return new Vec3(posInShip.x, posInShip.y, posInShip.z);
            } catch (Exception e) {
                LOGGER.error("[VS Fluid Link] getWorldPos (server) failed for pos: " + pos, e);
            }
        }
        return Vec3.atCenterOf(pos);
    }
    
    public static boolean isVirtualWorld(Level level) {
        if (level == null) return false;
        String className = level.getClass().getName();
        return className.contains("Virtual") || className.contains("Contraption") || className.contains("Schematic");
    }

    public static class WorldTransform {
        public final Vec3 position;
        public final Vec3 direction;

        public WorldTransform(Vec3 position, Vec3 direction) {
            this.position = position;
            this.direction = direction;
        }
    }

    public static WorldTransform getWorldTransform(Level level, BlockPos pos, Direction facing) {
        Object ship = getShipManagingPos(level, pos);
        Vector3d posInShip = new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        Vector3d dirInShip = new Vector3d(facing.getStepX(), facing.getStepY(), facing.getStepZ());

        if (ship != null) {
            try {
                Method getTransform = ship.getClass().getMethod("getTransform");
                Object transform = getTransform.invoke(ship);

                Method getShipToWorld = transform.getClass().getMethod("getShipToWorld");
                Object shipToWorldMatrix = getShipToWorld.invoke(transform);

                Class<?> matrix4dcClass = Class.forName("org.joml.Matrix4dc");
                Method transformPosition = matrix4dcClass.getMethod("transformPosition", Vector3d.class);
                Method transformDirection = matrix4dcClass.getMethod("transformDirection", Vector3d.class);

                transformPosition.invoke(shipToWorldMatrix, posInShip);
                transformDirection.invoke(shipToWorldMatrix, dirInShip);
            } catch (Exception e) {
                LOGGER.error("[VS Fluid Link] getWorldTransform (server) failed for pos: " + pos, e);
            }
        }

        return new WorldTransform(
            new Vec3(posInShip.x, posInShip.y, posInShip.z),
            new Vec3(dirInShip.x, dirInShip.y, dirInShip.z).normalize()
        );
    }

    public static Vec3 worldVectorToLocal(Level level, BlockPos origin, Vec3 worldVector) {
        Vec3 transformed = transformVsWorldVectorToLocal(level, origin, worldVector, false);
        return transformed != null ? transformed : worldVector;
    }

    public static Vec3 localVectorToWorld(Level level, BlockPos origin, Vec3 localVector) {
        Vec3 transformed = transformVsLocalVectorToWorld(level, origin, localVector, false);
        return transformed != null ? transformed : localVector;
    }

    private static Vec3 transformVsWorldVectorToLocal(Level level, BlockPos origin, Vec3 worldVector, boolean render) {
        Object ship = getShipManagingPos(level, origin);
        if (ship == null) return null;

        try {
            Method getTransform = ship.getClass().getMethod(render ? "getRenderTransform" : "getTransform");
            Object transform = getTransform.invoke(ship);

            Method getWorldToShip = transform.getClass().getMethod("getWorldToShip");
            Object worldToShipMatrix = getWorldToShip.invoke(transform);

            Vector3d result = new Vector3d(worldVector.x, worldVector.y, worldVector.z);
            Class<?> matrix4dcClass = Class.forName("org.joml.Matrix4dc");
            Method transformDirection = matrix4dcClass.getMethod("transformDirection", Vector3d.class);
            transformDirection.invoke(worldToShipMatrix, result);
            return new Vec3(result.x, result.y, result.z);
        } catch (Exception e) {
            LOGGER.debug("[VS Fluid Link] VS inverse vector transform failed for pos: {}", origin, e);
            return null;
        }
    }

    private static Vec3 transformVsLocalVectorToWorld(Level level, BlockPos origin, Vec3 localVector, boolean render) {
        Object ship = getShipManagingPos(level, origin);
        if (ship == null) return null;

        try {
            Method getTransform = ship.getClass().getMethod(render ? "getRenderTransform" : "getTransform");
            Object transform = getTransform.invoke(ship);

            Method getShipToWorld = transform.getClass().getMethod("getShipToWorld");
            Object shipToWorldMatrix = getShipToWorld.invoke(transform);

            Vector3d result = new Vector3d(localVector.x, localVector.y, localVector.z);
            Class<?> matrix4dcClass = Class.forName("org.joml.Matrix4dc");
            Method transformDirection = matrix4dcClass.getMethod("transformDirection", Vector3d.class);
            transformDirection.invoke(shipToWorldMatrix, result);
            return new Vec3(result.x, result.y, result.z);
        } catch (Exception e) {
            LOGGER.debug("[VS Fluid Link] VS vector transform failed for pos: {}", origin, e);
            return null;
        }
    }

    @OnlyIn(Dist.CLIENT)
    public static class Client {
        public static Vec3 getRenderWorldPos(Level level, BlockPos pos) {
            Object ship = getShipManagingPos(level, pos);
            if (ship != null) {
                try {
                    Method getRenderTransform = ship.getClass().getMethod("getRenderTransform");
                    Object transform = getRenderTransform.invoke(ship);

                    Method getShipToWorld = transform.getClass().getMethod("getShipToWorld");
                    Object shipToWorldMatrix = getShipToWorld.invoke(transform);

                    Vector3d posInShip = new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);

                    Class<?> matrix4dcClass = Class.forName("org.joml.Matrix4dc");
                    Method transformPosition = matrix4dcClass.getMethod("transformPosition", Vector3d.class);
                    transformPosition.invoke(shipToWorldMatrix, posInShip);

                    return new Vec3(posInShip.x, posInShip.y, posInShip.z);
                } catch (Exception e) {
                    LOGGER.error("[VS Fluid Link] getRenderWorldPos failed for pos: " + pos, e);
                }
            }
            return Vec3.atCenterOf(pos);
        }

        public static WorldTransform getRenderWorldTransform(Level level, BlockPos pos, Direction facing) {
            Object ship = getShipManagingPos(level, pos);
            Vector3d posInShip = new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            Vector3d dirInShip = new Vector3d(facing.getStepX(), facing.getStepY(), facing.getStepZ());

            if (ship != null) {
                try {
                    Method getRenderTransform = ship.getClass().getMethod("getRenderTransform");
                    Object transform = getRenderTransform.invoke(ship);

                    Method getShipToWorld = transform.getClass().getMethod("getShipToWorld");
                    Object shipToWorldMatrix = getShipToWorld.invoke(transform);

                    Class<?> matrix4dcClass = Class.forName("org.joml.Matrix4dc");
                    Method transformPosition = matrix4dcClass.getMethod("transformPosition", Vector3d.class);
                    Method transformDirection = matrix4dcClass.getMethod("transformDirection", Vector3d.class);

                    transformPosition.invoke(shipToWorldMatrix, posInShip);
                    transformDirection.invoke(shipToWorldMatrix, dirInShip);
                } catch (Exception e) {
                    LOGGER.error("[VS Fluid Link] getRenderWorldTransform failed for pos: " + pos, e);
                }
            }

            return new WorldTransform(
                new Vec3(posInShip.x, posInShip.y, posInShip.z),
                new Vec3(dirInShip.x, dirInShip.y, dirInShip.z).normalize()
            );
        }

        public static Vec3 renderWorldVectorToLocal(Level level, BlockPos origin, Vec3 worldVector) {
            Vec3 transformed = transformVsWorldVectorToLocal(level, origin, worldVector, true);
            return transformed != null ? transformed : worldVector;
        }

        public static Vec3 renderLocalVectorToWorld(Level level, BlockPos origin, Vec3 localVector) {
            Vec3 transformed = transformVsLocalVectorToWorld(level, origin, localVector, true);
            return transformed != null ? transformed : localVector;
        }
    }
}
