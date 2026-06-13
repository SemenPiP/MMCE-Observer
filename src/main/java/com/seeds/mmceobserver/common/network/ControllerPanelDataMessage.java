package com.seeds.mmceobserver.common.network;

import com.seeds.mmceobserver.MMCEObserver;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.util.ArrayList;
import java.util.List;

public class ControllerPanelDataMessage implements IMessage {
    private BlockPos pos = new BlockPos(0, 0, 0);
    private boolean factory;
    private boolean structureFormed;
    private String machineRegistryName = "";
    private String machineFallbackName = "";
    private String statusKey = "";
    private int parallelism;
    private int maxParallelism;
    private int runningThreads;
    private int maxThreads;
    private int usedTime;
    private int searchUsedTime;
    private String workMode = "";
    private long executeGroupId = -1L;
    private List<ThreadData> threads = new ArrayList<>();

    public ControllerPanelDataMessage() {
    }

    public ControllerPanelDataMessage(BlockPos pos, boolean factory, boolean structureFormed,
                                      String machineRegistryName, String machineFallbackName, String statusKey,
                                      int parallelism, int maxParallelism, int runningThreads, int maxThreads,
                                      int usedTime, int searchUsedTime, String workMode, long executeGroupId,
                                      List<ThreadData> threads) {
        this.pos = pos;
        this.factory = factory;
        this.structureFormed = structureFormed;
        this.machineRegistryName = safe(machineRegistryName);
        this.machineFallbackName = safe(machineFallbackName);
        this.statusKey = safe(statusKey);
        this.parallelism = parallelism;
        this.maxParallelism = maxParallelism;
        this.runningThreads = runningThreads;
        this.maxThreads = maxThreads;
        this.usedTime = usedTime;
        this.searchUsedTime = searchUsedTime;
        this.workMode = safe(workMode);
        this.executeGroupId = executeGroupId;
        this.threads = threads == null ? new ArrayList<>() : new ArrayList<>(threads);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.pos = BlockPos.fromLong(buf.readLong());
        this.factory = buf.readBoolean();
        this.structureFormed = buf.readBoolean();
        this.machineRegistryName = ByteBufUtils.readUTF8String(buf);
        this.machineFallbackName = ByteBufUtils.readUTF8String(buf);
        this.statusKey = ByteBufUtils.readUTF8String(buf);
        this.parallelism = buf.readInt();
        this.maxParallelism = buf.readInt();
        this.runningThreads = buf.readInt();
        this.maxThreads = buf.readInt();
        this.usedTime = buf.readInt();
        this.searchUsedTime = buf.readInt();
        this.workMode = ByteBufUtils.readUTF8String(buf);
        this.executeGroupId = buf.readLong();
        int count = Math.max(0, buf.readInt());
        this.threads = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            this.threads.add(ThreadData.read(buf));
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeLong(pos.toLong());
        buf.writeBoolean(factory);
        buf.writeBoolean(structureFormed);
        ByteBufUtils.writeUTF8String(buf, safe(machineRegistryName));
        ByteBufUtils.writeUTF8String(buf, safe(machineFallbackName));
        ByteBufUtils.writeUTF8String(buf, safe(statusKey));
        buf.writeInt(parallelism);
        buf.writeInt(maxParallelism);
        buf.writeInt(runningThreads);
        buf.writeInt(maxThreads);
        buf.writeInt(usedTime);
        buf.writeInt(searchUsedTime);
        ByteBufUtils.writeUTF8String(buf, safe(workMode));
        buf.writeLong(executeGroupId);
        buf.writeInt(threads.size());
        for (ThreadData thread : threads) {
            thread.write(buf);
        }
    }

    private static String safe(String text) {
        return text == null ? "" : text;
    }

    public BlockPos getPos() {
        return pos;
    }

    public boolean isFactory() {
        return factory;
    }

    public boolean isStructureFormed() {
        return structureFormed;
    }

    public String getMachineRegistryName() {
        return machineRegistryName;
    }

    public String getMachineFallbackName() {
        return machineFallbackName;
    }

    public String getStatusKey() {
        return statusKey;
    }

    public String getRecipeRegistryName() {
        return "";
    }

    public int getActiveRecipeCount() {
        return 0;
    }

    public int getProgressTick() {
        return 0;
    }

    public int getProgressTotal() {
        return 0;
    }

    public int getParallelism() {
        return parallelism;
    }

    public int getMaxParallelism() {
        return maxParallelism;
    }

    public int getRunningThreads() {
        return runningThreads;
    }

    public int getMaxThreads() {
        return maxThreads;
    }

    public int getUsedTime() {
        return usedTime;
    }

    public int getSearchUsedTime() {
        return searchUsedTime;
    }

    public String getWorkMode() {
        return workMode;
    }

    public long getExecuteGroupId() {
        return executeGroupId;
    }

    public List<ThreadData> getThreads() {
        return threads;
    }

    public static class ThreadData {
        private final int index;
        private final boolean coreThread;
        private final String threadName;
        private final String statusKey;
        private final boolean crafting;
        private final int tick;
        private final int totalTick;
        private final int parallelism;
        private final int maxParallelism;

        public ThreadData(int index, boolean coreThread, String threadName, String statusKey, boolean crafting,
                          int tick, int totalTick, int parallelism, int maxParallelism) {
            this.index = index;
            this.coreThread = coreThread;
            this.threadName = safe(threadName);
            this.statusKey = safe(statusKey);
            this.crafting = crafting;
            this.tick = tick;
            this.totalTick = totalTick;
            this.parallelism = parallelism;
            this.maxParallelism = maxParallelism;
        }

        private static ThreadData read(ByteBuf buf) {
            return new ThreadData(
                buf.readInt(),
                buf.readBoolean(),
                ByteBufUtils.readUTF8String(buf),
                ByteBufUtils.readUTF8String(buf),
                buf.readBoolean(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt()
            );
        }

        private void write(ByteBuf buf) {
            buf.writeInt(index);
            buf.writeBoolean(coreThread);
            ByteBufUtils.writeUTF8String(buf, safe(threadName));
            ByteBufUtils.writeUTF8String(buf, safe(statusKey));
            buf.writeBoolean(crafting);
            buf.writeInt(tick);
            buf.writeInt(totalTick);
            buf.writeInt(parallelism);
            buf.writeInt(maxParallelism);
        }

        public int getIndex() {
            return index;
        }

        public boolean isCoreThread() {
            return coreThread;
        }

        public String getThreadName() {
            return threadName;
        }

        public String getStatusKey() {
            return statusKey;
        }

        public boolean isCrafting() {
            return crafting;
        }

        public int getTick() {
            return tick;
        }

        public int getTotalTick() {
            return totalTick;
        }

        public int getParallelism() {
            return parallelism;
        }

        public int getMaxParallelism() {
            return maxParallelism;
        }
    }

    public static class Handler implements IMessageHandler<ControllerPanelDataMessage, IMessage> {
        @Override
        public IMessage onMessage(ControllerPanelDataMessage message, MessageContext ctx) {
            MMCEObserver.proxy.handleControllerPanelData(message);
            return null;
        }
    }
}
