package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.core.Engine;
import com.neighborsbear.colonydynasty.world.SiegeEngine;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;

/** 공성 무기의 모양. 상자 목록과 그림은 tools/siege_textures.py가 만든다. 앞은 +z다. */
final class SiegeModel {
    /** 투석기의 팔이 누운 각도와 멈춤대에 닿는 각도. 모델의 x축 회전이라 뒤로 눕는 쪽이 +다. */
    private static final float ARM_REST = (float) Math.toRadians(78);
    private static final float ARM_THROWN = (float) Math.toRadians(-8);

    private final Engine kind;
    final ModelPart root;

    SiegeModel(Engine kind) {
        this.kind = kind;
        this.root = layer(kind).bakeRoot();
        if (kind == Engine.CATAPULT) {
            // 팔은 세워 만든 것을 눕힌다. 돌은 팔에 얹혀 같이 움직인다
            root.getChild("stone").copyFrom(root.getChild("arm"));
        }
    }

    /** 이 순간의 모습. since는 마지막 동작에서 지난 틱이다. */
    void pose(SiegeEngine engine, float partialTicks, float since) {
        if (kind == Engine.LADDER) {
            return;
        }
        root.getChild("ours").visible = !engine.isRed();
        root.getChild("foes").visible = engine.isRed();
        float roll = (engine.rolledOld + (engine.rolled - engine.rolledOld) * partialTicks) * 16 / (kind == Engine.TOWER ? 7 : 6);
        for (int i = 0; i < 4; i++) {
            root.getChild("wheel" + i).xRot = -roll;
        }
        switch (kind) {
            case RAM -> root.getChild("log").z = swing(since);
            case CATAPULT -> {
                ModelPart arm = root.getChild("arm");
                ModelPart stone = root.getChild("stone");
                arm.xRot = arm(since);
                stone.xRot = arm.xRot;
                // 던진 돌은 날아갔다. 팔이 다시 누우면 새 돌을 얹는다
                stone.visible = engine.state() == SiegeEngine.READY && (since < 2 || since > 60);
            }
            case TOWER -> root.getChild("bridge").xRot = engine.state() == SiegeEngine.READY ? (float) Math.toRadians(-90) : 0;
            default -> {
            }
        }
    }

    /** 통나무의 앞뒤 자리: 닿은 순간에서 시작해 뒤로 물러났다가 멈춘다. */
    private static float swing(float since) {
        if (since < 0 || since > 34) {
            return 0;
        }
        return since < 4 ? 8 - since * 2 : (float) (Math.sin((since - 4) / 30 * Math.PI * 2) * -6 * (1 - (since - 4) / 30));
    }

    /** 팔의 각도: 세 틱에 튕겨 오르고, 잠깐 멈췄다가 천천히 눕는다. */
    private static float arm(float since) {
        if (since < 0 || since >= 60) {
            return ARM_REST;
        }
        float up = since < 3 ? since / 3 : since < 15 ? 1 : 1 - (since - 15) / 45;
        return ARM_REST + (ARM_THROWN - ARM_REST) * up;
    }

    private record Part(String name, int x, int y, int z, int xRot, int zRot, int[][] boxes) {
    }

    private static Part part(String name, int x, int y, int z, int xRot, int zRot, int[][] boxes) {
        return new Part(name, x, y, z, xRot, zRot, boxes);
    }

    private static LayerDefinition layer(int width, int height, Part... parts) {
        MeshDefinition mesh = new MeshDefinition();
        for (Part part : parts) {
            CubeListBuilder cubes = CubeListBuilder.create();
            for (int[] b : part.boxes) {
                cubes.texOffs(b[0], b[1]).addBox(b[2], b[3], b[4], b[5], b[6], b[7]);
            }
            mesh.getRoot().addOrReplaceChild(part.name, cubes, PartPose.offsetAndRotation(part.x, part.y, part.z,
                    (float) Math.toRadians(part.xRot), 0, (float) Math.toRadians(part.zRot)));
        }
        return LayerDefinition.create(mesh, width, height);
    }

    /** 부품의 이름, 축의 자리, 기울기, 상자(그림의 u와 v, x, y, z, 폭, 높이, 깊이). */
    private static LayerDefinition layer(Engine kind) {
        return switch (kind) {
            // 상자 목록 시작
            case RAM -> layer(256, 128,
                    part("wheel0", 0, -6, -10, 0, 0, new int[][]{{114, 39, 13, -6, -3, 2, 12, 6}, {180, 39, 13, -4, 3, 2, 8, 3}, {170, 39, 13, -4, -6, 2, 8, 3}, {210, 39, 15, -2, -2, 1, 4, 4}}),
                    part("wheel1", 0, -6, 10, 0, 0, new int[][]{{114, 39, 13, -6, -3, 2, 12, 6}, {180, 39, 13, -4, 3, 2, 8, 3}, {170, 39, 13, -4, -6, 2, 8, 3}, {210, 39, 15, -2, -2, 1, 4, 4}}),
                    part("wheel2", 0, -6, -10, 0, 0, new int[][]{{114, 39, -15, -6, -3, 2, 12, 6}, {180, 39, -15, -4, 3, 2, 8, 3}, {170, 39, -15, -4, -6, 2, 8, 3}, {210, 39, -16, -2, -2, 1, 4, 4}}),
                    part("wheel3", 0, -6, 10, 0, 0, new int[][]{{114, 39, -15, -6, -3, 2, 12, 6}, {180, 39, -15, -4, 3, 2, 8, 3}, {170, 39, -15, -4, -6, 2, 8, 3}, {210, 39, -16, -2, -2, 1, 4, 4}}),
                    part("body", 0, 0, 0, 0, 0, new int[][]{{0, 39, -13, -8, -16, 3, 3, 32}, {0, 39, 10, -8, -16, 3, 3, 32}, {0, 74, -10, -8, -15, 20, 3, 3}, {0, 74, -10, -8, 12, 20, 3, 3}, {130, 39, -12, -21, -13, 3, 13, 3}, {130, 39, 9, -21, -13, 3, 13, 3}, {130, 39, -12, -21, 10, 3, 13, 3}, {130, 39, 9, -21, 10, 3, 13, 3}, {0, 39, -12, -24, -16, 3, 3, 32}, {0, 39, 9, -24, -16, 3, 3, 32}, {46, 74, -9, -23, -13, 18, 2, 3}, {46, 74, -9, -23, 10, 18, 2, 3}, {0, 0, -1, -32, -18, 2, 3, 36}}),
                    part("roof_right", 0, -31, 0, 0, -34, new int[][]{{76, 0, -18, -1, -17, 18, 2, 34}}),
                    part("roof_left", 0, -31, 0, 0, 34, new int[][]{{76, 0, 0, -1, -17, 18, 2, 34}}),
                    part("log", 0, -14, 0, 0, 0, new int[][]{{180, 0, -3, -3, -17, 6, 6, 30}, {142, 39, -4, -4, 13, 8, 8, 6}, {220, 39, -2, -2, 19, 4, 4, 3}, {190, 39, -4, -4, -9, 8, 8, 2}, {190, 39, -4, -4, 5, 8, 8, 2}, {234, 39, -4, -8, -9, 1, 4, 2}, {234, 39, 3, -8, -9, 1, 4, 2}, {234, 39, -4, -8, 5, 1, 4, 2}, {234, 39, 3, -8, 5, 1, 4, 2}}),
                    part("pole", 0, -31, -14, 0, 0, new int[][]{{252, 0, 0, -20, -1, 1, 20, 1}}),
                    part("ours", 0, -31, -14, 0, 0, new int[][]{{92, 39, 0, -19, -11, 1, 10, 10}}),
                    part("foes", 0, -31, -14, 0, 0, new int[][]{{70, 39, 0, -19, -11, 1, 10, 10}}));
            case CATAPULT -> layer(256, 128,
                    part("wheel0", 0, -6, -11, 0, 0, new int[][]{{154, 0, 13, -6, -3, 2, 12, 6}, {10, 39, 13, -4, 3, 2, 8, 3}, {0, 39, 13, -4, -6, 2, 8, 3}, {62, 39, 15, -2, -2, 1, 4, 4}}),
                    part("wheel1", 0, -6, 11, 0, 0, new int[][]{{154, 0, 13, -6, -3, 2, 12, 6}, {10, 39, 13, -4, 3, 2, 8, 3}, {0, 39, 13, -4, -6, 2, 8, 3}, {62, 39, 15, -2, -2, 1, 4, 4}}),
                    part("wheel2", 0, -6, -11, 0, 0, new int[][]{{154, 0, -15, -6, -3, 2, 12, 6}, {10, 39, -15, -4, 3, 2, 8, 3}, {0, 39, -15, -4, -6, 2, 8, 3}, {62, 39, -16, -2, -2, 1, 4, 4}}),
                    part("wheel3", 0, -6, 11, 0, 0, new int[][]{{154, 0, -15, -6, -3, 2, 12, 6}, {10, 39, -15, -4, 3, 2, 8, 3}, {0, 39, -15, -4, -6, 2, 8, 3}, {62, 39, -16, -2, -2, 1, 4, 4}}),
                    part("body", 0, 0, 0, 0, 0, new int[][]{{0, 0, -13, -8, -18, 3, 3, 36}, {0, 0, 10, -8, -18, 3, 3, 36}, {152, 39, -10, -8, -17, 20, 3, 3}, {152, 39, -10, -8, 13, 20, 3, 3}, {170, 0, -10, -8, -14, 20, 2, 10}, {86, 0, -12, -27, 5, 3, 19, 3}, {86, 0, 9, -27, 5, 3, 19, 3}, {72, 39, -9, -27, 5, 18, 4, 3}, {114, 39, -5, -28, 4, 10, 6, 1}, {198, 39, -10, -12, 1, 20, 3, 3}, {48, 39, -12, -13, 0, 2, 5, 5}, {48, 39, 10, -13, 0, 2, 5, 5}}),
                    part("brace_right", -11, -8, 17, 28, 0, new int[][]{{98, 0, -1, -19, -1, 2, 19, 2}}),
                    part("brace_left", 11, -8, 17, 28, 0, new int[][]{{98, 0, -1, -19, -1, 2, 19, 2}}),
                    part("arm", 0, -11, 2, 0, 0, new int[][]{{78, 0, -1, -19, -1, 2, 22, 2}, {136, 39, -2, -3, -2, 4, 3, 4}, {28, 39, -4, -26, -1, 8, 8, 2}, {20, 39, 3, -26, 1, 1, 8, 3}, {20, 39, -4, -26, 1, 1, 8, 3}, {0, 50, -3, -19, 1, 6, 1, 3}, {0, 50, -3, -26, 1, 6, 1, 3}}),
                    part("stone", 0, -11, 2, 0, 0, new int[][]{{230, 0, -3, -25, 1, 6, 6, 5}}),
                    part("pole", -11, -27, 7, 0, 0, new int[][]{{106, 0, 0, -20, -1, 1, 20, 1}}),
                    part("ours", -11, -27, 7, 0, 0, new int[][]{{132, 0, 0, -19, -11, 1, 10, 10}}),
                    part("foes", -11, -27, 7, 0, 0, new int[][]{{110, 0, 0, -19, -11, 1, 10, 10}}));
            case TOWER -> layer(256, 256,
                    part("wheel0", 0, -7, -14, 0, 0, new int[][]{{216, 138, 19, -7, -3, 2, 14, 6}, {244, 138, 19, -5, 3, 2, 10, 4}, {232, 138, 19, -5, -7, 2, 10, 4}, {64, 172, 21, -2, -2, 1, 4, 4}}),
                    part("wheel1", 0, -7, 14, 0, 0, new int[][]{{216, 138, 19, -7, -3, 2, 14, 6}, {244, 138, 19, -5, 3, 2, 10, 4}, {232, 138, 19, -5, -7, 2, 10, 4}, {64, 172, 21, -2, -2, 1, 4, 4}}),
                    part("wheel2", 0, -7, -14, 0, 0, new int[][]{{216, 138, -21, -7, -3, 2, 14, 6}, {244, 138, -21, -5, 3, 2, 10, 4}, {232, 138, -21, -5, -7, 2, 10, 4}, {64, 172, -22, -2, -2, 1, 4, 4}}),
                    part("wheel3", 0, -7, 14, 0, 0, new int[][]{{216, 138, -21, -7, -3, 2, 14, 6}, {244, 138, -21, -5, 3, 2, 10, 4}, {232, 138, -21, -5, -7, 2, 10, 4}, {64, 172, -22, -2, -2, 1, 4, 4}}),
                    part("body", 0, 0, 0, 0, 0, new int[][]{{166, 0, -19, -9, -19, 3, 4, 38}, {166, 0, 16, -9, -19, 3, 4, 38}, {74, 172, -16, -9, 16, 32, 4, 3}, {144, 172, -16, -8, -16, 32, 3, 3}, {8, 0, -19, -93, -19, 3, 84, 3}, {8, 0, 16, -93, -19, 3, 84, 3}, {8, 0, -19, -93, 16, 3, 84, 3}, {8, 0, 16, -93, 16, 3, 84, 3}, {0, 138, -16, -11, -16, 32, 2, 32}, {0, 138, -16, -39, -16, 32, 2, 32}, {0, 138, -16, -67, -16, 32, 2, 32}, {0, 97, -19, -96, -19, 38, 3, 38}, {128, 138, -16, -37, 17, 32, 28, 1}, {128, 138, -16, -65, 17, 32, 28, 1}, {128, 138, -16, -93, 17, 32, 28, 1}, {20, 0, -18, -37, -16, 1, 28, 32}, {20, 0, 17, -37, -16, 1, 28, 32}, {20, 0, -18, -65, -16, 1, 28, 32}, {20, 0, 17, -65, -16, 1, 28, 32}, {20, 0, -18, -93, -16, 1, 28, 32}, {20, 0, 17, -93, -16, 1, 28, 32}, {152, 97, -20, -37, -18, 2, 3, 36}, {152, 97, 18, -37, -18, 2, 3, 36}, {152, 97, -20, -65, -18, 2, 3, 36}, {152, 97, 18, -65, -18, 2, 3, 36}, {0, 196, -18, -37, 18, 36, 3, 2}, {0, 196, -18, -65, 18, 36, 3, 2}, {86, 0, -19, -108, -19, 2, 12, 38}, {86, 0, 17, -108, -19, 2, 12, 38}, {0, 0, -8, -98, -21, 2, 95, 2}, {0, 0, 6, -98, -21, 2, 95, 2}, {214, 172, -6, -7, -21, 12, 1, 1}, {214, 172, -6, -13, -21, 12, 1, 1}, {214, 172, -6, -19, -21, 12, 1, 1}, {214, 172, -6, -25, -21, 12, 1, 1}, {214, 172, -6, -31, -21, 12, 1, 1}, {214, 172, -6, -37, -21, 12, 1, 1}, {214, 172, -6, -43, -21, 12, 1, 1}, {214, 172, -6, -49, -21, 12, 1, 1}, {214, 172, -6, -55, -21, 12, 1, 1}, {214, 172, -6, -61, -21, 12, 1, 1}, {214, 172, -6, -67, -21, 12, 1, 1}, {214, 172, -6, -73, -21, 12, 1, 1}, {214, 172, -6, -79, -21, 12, 1, 1}, {214, 172, -6, -85, -21, 12, 1, 1}, {214, 172, -6, -91, -21, 12, 1, 1}, {214, 172, -6, -97, -21, 12, 1, 1}}),
                    part("bridge", 0, -96, 18, 0, 0, new int[][]{{0, 172, -15, -22, 0, 30, 22, 2}, {76, 196, -15, -21, 2, 30, 2, 1}}),
                    part("pole", -18, -108, -17, 0, 0, new int[][]{{248, 0, 0, -20, -1, 1, 20, 1}}),
                    part("ours", -18, -108, -17, 0, 0, new int[][]{{194, 138, 0, -19, -11, 1, 10, 10}}),
                    part("foes", -18, -108, -17, 0, 0, new int[][]{{228, 97, 0, -19, -11, 1, 10, 10}}));
            case LADDER -> layer(128, 128,
                    part("body", 0, 0, -4, -6, 0, new int[][]{{0, 0, -8, -84, -1, 2, 84, 2}, {0, 0, 6, -84, -1, 2, 84, 2}, {36, 0, -6, -6, 0, 12, 1, 1}, {36, 0, -6, -12, 0, 12, 1, 1}, {36, 0, -6, -18, 0, 12, 1, 1}, {36, 0, -6, -24, 0, 12, 1, 1}, {36, 0, -6, -30, 0, 12, 1, 1}, {36, 0, -6, -36, 0, 12, 1, 1}, {36, 0, -6, -42, 0, 12, 1, 1}, {36, 0, -6, -48, 0, 12, 1, 1}, {36, 0, -6, -54, 0, 12, 1, 1}, {36, 0, -6, -60, 0, 12, 1, 1}, {36, 0, -6, -66, 0, 12, 1, 1}, {36, 0, -6, -72, 0, 12, 1, 1}, {36, 0, -6, -78, 0, 12, 1, 1}, {8, 0, -9, -3, -2, 4, 3, 4}, {8, 0, 5, -3, -2, 4, 3, 4}, {24, 0, -8, -84, 1, 2, 2, 4}, {24, 0, 6, -84, 1, 2, 2, 4}}));
            // 상자 목록 끝
        };
    }
}
