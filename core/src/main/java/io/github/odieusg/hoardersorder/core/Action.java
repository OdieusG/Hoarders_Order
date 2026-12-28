package io.github.odieusg.hoardersorder.core;

/**
 * What to do with one stack.
 *
 * @param kind        the change
 * @param maxStack    the stack size to set for {@link Kind#MAKE_STACKABLE} and {@link Kind#SET_MAX}
 * @param keep        how many stay in the slot
 * @param extras      how many must move out of the slot (into the player's inventory, the container, or the
 *                    ground)
 * @param extrasForm  the form the extras take
 * @param extrasClean for {@link Kind#MAKE_NORMAL}: true when the extras must be reset to an untouched item
 *                    (the stack was changed as a whole, e.g. renamed), so only the one kept item carries the
 *                    change and nothing is duplicated
 * @param extrasKeep  when cleaning extras, the component ids that stay (what the item is, like a potion's
 *                    contents, and gear's enchantments when matching enchantments may stack)
 */
public record Action(
        Kind kind,
        int maxStack,
        int keep,
        int extras,
        ExtrasForm extrasForm,
        boolean extrasClean,
        java.util.Set<String> extrasKeep
) {
    public static final Action NONE = new Action(Kind.NONE, 0, 0, 0, ExtrasForm.SAME, false, java.util.Set.of());

    public Action {
        extrasKeep = java.util.Set.copyOf(extrasKeep);
    }

    public enum Kind {
        /** Leave it alone. */
        NONE,
        /** An untouched normal item: give it the stackable form with this stack size. */
        MAKE_STACKABLE,
        /** Already stackable, but the stack size setting changed: update it. */
        SET_MAX,
        /** Turn it back into a normal single item (it changed, its kind was turned off, or it's in use). */
        MAKE_NORMAL
    }

    public enum ExtrasForm {
        /** Same components as the stack (stackable form). */
        SAME,
        /** Stackable form again after cleaning, with {@link #maxStack()} as the stack size. */
        STACKABLE,
        /** Normal single items, one per stack, because stacking is off for them. */
        SINGLES
    }

    public boolean changes() {
        return kind != Kind.NONE;
    }
}
