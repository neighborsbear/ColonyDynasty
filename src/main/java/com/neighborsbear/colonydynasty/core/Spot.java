package com.neighborsbear.colonydynasty.core;

import net.minecraft.core.BlockPos;

/** 차원과 자리. 플레이어가 정한 집이나 사람이 서 있던 곳을 적는다. */
public record Spot(String dimension, BlockPos pos) {
}
