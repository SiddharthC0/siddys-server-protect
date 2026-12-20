package org.siddharth.ssp;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;
import org.siddharth.ssp.commands.BehaviourCommand;
import org.siddharth.ssp.commands.SSPCommands;
import org.siddharth.ssp.logging.repository.BlockChangeRepository;
import org.siddharth.ssp.mechanics.antixray.AntiXraySystem;
import org.siddharth.ssp.mechanics.behaviour.PlayerBehaviourSystem;
import org.siddharth.ssp.mechanics.culling.CullingSystem;
import org.siddharth.ssp.mechanics.landclaims.LandClaimSystem;
import org.siddharth.ssp.mechanics.logging.LoggingSystem;
import org.siddharth.ssp.mechanics.logging.RollbackSystem;
import org.siddharth.ssp.mechanics.worldprotect.WorldProtect;
import java.util.List;
public final class SiddysServerProtect extends JavaPlugin {
    private LoggingSystem logging;
    private AntiXraySystem antiXray;
    private CullingSystem culling;
    private PlayerBehaviourSystem behaviour;
    private WorldProtect worldProtect;
    private volatile RollbackSystem rollback;
    private LandClaimSystem landClaims;

    @Override
    public void onEnable() {

        // Command registring
        getLifecycleManager().registerEventHandler(
                LifecycleEvents.COMMANDS,
                event -> {
                    SSPCommands.register(
                            event.registrar(),
                            this,
                            () -> rollback,
                            this::getLandClaims,
                            this::getWorldProtect
                    );
                    event.registrar().register("sspbehaviour", "Inspect player behaviour", List.of("behaviour"), new BehaviourCommand(() -> behaviour));
                }
        );

        // Logging system
        logging = new LoggingSystem(this);
        logging.start().whenComplete((ignored, exception) -> {
            if (exception != null) {
                if (isEnabled()) {
                    getLogger().severe("Logging failed to start: " + exception.getMessage());
                }
                return;
            }

            if (!isEnabled()) return;

            BlockChangeRepository repository = logging.getBlockChangeRepository();
            if (repository == null) {
                getLogger().severe("Rollback unavailable: block change repository is missing.");
                return;
            }

            rollback = new RollbackSystem(this, repository);
            getLogger().info("Rollback system initialized.");
        });

        // Anti-Xray system
        antiXray = new AntiXraySystem(this);

        antiXray.start().whenComplete((ignored, exception) -> {
            if (exception != null && isEnabled()) {
                getLogger().severe(
                        "AntiXray failed to start: " + exception.getMessage()
                );
            }
        });

        // Culling system
        culling = new CullingSystem(this);

        try {
            culling.start();
        } catch (RuntimeException exception) {
            getLogger().severe(
                    "Culling failed to start: " + exception.getMessage()
            );
        }

        // Player behaviour system
        behaviour = new PlayerBehaviourSystem(this);

        try {
            behaviour.start();
        } catch (RuntimeException exception) {
            getLogger().severe("Behaviour failed to start: " + exception.getMessage());
        }

        // WorldProtect system
        worldProtect = new WorldProtect(this);
        try {
            worldProtect.start();
        } catch (RuntimeException exception) {getLogger().severe("WorldProtect failed to start: " + exception.getMessage());}

        // LandClaims system
        if (worldProtect != null) {
            try {
                landClaims = new LandClaimSystem(this, worldProtect);
                landClaims.start();
            } catch (Exception exception) {
                getLogger().severe("LandClaims failed to start: " + exception.getMessage());
            }
        } else {getLogger().severe("WorldProtect failed to start, so LandClaims was disabled too.");}
    }

    @Override
    public void onDisable() {
        rollback = null;
        if (behaviour != null) {behaviour.stop();behaviour = null;}
        if (culling != null) {culling.stop();culling = null;}
        if (antiXray != null) {antiXray.stop();antiXray = null;}
        if (logging != null) {logging.stop();logging = null;}
        if (landClaims != null) {landClaims.stop();landClaims = null;}
        if (worldProtect != null) {worldProtect.stop();worldProtect = null;}
    }
    public WorldProtect getWorldProtect() {
        return worldProtect;
    }

    public LandClaimSystem getLandClaims() {
        return landClaims;
    }
}
