package com.kolodkingal.enhanced.compat;
//#norenames

import com.mojang.blaze3d.systems.RenderSystem;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * 1.21.11 and 26.3: the arrays {@link SubmitBuffers} records vertices in, used again and again (3.47.1). A hall of
 * holograms records tens of megabytes of vertices a frame; thrown away each time, they kept the garbage collector busy all
 * the time. What was submitted is drawn later in its frame, so its arrays are used again only two frames later.
 * Of the render thread alone: on any other, arrays are made and thrown away.
 */
final class VertexPool {
    /** The fewest vertices an array holds; the others hold twice, four times... as many. */
    static final int LEAST = 64;
    /** The most vertices kept for later (48 bytes each). */
    private static final int KEPT = 1 << 20;

    /** Arrays for {@code f.length / SubmitBuffers.Recorder.FLOATS} vertices. */
    record Block(float[] f, int[] i) {
        int vertices() {
            return i.length / SubmitBuffers.Recorder.INTS;
        }
    }

    private static final List<ArrayDeque<Block>> FREE = new ArrayList<>();
    private static List<SubmitBuffers.Recorder> thisFrame = new ArrayList<>();
    private static List<SubmitBuffers.Recorder> lastFrame = new ArrayList<>();
    private static int free;

    static {
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> frame());
    }

    /** Arrays for at least {@code vertices} (what is in them is of no meaning). */
    static Block take(int vertices) {
        int kind = kind(vertices);
        if (RenderSystem.isOnRenderThread() && kind < FREE.size()) {
            Block block = FREE.get(kind).pollLast();
            if (block != null) {
                free -= block.vertices();
                return block;
            }
        }
        int size = LEAST << kind;
        return new Block(new float[size * SubmitBuffers.Recorder.FLOATS], new int[size * SubmitBuffers.Recorder.INTS]);
    }

    /** Nobody reads these arrays any more. */
    static void give(Block block) {
        if (!RenderSystem.isOnRenderThread() || free + block.vertices() > KEPT) {
            return;
        }
        int kind = kind(block.vertices());
        while (FREE.size() <= kind) {
            FREE.add(new ArrayDeque<>());
        }
        FREE.get(kind).addLast(block);
        free += block.vertices();
    }

    /** This recorder's vertices were submitted: they are drawn in this frame. */
    static void submitted(SubmitBuffers.Recorder recorder) {
        if (RenderSystem.isOnRenderThread()) {
            thisFrame.add(recorder);
        }
    }

    private static void frame() {
        for (SubmitBuffers.Recorder recorder : lastFrame) {
            recorder.release();
        }
        lastFrame.clear();
        List<SubmitBuffers.Recorder> drawn = thisFrame;
        thisFrame = lastFrame;
        lastFrame = drawn;
    }

    private static int kind(int vertices) {
        return vertices <= LEAST ? 0 : 32 - Integer.numberOfLeadingZeros((vertices - 1) / LEAST);
    }

    private VertexPool() {
    }
}
