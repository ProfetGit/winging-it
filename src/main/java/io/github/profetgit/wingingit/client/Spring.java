package io.github.profetgit.wingingit.client;

import net.minecraft.util.Mth;

/** One channel of motion: pulled towards a target with weight, stepped finely every tick, drawn between ticks. */
final class Spring {
    private static final int FINE = 4;
    /** How fast it answers (radians per second) and how soon it stops swinging (1 = no swing). */
    private final float rate, damping;
    float value, old, speed;

    Spring(float rate, float damping) {
        this.rate = rate;
        this.damping = damping;
    }

    void tick(float target) {
        old = value;
        float dt = 0.05f / FINE;
        for (int i = 0; i < FINE; i++) {
            speed += (rate * rate * (target - value) - 2 * damping * rate * speed) * dt;
            value += speed * dt;
        }
    }

    void kick(float push) {
        speed += push;
    }

    void set(float v) {
        value = old = v;
        speed = 0;
    }

    float at(float partial) {
        return Mth.lerp(partial, old, value);
    }
}
