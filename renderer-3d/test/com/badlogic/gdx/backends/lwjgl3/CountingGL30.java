package com.badlogic.gdx.backends.lwjgl3;

import java.nio.Buffer;

/**
 * Counts what is to be drawn without drawing it, so what remains is the time a frame takes to prepare.
 * In this package as the class it extends is only visible here.
 */
public class CountingGL30 extends Lwjgl3GL30 {
    public int draws;
    public long triangles;
    public long bytes;

    /** If set: how often each place in the code draws, and why a batch was sent off there. Slow. */
    public java.util.Map<String, Integer> places;

    private void count(int indices, int instances) {
        draws++;
        if (places != null) places.merge(getPlace(), 1, Integer::sum);
        triangles += (long) indices / 3 * instances;
    }

    private static String getPlace() {
        StringBuilder place = new StringBuilder();
        String reason = null;
        int found = 0;
        for (StackTraceElement frame : new Throwable().getStackTrace()) {
            String type = frame.getClassName().substring(frame.getClassName().lastIndexOf('.') + 1);
            if (type.contains("SpriteBatch")) reason = frame.getMethodName();
            else if (frame.getClassName().startsWith("com.unciv") && !type.contains("CountingGL30")) {
                place.append(found == 0 ? "" : " < ").append(type).append('.').append(frame.getMethodName()).append(':').append(frame.getLineNumber());
                if (++found == 3) break;
            }
        }
        return (reason == null ? "" : reason + " in ") + place;
    }

    @Override public void glDrawArrays(int mode, int first, int count) { count(count, 1); }
    @Override public void glDrawElements(int mode, int count, int type, Buffer indices) { count(count, 1); }
    @Override public void glDrawElements(int mode, int count, int type, int indices) { count(count, 1); }
    @Override public void glDrawRangeElements(int mode, int start, int end, int count, int type, Buffer indices) { count(count, 1); }
    @Override public void glDrawRangeElements(int mode, int start, int end, int count, int type, int offset) { count(count, 1); }
    @Override public void glDrawArraysInstanced(int mode, int first, int count, int instances) { count(count, instances); }
    @Override public void glDrawElementsInstanced(int mode, int count, int type, int offset, int instances) { count(count, instances); }
    @Override public void glClear(int mask) { }
    @Override public void glBlitFramebuffer(int x0, int y0, int x1, int y1, int toX0, int toY0, int toX1, int toY1, int mask, int filter) { }
    @Override public void glBufferData(int target, int size, Buffer data, int usage) { bytes += size; super.glBufferData(target, size, data, usage); }
    @Override public void glBufferSubData(int target, int offset, int size, Buffer data) { bytes += size; super.glBufferSubData(target, offset, size, data); }
}
