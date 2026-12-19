package dev.nexus.util;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Immediate-mode world renderer. Lines are drawn as camera-facing quads so that
 * line thickness works on every GPU / GL translation layer (including Android).
 */
public final class Render3D {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final BufferAllocator FILL_ALLOC = new BufferAllocator(1 << 17);
    private static final BufferAllocator LINE_ALLOC = new BufferAllocator(1 << 18);

    private static BufferBuilder fills;
    private static BufferBuilder lines;
    private static Matrix4f matrix;
    private static MatrixStack stack;
    private static Camera camera;
    private static Vec3d cam = Vec3d.ZERO;
    private static float pxScale = 0.001f;
    private static boolean active;

    private Render3D() {
    }

    public static void begin(WorldRenderContext ctx) {
        stack = ctx.matrixStack();
        camera = ctx.camera();
        cam = camera.getPos();
        matrix = stack.peek().getPositionMatrix();
        fills = new BufferBuilder(FILL_ALLOC, VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        lines = new BufferBuilder(LINE_ALLOC, VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        double fov = mc.options.getFov().getValue();
        int h = Math.max(1, mc.getWindow().getFramebufferHeight());
        pxScale = (float) (2.0 * Math.tan(Math.toRadians(fov) / 2.0) / h);
        active = true;
    }

    public static void end() {
        if (!active) return;
        active = false;
        BuiltBuffer f = fills.endNullable();
        BuiltBuffer l = lines.endNullable();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        if (f != null) BufferRenderer.drawWithGlobalProgram(f);
        if (l != null) BufferRenderer.drawWithGlobalProgram(l);
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    public static Vec3d cam() {
        return cam;
    }

    /** A point just in front of the camera, used as the start of tracers. */
    public static Vec3d tracerStart() {
        Vec3d look = Vec3d.fromPolar(camera.getPitch(), camera.getYaw());
        return cam.add(look.multiply(0.5));
    }

    // ------------------------------------------------------------------ primitives

    private static void vertex(BufferBuilder b, double x, double y, double z, int argb) {
        b.vertex(matrix, (float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z))
                .color((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF);
    }

    private static void vertexRel(BufferBuilder b, double x, double y, double z, int argb) {
        b.vertex(matrix, (float) x, (float) y, (float) z)
                .color((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF);
    }

    public static void line(Vec3d a, Vec3d b, int argb, float widthPx) {
        line(a.x, a.y, a.z, b.x, b.y, b.z, argb, widthPx);
    }

    public static void line(double x1, double y1, double z1, double x2, double y2, double z2, int argb, float widthPx) {
        if (!active) return;
        double ax = x1 - cam.x, ay = y1 - cam.y, az = z1 - cam.z;
        double bx = x2 - cam.x, by = y2 - cam.y, bz = z2 - cam.z;
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double mx = (ax + bx) * 0.5, my = (ay + by) * 0.5, mz = (az + bz) * 0.5;
        double nx = dy * mz - dz * my;
        double ny = dz * mx - dx * mz;
        double nz = dx * my - dy * mx;
        double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1.0e-9) return;
        nx /= len;
        ny /= len;
        nz /= len;
        double da = Math.sqrt(ax * ax + ay * ay + az * az);
        double db = Math.sqrt(bx * bx + by * by + bz * bz);
        double hwA = Math.max(0.0015, da * pxScale * widthPx * 0.5);
        double hwB = Math.max(0.0015, db * pxScale * widthPx * 0.5);
        vertexRel(lines, ax + nx * hwA, ay + ny * hwA, az + nz * hwA, argb);
        vertexRel(lines, ax - nx * hwA, ay - ny * hwA, az - nz * hwA, argb);
        vertexRel(lines, bx - nx * hwB, by - ny * hwB, bz - nz * hwB, argb);
        vertexRel(lines, bx + nx * hwB, by + ny * hwB, bz + nz * hwB, argb);
    }

    private static void quad(double x1, double y1, double z1, double x2, double y2, double z2,
                             double x3, double y3, double z3, double x4, double y4, double z4, int argb) {
        vertex(fills, x1, y1, z1, argb);
        vertex(fills, x2, y2, z2, argb);
        vertex(fills, x3, y3, z3, argb);
        vertex(fills, x4, y4, z4, argb);
    }

    public static void fillBox(Box b, int argb) {
        if (!active) return;
        double x1 = b.minX, y1 = b.minY, z1 = b.minZ, x2 = b.maxX, y2 = b.maxY, z2 = b.maxZ;
        quad(x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, argb); // bottom
        quad(x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, argb); // top
        quad(x1, y1, z1, x1, y2, z1, x2, y2, z1, x2, y1, z1, argb); // north
        quad(x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, argb); // south
        quad(x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, argb); // west
        quad(x2, y1, z1, x2, y2, z1, x2, y2, z2, x2, y1, z2, argb); // east
    }

    public static void outlineBox(Box b, int argb, float w) {
        if (!active) return;
        double x1 = b.minX, y1 = b.minY, z1 = b.minZ, x2 = b.maxX, y2 = b.maxY, z2 = b.maxZ;
        line(x1, y1, z1, x2, y1, z1, argb, w);
        line(x2, y1, z1, x2, y1, z2, argb, w);
        line(x2, y1, z2, x1, y1, z2, argb, w);
        line(x1, y1, z2, x1, y1, z1, argb, w);
        line(x1, y2, z1, x2, y2, z1, argb, w);
        line(x2, y2, z1, x2, y2, z2, argb, w);
        line(x2, y2, z2, x1, y2, z2, argb, w);
        line(x1, y2, z2, x1, y2, z1, argb, w);
        line(x1, y1, z1, x1, y2, z1, argb, w);
        line(x2, y1, z1, x2, y2, z1, argb, w);
        line(x2, y1, z2, x2, y2, z2, argb, w);
        line(x1, y1, z2, x1, y2, z2, argb, w);
    }

    /** Draws a box using an ESP mode ("Outline", "Fill" or "Both"). */
    public static void espBox(Box b, int rgb, String mode, int fillAlpha, float width) {
        if (!mode.equals("Fill")) outlineBox(b, 0xFF000000 | rgb, width);
        if (!mode.equals("Outline")) fillBox(b, ((fillAlpha & 0xFF) << 24) | (rgb & 0xFFFFFF));
    }

    public static void circle(double cx, double cy, double cz, double r, int segments, int axis, int argb, float w) {
        double px = 0, py = 0, pz = 0;
        for (int i = 0; i <= segments; i++) {
            double a = Math.PI * 2.0 * i / segments;
            double c = Math.cos(a) * r, s = Math.sin(a) * r;
            double x = cx, y = cy, z = cz;
            if (axis == 0) { x += c; z += s; }        // horizontal ring
            else if (axis == 1) { x += c; y += s; }   // vertical ring (XY plane)
            else { z += c; y += s; }                  // vertical ring (ZY plane)
            if (i > 0) line(px, py, pz, x, y, z, argb, w);
            px = x;
            py = y;
            pz = z;
        }
    }

    // ------------------------------------------------------------------ text

    /** Draws a billboarded text label in the world. Constant on-screen size beyond a few blocks. */
    public static void label(Vec3d pos, String text, int rgb, float minScale) {
        if (!active) return;
        TextRenderer tr = mc.textRenderer;
        double dx = pos.x - cam.x, dy = pos.y - cam.y, dz = pos.z - cam.z;
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        float s = (float) Math.max(minScale, dist * 0.0022);
        stack.push();
        stack.translate(dx, dy, dz);
        stack.multiply(camera.getRotation());
        stack.scale(-s, -s, s);
        Matrix4f m = stack.peek().getPositionMatrix();
        float w = tr.getWidth(text);
        VertexConsumerProvider.Immediate imm = mc.getBufferBuilders().getEntityVertexConsumers();
        tr.draw(text, -w / 2f, 0f, 0xFF000000 | rgb, false, m, imm,
                TextRenderer.TextLayerType.SEE_THROUGH, 0x80000000, 0xF000F0);
        imm.draw();
        stack.pop();
    }
}
