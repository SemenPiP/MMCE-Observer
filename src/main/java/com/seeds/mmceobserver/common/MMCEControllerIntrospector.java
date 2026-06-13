package com.seeds.mmceobserver.common;

import com.seeds.mmceobserver.common.network.ControllerPanelDataMessage;
import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;

import java.lang.reflect.Array;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public final class MMCEControllerIntrospector {
    private static final String CONTROLLER_CLASS_NAME = "hellfirepvp.modularmachinery.common.tiles.base.TileMultiblockMachineController";
    private static final String FACTORY_CONTROLLER_CLASS_NAME = "hellfirepvp.modularmachinery.common.tiles.TileFactoryController";
    private static Class<?> controllerClass;
    private static Class<?> factoryControllerClass;
    private static boolean controllerClassChecked;
    private static boolean factoryControllerClassChecked;

    private MMCEControllerIntrospector() {
    }

    public static boolean isControllerTile(TileEntity tile) {
        Class<?> clazz = getControllerClass();
        return tile != null && clazz != null && clazz.isInstance(tile);
    }

    public static ControllerPanelDataMessage createPanelData(BlockPos pos, TileEntity tile) {
        boolean factory = isFactoryControllerTile(tile);
        boolean formed = callBoolean(tile, "isStructureFormed", false);
        Object machine = call(tile, "getFoundMachine");
        String machineRegistryName = objectToString(call(machine, "getRegistryName"));
        String machineFallbackName = firstNonEmpty(
            callString(machine, "getLocalizedName"),
            callString(machine, "getOriginalLocalizedName")
        );
        if (machineRegistryName.isEmpty()) {
            Block block = tile.getWorld().getBlockState(pos).getBlock();
            if (block.getRegistryName() != null) {
                machineRegistryName = block.getRegistryName().toString();
            }
        }

        String statusKey = tile.getWorld().getStrongPower(pos) > 0
            ? "gui.controller.status.redstone_stopped"
            : callString(call(tile, "getControllerStatus"), "getUnlocMessage");

        List<ControllerPanelDataMessage.ThreadData> threads = formed ? collectThreads(tile, factory) : new ArrayList<>();
        int coreThreadCount = countCoreThreads(threads);
        int runningThreads = threads.size();
        int maxThreads = factory
            ? Math.max(runningThreads, callInt(tile, "getMaxThreads", runningThreads) + coreThreadCount)
            : Math.max(1, runningThreads);
        int parallelism = calculateParallelism(threads);
        int maxParallelism = factory
            ? callInt(tile, "getTotalParallelism", parallelism)
            : callInt(tile, "getMaxParallelism", parallelism);
        if (maxParallelism <= 0) {
            maxParallelism = Math.max(1, parallelism);
        }

        int usedTime = callInt(tile, "usedTimeAvg", 0);
        int searchUsedTime = callInt(tile, "recipeSearchUsedTimeAvg", 0);
        Object workMode = call(tile, "getWorkMode");
        String workModeDisplay = callString(workMode, "getDisplayName");
        long executeGroupId = callLong(tile, "getExecuteGroupId", -1L);

        return new ControllerPanelDataMessage(
            pos, factory, formed, machineRegistryName, machineFallbackName, statusKey,
            Math.max(1, parallelism), maxParallelism, runningThreads, maxThreads,
            usedTime, searchUsedTime, workModeDisplay, executeGroupId, threads
        );
    }

    private static List<ControllerPanelDataMessage.ThreadData> collectThreads(TileEntity tile, boolean factory) {
        List<ControllerPanelDataMessage.ThreadData> threads = new ArrayList<>();
        if (factory) {
            Object coreThreads = call(tile, "getCoreRecipeThreads");
            if (coreThreads instanceof Map) {
                for (Object thread : ((Map<?, ?>) coreThreads).values()) {
                    addThreadData(threads, thread, threads.size(), true);
                }
            }

            Object factoryThreads = call(tile, "getFactoryRecipeThreadList");
            if (factoryThreads instanceof Collection) {
                for (Object thread : (Collection<?>) factoryThreads) {
                    addThreadData(threads, thread, threads.size(), false);
                }
                return threads;
            }
        }

        Object recipeThreads = call(tile, "getRecipeThreadList");
        int length = getArrayLength(recipeThreads);
        for (int i = 0; i < length; i++) {
            addThreadData(threads, Array.get(recipeThreads, i), threads.size(), false);
        }
        return threads;
    }

    private static void addThreadData(List<ControllerPanelDataMessage.ThreadData> threads, Object thread, int index, boolean defaultCoreThread) {
        if (thread == null) {
            return;
        }
        Object status = call(thread, "getStatus");
        Object activeRecipe = call(thread, "getActiveRecipe");
        boolean coreThread = callBoolean(thread, "isCoreThread", defaultCoreThread);
        String threadName = coreThread ? callString(thread, "getThreadName") : "";
        String statusKey = callString(status, "getUnlocMessage");
        if (statusKey.isEmpty()) {
            statusKey = "gui.controller.status.idle";
        }
        int totalTick = Math.max(callInt(activeRecipe, "getTotalTick", 0), 0);
        int tick = Math.max(callInt(activeRecipe, "getTick", 0), 0);
        int parallelism = Math.max(callInt(activeRecipe, "getParallelism", 1), 1);
        int maxParallelism = Math.max(callInt(activeRecipe, "getMaxParallelism", parallelism), parallelism);
        threads.add(new ControllerPanelDataMessage.ThreadData(
            index,
            coreThread,
            threadName,
            statusKey,
            callBoolean(status, "isCrafting", false),
            totalTick > 0 ? Math.min(tick, totalTick) : 0,
            totalTick,
            activeRecipe == null ? 1 : parallelism,
            activeRecipe == null ? 1 : maxParallelism
        ));
    }

    private static int calculateParallelism(List<ControllerPanelDataMessage.ThreadData> threads) {
        int parallelism = 1;
        for (ControllerPanelDataMessage.ThreadData thread : threads) {
            if (thread.getTotalTick() > 0 && thread.getParallelism() > 1) {
                parallelism += thread.getParallelism() - 1;
            }
        }
        return parallelism;
    }

    private static int countCoreThreads(List<ControllerPanelDataMessage.ThreadData> threads) {
        int count = 0;
        for (ControllerPanelDataMessage.ThreadData thread : threads) {
            if (thread.isCoreThread()) {
                count++;
            }
        }
        return count;
    }

    private static boolean isFactoryControllerTile(TileEntity tile) {
        Class<?> clazz = getFactoryControllerClass();
        return tile != null && clazz != null && clazz.isInstance(tile);
    }

    private static Class<?> getControllerClass() {
        if (!controllerClassChecked) {
            controllerClass = resolveClass(CONTROLLER_CLASS_NAME);
            controllerClassChecked = true;
        }
        return controllerClass;
    }

    private static Class<?> getFactoryControllerClass() {
        if (!factoryControllerClassChecked) {
            factoryControllerClass = resolveClass(FACTORY_CONTROLLER_CLASS_NAME);
            factoryControllerClassChecked = true;
        }
        return factoryControllerClass;
    }

    private static Class<?> resolveClass(String className) {
        try {
            return Class.forName(className);
        } catch (ClassNotFoundException ignored) {
            return null;
        }
    }

    private static Object call(Object target, String methodName) {
        if (target == null) {
            return null;
        }
        try {
            Method method = target.getClass().getMethod(methodName);
            return method.invoke(target);
        } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException ignored) {
            return null;
        }
    }

    private static boolean callBoolean(Object target, String methodName, boolean fallback) {
        Object value = call(target, methodName);
        return value instanceof Boolean ? (Boolean) value : fallback;
    }

    private static int callInt(Object target, String methodName, int fallback) {
        Object value = call(target, methodName);
        return value instanceof Number ? ((Number) value).intValue() : fallback;
    }

    private static long callLong(Object target, String methodName, long fallback) {
        Object value = call(target, methodName);
        return value instanceof Number ? ((Number) value).longValue() : fallback;
    }

    private static String callString(Object target, String methodName) {
        return objectToString(call(target, methodName));
    }

    private static String objectToString(Object value) {
        return value == null ? "" : value.toString();
    }

    private static String firstNonEmpty(String first, String second) {
        return first == null || first.isEmpty() ? objectToString(second) : first;
    }

    private static int getArrayLength(Object value) {
        return value != null && value.getClass().isArray() ? Array.getLength(value) : 0;
    }
}
