package com.kolodkingal.enhanced.world;

import com.kolodkingal.enhanced.compat.SignLines;
import com.kolodkingal.enhanced.platform.event.PlayerTickEvent;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 3.28.1: signs of the mod's structures that show their translation keys. A template's sign saved without its block
 * entity {@code id} (the X-Men school's lower lab) is not updated by the game's data fixer, and from 1.21.5 on a sign
 * line is a text component, no longer a JSON string: the old line {@code {"translate":"sign.enhanced..."}} was read
 * as that literal text. The template is fixed; this mends the signs already built in a world: every
 * {@link #EVERY} ticks the signs in the chunks around a player whose lines are such literal JSON get real text.
 */
@Subscriber
public final class SignRepair {
    public static final int EVERY = 40;
    /** Chunks around the player that are looked at. */
    public static final int RADIUS = 3;

    private static final Pattern TRANSLATE = Pattern.compile("^\\{\\s*\"translate\"\\s*:\\s*\"(enhanced\\.[^\"]+|sign\\.enhanced\\.[^\"]+)\"\\s*}$");
    private static final Pattern TEXT = Pattern.compile("^\\{\\s*\"text\"\\s*:\\s*\"([^\"\\\\]*)\"\\s*}$");

    private SignRepair() {
    }

    @Subscribe
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % EVERY == 0) {
            around(player.serverLevel(), player.blockPosition());
        }
    }

    /** Mends the broken signs in the loaded chunks around {@code pos}; how many it mended. */
    public static int around(ServerLevel level, BlockPos pos) {
        int cx = pos.getX() >> 4;
        int cz = pos.getZ() >> 4;
        int mended = 0;
        for (int x = cx - RADIUS; x <= cx + RADIUS; x++) {
            for (int z = cz - RADIUS; z <= cz + RADIUS; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                List<SignBlockEntity> signs = new ArrayList<>();
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof SignBlockEntity sign) {
                        signs.add(sign);
                    }
                }
                for (SignBlockEntity sign : signs) {
                    if (mend(level, sign)) {
                        mended++;
                    }
                }
            }
        }
        return mended;
    }

    /** Mends both sides of one sign; whether any line was broken. */
    public static boolean mend(ServerLevel level, SignBlockEntity sign) {
        boolean front = side(sign, true);
        boolean back = side(sign, false);
        if (front || back) {
            sign.setChanged();
            level.sendBlockUpdated(sign.getBlockPos(), sign.getBlockState(), sign.getBlockState(), 3);
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("Mended a sign that showed its translation's raw text at {}", sign.getBlockPos());
        }
        return front || back;
    }

    private static boolean side(SignBlockEntity sign, boolean front) {
        Component[] lines = SignLines.read(sign, front);
        boolean broken = false;
        for (Component line : lines) {
            String text = literal(line);
            if (text != null && TRANSLATE.matcher(text).matches()) {
                broken = true;
            }
        }
        if (!broken) {
            return false;
        }
        for (int i = 0; i < lines.length; i++) {
            String text = literal(lines[i]);
            Component good = text == null ? null : fixed(text);
            if (good != null) {
                lines[i] = good;
            }
        }
        SignLines.write(sign, front, lines);
        return true;
    }

    /** The text of a plain literal line, or null. */
    static String literal(Component line) {
        if (line.getSiblings().isEmpty() && line.getContents() instanceof PlainTextContents plain) {
            return plain.text().trim();
        }
        return null;
    }

    /** What a literal JSON line should have been, or null when it is ordinary text. */
    static Component fixed(String text) {
        if (text.equals("\"\"")) {
            return Component.empty();
        }
        Matcher m = TRANSLATE.matcher(text);
        if (m.matches()) {
            return Component.translatable(m.group(1));
        }
        m = TEXT.matcher(text);
        if (m.matches()) {
            return Component.literal(m.group(1));
        }
        return null;
    }
}
