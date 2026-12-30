package com.bedclub.module.modules.visual;

import com.bedclub.module.Category;
import com.bedclub.module.Module;
import com.bedclub.module.setting.BoolSetting;
import com.bedclub.module.setting.NumberSetting;
import com.bedclub.util.Theme;
import com.bedclub.util.WorldRender;
import net.minecraft.block.BlockBed;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * BedESP ported to BedClub from CrossSine's visual/BedESP.kt (GNU GPL v3.0).
 * Finds bed foot blocks through loaded tile entities and draws a white glass
 * box around every bed within range.
 */
public class BedESP extends Module {
    private final NumberSetting range = add(new NumberSetting("Range", 48.0D, 8.0D, 128.0D, 8.0D));
    private final NumberSetting outlineWidth = add(new NumberSetting("Outline Width", 2.0D, 0.5D, 5.0D, 0.5D, "", 1));
    private final BoolSetting fill = add(new BoolSetting("Fill", true));

    private static final class BedBox {
        double minX;
        double minY;
        double minZ;
        double maxX;
        double maxY;
        double maxZ;
    }

    private final List<BedBox> beds = new ArrayList<BedBox>();
    private long lastScan;

    public BedESP() {
        super("BedESP", "Highlights beds around you (ported from CrossSine BedESP).", Category.RENDER);
    }

    @Override
    protected void onDisable() {
        beds.clear();
    }

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        if (!isEnabled() || mc.theWorld == null || mc.thePlayer == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastScan >= 500L) {
            lastScan = now;
            scan();
        }
        if (beds.isEmpty()) {
            return;
        }
        float width = (float) outlineWidth.getValue();
        int fillColor = Theme.alpha(0xFFFFFF, 36);
        int outlineColor = 0xE6FFFFFF;
        WorldRender.begin(true, true);
        try {
            for (BedBox bed : beds) {
                if (fill.getValue()) {
                    WorldRender.solidBox(bed.minX, bed.minY, bed.minZ,
                            bed.maxX, bed.maxY, bed.maxZ, fillColor);
                }
                WorldRender.box(bed.minX, bed.minY, bed.minZ,
                        bed.maxX, bed.maxY, bed.maxZ, outlineColor, width);
            }
        } finally {
            WorldRender.end();
        }
    }

    private void scan() {
        beds.clear();
        double rangeSq = range.getValue() * range.getValue();
        for (Object object : mc.theWorld.loadedTileEntityList) {
            if (!(object instanceof TileEntity)) {
                continue;
            }
            TileEntity tile = (TileEntity) object;
            BlockPos pos = tile.getPos();
            if (pos == null) {
                continue;
            }
            double dx = pos.getX() + 0.5D - mc.thePlayer.posX;
            double dy = pos.getY() + 0.5D - mc.thePlayer.posY;
            double dz = pos.getZ() + 0.5D - mc.thePlayer.posZ;
            if (dx * dx + dy * dy + dz * dz > rangeSq) {
                continue;
            }
            IBlockState state = mc.theWorld.getBlockState(pos);
            if (!(state.getBlock() instanceof BlockBed)) {
                continue;
            }
            if (state.getValue(BlockBed.PART) != BlockBed.EnumPartType.FOOT) {
                continue;
            }
            EnumFacing facing = (EnumFacing) state.getValue(BlockBed.FACING);
            BlockPos head = pos.add(facing.getFrontOffsetX(), facing.getFrontOffsetY(),
                    facing.getFrontOffsetZ());
            BedBox box = new BedBox();
            box.minX = Math.min(pos.getX(), head.getX());
            box.minY = Math.min(pos.getY(), head.getY());
            box.minZ = Math.min(pos.getZ(), head.getZ());
            box.maxX = Math.max(pos.getX(), head.getX()) + 1.0D;
            box.maxY = Math.max(pos.getY(), head.getY()) + 0.5625D;
            box.maxZ = Math.max(pos.getZ(), head.getZ()) + 1.0D;
            beds.add(box);
        }
    }
}
