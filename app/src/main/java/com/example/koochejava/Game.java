package com.example.koochejava;

import android.opengl.GLSurfaceView;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** همان منطق نسخه‌ی HTML؛ واحد اندازه‌ها dp است (معادل پیکسل CSS) */
class Game implements GLSurfaceView.Renderer {
    interface Listener {
        void hud(int coins, int score);
        void over(int score, int coins);
    }

    static final int[] SKY_TOP = {0x232042, 0x7c4a2d, 0x0d1b12, 0x274a63, 0x050414};
    static final int[] SKY_LOW = {0x3a2359, 0xe08a3e, 0x1f3a24, 0x6fb8d1, 0x1c1440};
    static final int[] GROUND = {0x352a4a, 0xc99a5b, 0x22301f, 0xdff1f6, 0x3b3752};
    static final int[] LINE = {0x5a4a78, 0x8a6a3a, 0x3a5233, 0xa9d3de, 0x59547a};
    // skin, hair, shirt, pants, shoe
    static final int[][] PAL = {
            {0xe8b48a, 0x3b2a1f, 0x3d6bd8, 0x2b2f45, 0x1b1b1b}, {0xf0c39c, 0x7a2e6b, 0xc23fa0, 0x3a2350, 0x241428},
            {0xd99f72, 0x1c1c1c, 0xb83232, 0x232323, 0x111111}, {0xe8b48a, 0x555555, 0x2f7d4f, 0x1c2b20, 0x20140c},
            {0xc98f63, 0x111111, 0x161616, 0x0d0d0d, 0x000000}, {0xf0c39c, 0x8a8a8a, 0xeef1f4, 0x425063, 0x26303d}};

    private static class Thing {
        float x, x0, y, w, h, spin, life;
        int type;
    }

    private final Listener listener;
    private final float density;
    volatile boolean running, jumpRequest;
    volatile int chr, loc;
    private float W = 400, H = 800, ground, pw, px, py, vy, phase, sqx = 1, sqy = 1;
    private float score, speed, runTime, spawn, coinSpawn, apex, scroll;
    private int coinCount;
    private boolean onGround = true;
    private final ArrayList<Thing> obstacles = new ArrayList<>(), coins = new ArrayList<>(), pops = new ArrayList<>();
    private FloatBuffer sphere, cyl, cone, box;
    private GL10 gl;
    private int viewW, viewH;

    Game(Listener listener, float density) {
        this.listener = listener;
        this.density = density;
    }

    synchronized void reset() {
        obstacles.clear();
        coins.clear();
        pops.clear();
        ground = H - Math.max(110, H * 0.30f);
        pw = Math.max(46, Math.min(72, W * 0.07f));
        px = W * 0.16f;
        py = ground;
        vy = score = runTime = scroll = 0;
        coinCount = 0;
        sqx = sqy = 1;
        onGround = true;
        speed = W * 0.32f;
        spawn = 0.9f;
        coinSpawn = 1.6f;
        apex = H * H * 1.02f * 1.02f / (2 * H * 2.6f);
        jumpRequest = false;
        listener.hud(0, 0);
    }

    private static float rnd() {
        return (float) Math.random();
    }

    private static boolean overlap(float ax, float ay, float aw, float ah, float bx, float by, float bw, float bh) {
        return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by;
    }

    private void update(float dt) {
        if (jumpRequest && onGround) {
            vy = -H * 1.02f;
            // مقدار دقیق پرش از دشواری همین لحظه محاسبه می‌شود
            float air = airTime();
            vy = -(4 * Math.max(150, H * 0.20f)) / air;
            onGround = false;
            sqx = sqy = 1;
        }
        jumpRequest = false;
        runTime += dt;
        speed = W * 0.32f + runTime * W * 0.0035f;
        scroll += speed * dt;
        score += dt * 10 + speed * dt * 0.01f;
        float air = airTime(), reach = reach();
        apex = Math.max(150, H * 0.20f);
        float gravity = 8 * apex / (air * air);
        vy += gravity * dt;
        py += vy * dt;
        if (py >= ground) {
            py = ground;
            if (!onGround) {
                sqx = 1.28f;
                sqy = 0.78f;
            }
            vy = 0;
            onGround = true;
        }
        sqx += (1 - sqx) * Math.min(1, dt * 10);
        sqy += (1 - sqy) * Math.min(1, dt * 10);
        if (onGround) phase += dt * 12;

        float base = Math.max(38, Math.min(64, W * 0.06f)), minGapCoin = Math.max(70, W * 0.09f);
        spawn -= dt;
        if (spawn <= 0) {
            Thing o = new Thing();
            o.type = loc * 3 + (int) (rnd() * 3);
            o.w = base * (0.85f + rnd() * 0.4f);
            o.h = o.w * (0.9f + rnd() * 0.35f);
            o.x = W + o.w * 0.6f;
            for (Thing c : coins) {
                float gap = o.w * 0.5f + c.w * 0.5f + minGapCoin * 0.4f;
                if (Math.abs(c.x - o.x) < gap) o.x = c.x + gap;
            }
            o.x0 = o.x;
            obstacles.add(o);
            float minGap = reach + base * 1.05f * 1.3f + pw * 0.5f;
            float initGap = Math.max(minGap * 1.6f, W * 0.75f), k = Math.min(1, runTime / 110);
            float gapPx = initGap * (1 - k) + minGap * k;
            spawn = Math.min(2.4f, Math.max(0.32f, gapPx / speed * (0.82f + rnd() * 0.32f)));
        }
        coinSpawn -= dt;
        if (coinSpawn <= 0) {
            Thing c = new Thing();
            c.w = Math.max(24, Math.min(36, W * 0.038f));
            float maxReach = Math.max(20, apex - pw * 0.6f);
            c.y = rnd() < 0.55f ? ground - c.w * 0.5f - (maxReach * 0.35f + rnd() * maxReach * 0.45f)
                    : ground - c.w * 0.5f - rnd() * 18;
            c.x = W + c.w * 0.6f;
            for (Thing o : obstacles) {
                float gap = c.w * 0.5f + o.w * 0.5f + minGapCoin * 0.5f;
                if (Math.abs(o.x - c.x) < gap) c.x = o.x + gap;
            }
            c.spin = rnd() * 3.14f;
            coins.add(c);
            coinSpawn = 1.1f + rnd() * 1.3f;
        }

        float hx = px - pw * 0.21f, hy = py - pw * 0.94f, hw = pw * 0.42f, hh = pw * 0.9f;
        for (int i = obstacles.size() - 1; i >= 0; i--) {
            Thing o = obstacles.get(i);
            o.x -= speed * dt;
            if (overlap(hx, hy, hw, hh, o.x - o.w * 0.36f, ground - o.h * 0.92f, o.w * 0.72f, o.h * 0.92f)) {
                running = false;
                listener.over((int) score, coinCount);
                return;
            }
            if (o.x < -o.w) obstacles.remove(i);
        }
        for (int i = coins.size() - 1; i >= 0; i--) {
            Thing c = coins.get(i);
            c.x -= speed * dt;
            c.spin += dt * 10;
            boolean taken = overlap(hx, hy, hw, hh, c.x - c.w / 2, c.y - c.w / 2, c.w, c.w);
            if (taken) {
                coinCount++;
                score += 15;
                c.life = 0.5f;
                pops.add(c);
            }
            if (taken || c.x < -c.w) coins.remove(i);
        }
        for (int i = pops.size() - 1; i >= 0; i--) {
            Thing p = pops.get(i);
            p.life -= dt;
            p.y -= 40 * dt;
            p.x -= speed * 0.3f * dt;
            if (p.life <= 0) pops.remove(i);
        }
        listener.hud(coinCount, (int) score);
    }

    private float reach() {
        float base = Math.max(38, Math.min(64, W * 0.06f)) * 1.05f, k = Math.min(1, runTime / 130);
        return base + (0.42f * (1 - k) + 0.17f * k) * speed;
    }

    private float airTime() {
        return Math.min(1f, Math.max(0.15f, reach() / Math.max(1, speed)));
    }

    // ---------- رسم ----------
    private static FloatBuffer buf(float[] a) {
        FloatBuffer b = ByteBuffer.allocateDirect(a.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        b.put(a).position(0);
        return b;
    }

    /** سطح دوار: هر رأس شامل مکان و نرمال (۶ عدد) */
    private static FloatBuffer lathe(float[][] rings, int sides) {
        float[] out = new float[(rings.length - 1) * sides * 36];
        int n = 0;
        int[][] q = {{0, 0}, {1, 0}, {1, 1}, {0, 0}, {1, 1}, {0, 1}};
        for (int i = 0; i < rings.length - 1; i++) {
            for (int j = 0; j < sides; j++) {
                for (int[] c : q) {
                    float[] r = rings[i + c[0]];
                    double a = 2 * Math.PI * (j + c[1]) / sides;
                    float cs = (float) Math.cos(a), sn = (float) Math.sin(a);
                    for (float v : new float[]{r[0] * cs, r[1], r[0] * sn, r[2] * cs, r[3], r[2] * sn}) out[n++] = v;
                }
            }
        }
        return buf(out);
    }

    @Override
    public void onSurfaceCreated(GL10 g, EGLConfig config) {
        float[][] s = new float[11][];
        for (int i = 0; i <= 10; i++) {
            float c = (float) Math.sin(Math.PI * i / 10), y = (float) -Math.cos(Math.PI * i / 10);
            s[i] = new float[]{c, y, c, y};
        }
        sphere = lathe(s, 16);
        cyl = lathe(new float[][]{{0, -.5f, 0, -1}, {1, -.5f, 0, -1}, {1, -.5f, 1, 0}, {1, .5f, 1, 0}, {1, .5f, 0, 1}, {0, .5f, 0, 1}}, 14);
        cone = lathe(new float[][]{{0, -.5f, 0, -1}, {1, -.5f, 0, -1}, {1, -.5f, .9f, .4f}, {0, .5f, .9f, .4f}}, 14);
        float h = 0.7071f;
        box = lathe(new float[][]{{0, -.5f, 0, -1}, {h, -.5f, 0, -1}, {h, -.5f, 1, 0}, {h, .5f, 1, 0}, {h, .5f, 0, 1}, {0, .5f, 0, 1}}, 4);
        g.glEnable(GL10.GL_DEPTH_TEST);
        g.glEnable(GL10.GL_NORMALIZE);
        g.glEnable(GL10.GL_COLOR_MATERIAL);
        g.glEnable(GL10.GL_LIGHT0);
        g.glLightfv(GL10.GL_LIGHT0, GL10.GL_AMBIENT, new float[]{.55f, .52f, .6f, 1}, 0);
        g.glLightfv(GL10.GL_LIGHT0, GL10.GL_DIFFUSE, new float[]{.8f, .76f, .7f, 1}, 0);
        g.glEnableClientState(GL10.GL_VERTEX_ARRAY);
    }

    @Override
    public void onSurfaceChanged(GL10 g, int w, int h) {
        viewW = w;
        viewH = h;
        W = w / density;
        H = h / density;
        g.glViewport(0, 0, w, h);
        reset();
    }

    private void color(int c) {
        gl.glColor4f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1);
    }

    private void mesh(FloatBuffer m, int c, float x, float y, float z, float sx, float sy, float sz, float tilt) {
        color(c);
        gl.glPushMatrix();
        gl.glTranslatef(x, y, z);
        if (tilt != 0) gl.glRotatef(tilt, 0, 0, 1);
        gl.glScalef(sx, sy, sz);
        if (m == box) gl.glRotatef(45, 0, 1, 0);
        m.position(0);
        gl.glVertexPointer(3, GL10.GL_FLOAT, 24, m);
        m.position(3);
        gl.glNormalPointer(GL10.GL_FLOAT, 24, m);
        gl.glDrawArrays(GL10.GL_TRIANGLES, 0, m.capacity() / 6);
        gl.glPopMatrix();
    }

    private void ball(int c, float x, float y, float z, float rx, float ry, float rz) {
        mesh(sphere, c, x, y, z, rx, ry, rz, 0);
    }

    private void tube(int c, float x, float y, float z, float r, float h, float tilt) {
        mesh(cyl, c, x, y, z, r, h, r, tilt);
    }

    private void spike(int c, float x, float y, float z, float r, float h, float tilt) {
        mesh(cone, c, x, y, z, r, h, r, tilt);
    }

    private void cube(int c, float x, float y, float z, float w, float h, float d) {
        mesh(box, c, x, y, z, w, h, d, 0);
    }

    private void sky() {
        gl.glDisable(GL10.GL_LIGHTING);
        gl.glDisable(GL10.GL_DEPTH_TEST);
        gl.glDisableClientState(GL10.GL_NORMAL_ARRAY);
        gl.glMatrixMode(GL10.GL_PROJECTION);
        gl.glLoadIdentity();
        gl.glMatrixMode(GL10.GL_MODELVIEW);
        gl.glLoadIdentity();
        int t = SKY_TOP[loc], b = SKY_LOW[loc];
        float[] col = new float[16];
        for (int i = 0; i < 4; i++) {
            int c = i < 2 ? b : t;
            col[i * 4] = (c >> 16 & 255) / 255f;
            col[i * 4 + 1] = (c >> 8 & 255) / 255f;
            col[i * 4 + 2] = (c & 255) / 255f;
            col[i * 4 + 3] = 1;
        }
        gl.glEnableClientState(GL10.GL_COLOR_ARRAY);
        gl.glColorPointer(4, GL10.GL_FLOAT, 0, buf(col));
        gl.glVertexPointer(2, GL10.GL_FLOAT, 0, buf(new float[]{-1, -1, 1, -1, -1, 1, 1, 1}));
        gl.glDrawArrays(GL10.GL_TRIANGLE_STRIP, 0, 4);
        gl.glDisableClientState(GL10.GL_COLOR_ARRAY);
        gl.glEnableClientState(GL10.GL_NORMAL_ARRAY);
        gl.glEnable(GL10.GL_DEPTH_TEST);
        gl.glEnable(GL10.GL_LIGHTING);
    }

    private void camera() {
        float asp = W / H, half = 10 / asp;
        float d = (float) Math.min(34, half / Math.tan(Math.PI / 9)), t = 0.5f * half / d;
        gl.glMatrixMode(GL10.GL_PROJECTION);
        gl.glLoadIdentity();
        gl.glFrustumf(-t * asp, t * asp, -t, t, 0.5f, 120);
        gl.glMatrixMode(GL10.GL_MODELVIEW);
        gl.glLoadIdentity();
        double len = Math.sqrt(.09 + .0144 + .9025);
        float dx = (float) (-.3 / len), dy = (float) (.12 / len), dz = (float) (.95 / len);
        gl.glLightfv(GL10.GL_LIGHT0, GL10.GL_POSITION, new float[]{.3f, .8f, .6f, 0}, 0);
        android.opengl.GLU.gluLookAt(gl, 10 + dx * d, 2.6f + dy * d, dz * d, 10, 2.6f, 0, 0, 1, 0);
    }

    @Override
    public synchronized void onDrawFrame(GL10 g) {
        gl = g;
        long now = System.nanoTime();
        float dt = Math.min(0.033f, (now - last) / 1e9f);
        last = now;
        if (running) update(dt);
        float u = 20 / W;
        gl.glClear(GL10.GL_DEPTH_BUFFER_BIT);
        sky();
        camera();
        cube(GROUND[loc], 10, -.5f, -3, 60, 1, 12);
        for (int i = 0; i < 14; i++) {
            float x = ((i * 3f - scroll * u) % 42 + 42) % 42 - 10;
            cube(LINE[loc], x, .01f, 1.6f, 1.4f, .02f, .15f);
            if (i % 2 == 0) decor(x, i);
        }
        float s = pw * u;
        gl.glPushMatrix();
        gl.glTranslatef(px * u, (ground - py) * u, 0);
        gl.glScalef(s * sqx, s * sqy, s * sqx);
        figure();
        gl.glPopMatrix();
        for (Thing o : obstacles) {
            float k = Math.min(1, (o.x0 - o.x) * u / 2.5f), e = Math.max(.001f, k * k * (3 - 2 * k));
            gl.glPushMatrix();
            gl.glTranslatef(o.x * u, 0, 0);
            gl.glScalef(o.w * u, o.h * u * e, o.w * u);
            obstacle(o.type);
            gl.glPopMatrix();
        }
        for (Thing c : coins) coin(c.x * u, (ground - c.y) * u, c.w * u, c.spin);
        for (Thing p : pops) coin(p.x * u, (ground - p.y) * u + .4f, p.life * u * 30, p.life * 20);
    }

    private long last;

    private void coin(float x, float y, float size, float spin) {
        gl.glPushMatrix();
        gl.glTranslatef(x, y, 0);
        gl.glRotatef((float) Math.toDegrees(spin), 0, 1, 0);
        gl.glRotatef(90, 1, 0, 0);
        tube(0xffcf4d, 0, 0, 0, size * .5f, size * .14f, 0);
        tube(0xb3781f, 0, 0, 0, size * .25f, size * .18f, 0);
        gl.glPopMatrix();
    }

    private void decor(float x, int i) {
        float h = 2 + (i * 7 % 5) * .7f;
        if (loc == 0) {
            cube(0x2a2148, x, h / 2, -6, 2.6f, h, 2);
            for (float y = .7f; y < h - .3f; y += .9f) cube(0xffcf4d, x - .5f, y, -4.95f, .4f, .45f, .05f);
        } else if (loc == 1) ball(0xb9844a, x, 0, -7, 3.5f, h * .5f, 2);
        else if (loc == 2) {
            tube(0x3a2a1a, x, h * .3f, -5, .25f, h * .6f, 0);
            spike(0x1f4a2a, x, h * .9f, -5, 1.2f, h, 0);
        } else if (loc == 3) spike(0xbfe6f2, x, h * .5f, -7, 2, h, 0);
        else {
            ball(0x55507a, x, 0, -6, 1.6f, h * .25f, 1);
            ball(0xffffff, x + 1, 5 + h * .5f, -9, .07f, .07f, .07f);
        }
    }

    private void figure() {
        int[] c = PAL[chr];
        float s = (float) Math.sin(phase);
        float deg = 57.2958f;
        gl.glPushMatrix();
        gl.glTranslatef(0, onGround ? (float) Math.abs(Math.cos(phase)) * .025f : 0, 0);
        gl.glRotatef((onGround ? -.1f : -.2f) * deg, 0, 0, 1);
        ball(c[2], 0, .56f, 0, .13f, .2f, .115f);
        ball(c[3], 0, .42f, 0, .125f, .09f, .11f);
        tube(c[0], 0, .76f, 0, .045f, .08f, 0);
        ball(c[0], 0, .87f, 0, .13f, .13f, .13f);
        ball(c[1], -.02f, .93f, 0, .135f, .085f, .137f);
        ball(0x20141a, .118f, .88f, .05f, .02f, .02f, .02f);
        ball(0x20141a, .118f, .88f, -.05f, .02f, .02f, .02f);
        for (int i = 0; i < 2; i++) {
            float side = i == 0 ? 1 : -1;
            gl.glPushMatrix();
            gl.glTranslatef(0, .4f, side * .075f);
            gl.glRotatef((onGround ? side * s * .8f : i == 0 ? -.75f : .5f) * deg, 0, 0, 1);
            tube(c[3], 0, -.2f, 0, .052f, .4f, 0);
            ball(c[4], .03f, -.4f, 0, .096f, .048f, .063f);
            gl.glPopMatrix();
            gl.glPushMatrix();
            gl.glTranslatef(0, .68f, side * .16f);
            gl.glRotatef((onGround ? -side * s * .9f : i == 0 ? 2.3f : -.9f) * deg, 0, 0, 1);
            tube(c[2], 0, -.08f, 0, .04f, .16f, 0);
            ball(c[2], 0, 0, 0, .04f, .04f, .04f);
            gl.glTranslatef(0, -.16f, 0);
            gl.glRotatef((onGround ? .9f + .3f * Math.abs(s) : .4f) * deg, 0, 0, 1);
            tube(c[0], 0, -.075f, 0, .034f, .15f, 0);
            ball(c[0], 0, -.16f, 0, .042f, .042f, .042f);
            gl.glPopMatrix();
        }
        if (chr == 1) tube(0xe04fa0, 0, .91f, 0, .14f, .035f, 0);
        if (chr == 2) {
            tube(0xc23131, 0, .92f, 0, .142f, .06f, 0);
            spike(0xc23131, -.18f, .9f, 0, .035f, .12f, 92);
        }
        if (chr == 3) {
            tube(0x20242c, 0, 1.07f, 0, .1f, .18f, 0);
            tube(0x20242c, 0, .985f, 0, .17f, .02f, 0);
            tube(0x3f7d5b, 0, 1.02f, 0, .103f, .04f, 0);
        }
        if (chr == 4) ball(0x161616, -.05f, .89f, 0, .152f, .152f, .152f);
        if (chr == 5) {
            ball(0xbfe6f2, .125f, .89f, .05f, .02f, .04f, .04f);
            ball(0xbfe6f2, .125f, .89f, -.05f, .02f, .04f, .04f);
        }
        gl.glPopMatrix();
    }

    /** مانع‌ها در اندازه‌ی واحد: x از -0.5 تا 0.5 و y از 0 تا 1 */
    private void obstacle(int t) {
        switch (t) {
            case 0: // سطل
                tube(0x6b7480, 0, .425f, 0, .37f, .85f, 0); tube(0x454c56, 0, .9f, 0, .46f, .1f, 0);
                tube(0x333a42, 0, .97f, 0, .05f, .06f, 0); tube(0x333a42, 0, .5f, 0, .39f, .03f, 0); break;
            case 1: // مخروط
                spike(0xe0672c, 0, .5f, 0, .42f, 1, 0); tube(0xf3f3f3, 0, .45f, 0, .26f, .2f, 0);
                cube(0xb1441a, 0, .04f, 0, .98f, .08f, .98f); break;
            case 2: // سگ (رو به بازیکن)
                ball(0x5a4636, 0, .42f, 0, .42f, .26f, .22f); ball(0x5a4636, -.4f, .62f, 0, .2f, .2f, .2f);
                ball(0x3a2a1e, -.58f, .57f, 0, .11f, .07f, .08f);
                for (int s = -1; s <= 1; s += 2) {
                    spike(0x5a4636, -.34f, .82f, s * .09f, .07f, .2f, 0); ball(0x111111, -.52f, .68f, s * .1f, .025f, .025f, .025f);
                    tube(0x5a4636, -.25f, .135f, s * .12f, .05f, .27f, 0); tube(0x5a4636, .25f, .135f, s * .12f, .05f, .27f, 0);
                }
                tube(0x5a4636, .5f, .55f, 0, .04f, .4f, -50); break;
            case 3: // کاکتوس
                tube(0x3c8a4c, 0, .475f, 0, .15f, .95f, 0); ball(0x3c8a4c, 0, .95f, 0, .15f, .15f, .15f);
                ball(0xff7ab0, 0, 1.08f, 0, .05f, .05f, .05f);
                tube(0x3c8a4c, -.25f, .5f, 0, .08f, .3f, 90); tube(0x3c8a4c, -.37f, .65f, 0, .09f, .35f, 0);
                tube(0x3c8a4c, .25f, .38f, 0, .08f, .3f, 90); tube(0x3c8a4c, .37f, .52f, 0, .09f, .32f, 0); break;
            case 4: // صخره
                ball(0x8a6a4a, -.08f, .4f, 0, .4f, .45f, .35f); ball(0x9c7a55, .22f, .25f, .1f, .28f, .28f, .28f); break;
            case 5: // عقرب
                ball(0x5a2a1a, 0, .25f, 0, .32f, .16f, .2f);
                for (int i = 0; i < 4; i++) ball(0x5a2a1a, .28f + i * .05f, .38f + i * .16f, 0, .1f - i * .012f, .1f - i * .012f, .1f);
                spike(0x222222, .34f, .98f, 0, .05f, .16f, 90);
                ball(0x7a3a22, -.42f, .3f, .18f, .13f, .1f, .08f); ball(0x7a3a22, -.42f, .3f, -.18f, .13f, .1f, .08f); break;
            case 6: // کنده
                tube(0x6b4a2a, 0, .4f, 0, .4f, .8f, 0); tube(0xc9a06a, 0, .81f, 0, .36f, .04f, 0); break;
            case 7: // تنه‌ی افتاده
                tube(0x6b4a2a, 0, .35f, 0, .35f, 1f, 90); ball(0xc9a06a, -.5f, .35f, 0, .05f, .3f, .3f); break;
            case 8: // تار
                for (int i = 0; i < 6; i++) mesh(box, 0xdde6ee, 0, .5f, 0, .025f, 1f, .025f, i * 30);
                ball(0x222222, 0, .5f, .05f, .14f, .14f, .14f); break;
            case 9: // مکعب یخ
                cube(0xaee3f5, 0, .42f, 0, .84f, .84f, .7f); cube(0xe8fbff, -.15f, .65f, .36f, .2f, .2f, .02f); break;
            case 10: // آدم‌برفی
                ball(0xffffff, 0, .28f, 0, .36f, .3f, .36f); ball(0xffffff, 0, .7f, 0, .25f, .23f, .25f);
                spike(0xe0672c, -.3f, .72f, 0, .05f, .22f, 90); tube(0x222222, 0, .98f, 0, .18f, .14f, 0); break;
            case 11: // قندیل
                spike(0xbfe6f2, 0, .5f, 0, .25f, 1, 0); spike(0xdff6ff, -.3f, .3f, .1f, .16f, .6f, 0);
                spike(0xdff6ff, .3f, .35f, .1f, .17f, .7f, 0); break;
            case 12: // سنگ ماه
                ball(0x77738f, 0, .42f, 0, .45f, .45f, .4f); ball(0x55516b, -.15f, .55f, .35f, .1f, .1f, .08f); break;
            case 13: // لبه‌ی دهانه
                for (int i = -2; i <= 2; i++) spike(0x6a6488, i * .2f, .3f - Math.abs(i) * .04f, 0, .17f, .7f - Math.abs(i) * .1f, 0); break;
            default: // ماهواره
                cube(0xc8ccd6, 0, .5f, 0, .3f, .4f, .3f); cube(0x2f57b8, -.38f, .5f, 0, .34f, .24f, .05f);
                cube(0x2f57b8, .38f, .5f, 0, .34f, .24f, .05f); tube(0x999999, 0, .15f, 0, .03f, .3f, 0);
                ball(0xff5f5f, 0, .8f, 0, .07f, .07f, .07f);
        }
    }
}
