package com.example.begger.ui.menu;

/** Input state, independent of animation and Minecraft. Only release can commit. */
public final class NavigationGesture {
    public enum State { IDLE, HOVERED, PRESSED, HELD, DRAGGING, RELEASED, CANCELLED, DISABLED }
    private State state = State.IDLE;
    private int committed, candidate, initial;
    private boolean captured;
    public NavigationGesture(int active) { committed = candidate = active; }
    public void activate(int active) { cancel(); committed = candidate = active; }
    public boolean down(int segment) {
        if (segment < 0 || state == State.DISABLED || captured) return false;
        captured = true; initial = candidate = segment; state = State.PRESSED; return true;
    }
    public void move(int segment) {
        if (!captured) { state = segment < 0 ? State.IDLE : State.HOVERED; return; }
        if (segment >= 0) candidate = Math.max(0, Math.min(GuiChrome.Tab.values().length-1, segment));
        state = segment != initial ? State.DRAGGING : State.HELD;
    }
    public int release(int segment) {
        if (!captured) return -1;
        captured = false;
        // Leaving the capsule does not end a captured drag. Explicit cancellation is separate.
        committed = candidate = segment < 0 ? candidate : Math.max(0, Math.min(GuiChrome.Tab.values().length-1, segment));
        state = State.RELEASED; return committed;
    }
    public void cancel() { captured = false; candidate = committed; state = State.CANCELLED; }
    public boolean captured() { return captured; }
    public int candidate() { return candidate < 0 ? committed : candidate; }
    public int committed() { return committed; }
    public State state() { return state; }
}
