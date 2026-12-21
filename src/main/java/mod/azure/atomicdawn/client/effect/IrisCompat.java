package mod.azure.atomicdawn.client.effect;

import net.irisshaders.iris.api.v0.IrisApi;
import net.neoforged.fml.ModList;

public final class IrisCompat {

    private static final boolean LOADED = ModList.get().isLoaded("iris");

    private IrisCompat() {}

    public static boolean shaderPackInUse() {
        return LOADED && Api.shaderPackInUse();
    }

    private static final class Api {

        private static boolean shaderPackInUse() {
            return IrisApi.getInstance().isShaderPackInUse();
        }
    }
}
