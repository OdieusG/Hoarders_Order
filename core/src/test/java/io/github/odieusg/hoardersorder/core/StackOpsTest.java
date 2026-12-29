package io.github.odieusg.hoardersorder.core;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the apply logic on a fake item: counts are kept, only one item keeps a change. */
class StackOpsTest {
    static final class Fake {
        int count;
        int max = 1;
        final Set<String> changes = new LinkedHashSet<>();

        Fake(int count, String... changes) {
            this.count = count;
            this.changes.addAll(List.of(changes));
        }
    }

    static final class FakeOps implements StackOps<Fake> {
        @Override public Fake copyWithCount(Fake stack, int count) {
            Fake copy = new Fake(count);
            copy.max = stack.max;
            copy.changes.addAll(stack.changes);
            return copy;
        }
        @Override public void setCount(Fake stack, int count) { stack.count = count; }
        @Override public void toStackable(Fake stack, int maxStack) {
            stack.max = maxStack;
            stack.changes.add("marker");
        }
        @Override public void toNormal(Fake stack) {
            stack.max = 1;
            stack.changes.remove("marker");
        }
        @Override public void clean(Fake stack, Set<String> keep) {
            stack.changes.removeIf(c -> !c.equals("marker") && !keep.contains(c));
        }
    }

    private final FakeOps ops = new FakeOps();

    @Test
    void makeStackableKeepsTheCountAndSplitsOverflow() {
        Fake stack = new Fake(20);
        List<Fake> extras = ops.apply(stack, new Action(Action.Kind.MAKE_STACKABLE, 16, 16, 4,
                Action.ExtrasForm.SAME, false, Set.of()));
        assertEquals(16, stack.count);
        assertEquals(16, stack.max);
        assertEquals(1, extras.size());
        assertEquals(4, extras.get(0).count);
        assertTrue(extras.get(0).changes.contains("marker"));
    }

    @Test
    void aRenamedStackKeepsTheNameOnOneItemOnly() {
        Fake stack = new Fake(5, "marker", "custom_name");
        List<Fake> extras = ops.apply(stack, new Action(Action.Kind.MAKE_NORMAL, 16, 1, 4,
                Action.ExtrasForm.STACKABLE, true, Set.of()));
        assertEquals(1, stack.count);
        assertEquals(1, stack.max);
        assertEquals(Set.of("custom_name"), stack.changes);
        assertEquals(1, extras.size());
        assertEquals(4, extras.get(0).count);
        assertEquals(Set.of("marker"), extras.get(0).changes);
    }

    @Test
    void aRenamedPotionStackKeepsItsPotionOnTheOthers() {
        Fake stack = new Fake(3, "marker", "potion_contents", "custom_name");
        List<Fake> extras = ops.apply(stack, new Action(Action.Kind.MAKE_NORMAL, 16, 1, 2,
                Action.ExtrasForm.STACKABLE, true, Set.of("potion_contents")));
        assertEquals(Set.of("potion_contents", "custom_name"), stack.changes);
        assertEquals(Set.of("marker", "potion_contents"), extras.get(0).changes);
    }

    @Test
    void wornGearLeavesTheRestOfTheStackAsItWas() {
        Fake stack = new Fake(3, "marker");
        stack.max = 16;
        List<Fake> extras = ops.apply(stack, new Action(Action.Kind.MAKE_NORMAL, 16, 1, 2,
                Action.ExtrasForm.SAME, false, Set.of()));
        assertEquals(1, stack.count);
        assertFalse(stack.changes.contains("marker"));
        assertEquals(2, extras.get(0).count);
        assertEquals(16, extras.get(0).max);
    }

    @Test
    void turnedOffKindsBecomeSingles() {
        Fake stack = new Fake(3, "marker");
        List<Fake> extras = ops.apply(stack, new Action(Action.Kind.MAKE_NORMAL, 1, 1, 2,
                Action.ExtrasForm.SINGLES, false, Set.of()));
        assertEquals(2, extras.size());
        for (Fake extra : extras) {
            assertEquals(1, extra.count);
            assertEquals(1, extra.max);
        }
        assertEquals(3, stack.count + extras.stream().mapToInt(e -> e.count).sum());
    }
}
