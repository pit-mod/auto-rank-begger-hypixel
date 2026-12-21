package com.example.begger.ui.menu;


/** One motion policy for all menu screens; values remain independent of presentation. */
public final class GuiMotion {
    private GuiMotion() {}

    public static float advance(float value, float dt, float seconds) {
        return MenuStyle.animationsOn()
                ? Math.min(1f, value + dt * MenuStyle.animationSpeed() / seconds) : 1f;
    }

    public static void animate(PhysicsSpring spring, float dt) {
        if (!MenuStyle.animationsOn()) spring.snapTo(spring.getTargetValue());
        else if (spring.isSettled()) spring.snapTo(spring.getTargetValue());
        else spring.update(dt * MenuStyle.animationSpeed());
    }

    public static float approach(float value, float target, float speed, float dt) {
        if (!MenuStyle.navigationAnimations()) return target;
        return GuiAnim.approach(value, target, speed * MenuStyle.animationSpeed(), dt);
    }
    public static void step(PhysicsSpring spring, float dt) {
        if (!MenuStyle.navigationAnimations()) { spring.snapTo(spring.getTargetValue()); return; }
        if (spring.isSettled()) return;
        spring.setFriction(MenuStyle.reducedNavigation() ? 40f : 25f);
        spring.update(Math.min(0.1f, dt) * MenuStyle.animationSpeed());
    }
    public static float pressStrength() { return MenuStyle.reducedNavigation() || !MenuStyle.navigationAnimations() ? 0f : 1f; }
}
