package restudio.reframe;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.lwjgl.system.MemoryUtil.memAlloc;
import static org.lwjgl.system.MemoryUtil.memFree;
import static restudio.reframe.FramePaint.BOTTOM_HEIGHT;
import static restudio.reframe.FramePaint.SIDE_WIDTH;
import static restudio.reframe.FramePaint.TITLE_HEIGHT;

final class FramePixels implements AutoCloseable {
    interface Upload {
        void write(ByteBuffer data, int x, int y, int width, int height);
    }

    private ByteBuffer pixels;

    void upload(BufferedImage image, Upload upload) {
        int width = image.getWidth();
        int height = image.getHeight();
        int bottom = height - BOTTOM_HEIGHT;
        int sideHeight = bottom - TITLE_HEIGHT;
        int bytes = Integer.BYTES * Math.max(width * TITLE_HEIGHT, sideHeight * SIDE_WIDTH);
        if (pixels == null || pixels.capacity() < bytes) {
            ByteBuffer next = memAlloc(bytes).order(ByteOrder.BIG_ENDIAN);
            memFree(pixels);
            pixels = next;
        }

        int[] argb = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        uploadStrip(upload, argb, width, height, 0, 0, width, TITLE_HEIGHT);
        uploadStrip(upload, argb, width, height, 0, bottom, width, BOTTOM_HEIGHT);
        uploadStrip(upload, argb, width, height, 0, TITLE_HEIGHT, SIDE_WIDTH, sideHeight);
        uploadStrip(upload, argb, width, height, width - SIDE_WIDTH, TITLE_HEIGHT, SIDE_WIDTH, sideHeight);
    }

    private void uploadStrip(Upload upload, int[] argb, int stride, int imageHeight, int x, int y, int width, int height) {
        pixels.clear();
        for (int row = y + height - 1; row >= y; row--) {
            int start = row * stride + x;
            for (int pixel = start; pixel < start + width; pixel++) {
                pixels.putInt(Integer.rotateLeft(argb[pixel], Byte.SIZE));
            }
        }
        pixels.flip();
        upload.write(pixels, x, imageHeight - y - height, width, height);
    }

    @Override
    public void close() {
        memFree(pixels);
        pixels = null;
    }
}
