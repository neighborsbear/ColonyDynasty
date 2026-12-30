package com.neighborsbear.colonydynasty.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

/** 올가미 덫 자리에 놓은 사람의 id를 기억한다. 그 사람의 편은 덫에 걸리지 않는다. */
public final class SnareBlockEntity extends BlockEntity {
    private UUID owner;

    public SnareBlockEntity(BlockPos pos, BlockState state) {
        super(ModItems.snareEntity(), pos, state);
    }

    public UUID owner() {
        return owner;
    }

    public void setOwner(UUID owner) {
        this.owner = owner;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
    }
}
