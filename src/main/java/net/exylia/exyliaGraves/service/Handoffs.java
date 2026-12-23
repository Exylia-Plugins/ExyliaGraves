package net.exylia.exyliaGraves.service;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Contents already out of their row and still on their way to the thread that hands them over.
 *
 * <p>A disabled plugin's scheduled tasks are cancelled, not run, so whatever was asked for in its
 * last tick would be in no row and in nobody's hands. Each hand-off says here what to do instead,
 * and exactly one of the two happens.
 */
final class Handoffs {

    private final Set<Handoff> underway = ConcurrentHashMap.newKeySet();

    /** Starts one; {@code otherwise} runs when the plugin stops before the work did. */
    Handoff begin(Runnable otherwise) {
        Handoff handoff = new Handoff(otherwise);
        underway.add(handoff);
        return handoff;
    }

    /** The plugin is stopping: everything still on its way goes the other way, now. */
    void stop() {
        for (Handoff handoff : List.copyOf(underway)) handoff.once(handoff.otherwise).run();
    }

    final class Handoff {
        private final Runnable otherwise;

        private Handoff(Runnable otherwise) {
            this.otherwise = otherwise;
        }

        /** This work, unless another way of handing the same contents over already ran. */
        Runnable once(Runnable work) {
            return () -> {
                if (underway.remove(this)) work.run();
            };
        }
    }
}
