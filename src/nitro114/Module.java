package nitro114;

/** Every feature, with its name in the Controls screen. All start switched off. */
public enum Module {
    AIM_ASSIST("Aim Assist"), AUTO_CLICKER("Auto Clicker"), KILL_AURA("Kill Aura"), SHIELD_BREAKER("Shield Breaker"),
    AUTO_TOTEM("Auto Totem"), NO_HIT_DELAY("No Hit Delay"), W_TAP("W-Tap"), VELOCITY("Velocity"),
    FLY("Fly"), NO_FALL("No Fall"), FAST_PLACE("Fast Place"), FULLBRIGHT("Fullbright");

    public final String title;
    public boolean on;

    Module(String title) { this.title = title; }
}
