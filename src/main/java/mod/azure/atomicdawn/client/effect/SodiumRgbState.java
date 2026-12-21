package mod.azure.atomicdawn.client.effect;

public final class SodiumRgbState {

    public static final String UNIFORM = "AtomicDawnLightVolume";

    private static volatile boolean layoutInstalled;

    private SodiumRgbState() {}

    public static void markLayoutInstalled() {
        layoutInstalled = true;
    }

    public static boolean isLayoutInstalled() {
        return layoutInstalled;
    }
}
