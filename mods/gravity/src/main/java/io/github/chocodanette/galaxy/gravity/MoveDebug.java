package io.github.chocodanette.galaxy.gravity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.world.entity.player.Player;

/** What the server last heard from each player's game about moving, for /galaxy debug ground. */
public final class MoveDebug {
    private record State(boolean onGround, int corrections) {
    }

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private MoveDebug() {
    }

    public static void packet(Player player, boolean onGround) {
        STATES.merge(player.getUUID(), new State(onGround, 0), (old, next) -> new State(onGround, old.corrections()));
    }

    public static void correction(Player player) {
        STATES.merge(player.getUUID(), new State(false, 1), (old, next) -> new State(old.onGround(), old.corrections() + 1));
    }

    public static String describe(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? "game said: nothing yet"
                : "game said onGround=" + state.onGround() + ", sent back " + state.corrections() + " times";
    }
}
