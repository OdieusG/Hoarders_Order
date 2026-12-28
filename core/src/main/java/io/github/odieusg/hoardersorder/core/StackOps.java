package io.github.odieusg.hoardersorder.core;

import java.util.ArrayList;
import java.util.List;

/**
 * The few item operations an {@link Action} needs, so the same apply logic runs on Minecraft's item stacks
 * (Fabric, NeoForge, Forge) and on Paper's.
 *
 * @param <S> the platform's item stack type
 */
public interface StackOps<S> {
    S copyWithCount(S stack, int count);

    void setCount(S stack, int count);

    /** Adds this mod's markers (stack size, and no durability for gear). Must be idempotent. */
    void toStackable(S stack, int maxStack);

    /** Removes this mod's markers, giving back the item's own stack size and durability. */
    void toNormal(S stack);

    /** Resets every other change, leaving an untouched item (keeping enchantments when asked). */
    void clean(S stack, boolean keepEnchantments);

    /**
     * Applies an action to the stack in place and returns what must move out of its slot. Nothing is created
     * or lost: the kept count plus the returned counts always equals the original count.
     */
    default List<S> apply(S stack, Action action) {
        List<S> extras = new ArrayList<>();
        switch (action.kind()) {
            case NONE -> {
            }
            case MAKE_STACKABLE, SET_MAX -> {
                toStackable(stack, action.maxStack());
                if (action.extras() > 0) {
                    extras.add(copyWithCount(stack, action.extras()));
                    setCount(stack, action.keep());
                }
            }
            case MAKE_NORMAL -> {
                S template = copyWithCount(stack, 1);
                setCount(stack, 1);
                toNormal(stack);
                if (action.extras() <= 0) {
                    break;
                }
                switch (action.extrasForm()) {
                    case SAME -> extras.add(copyWithCount(template, action.extras()));
                    case STACKABLE -> {
                        S extra = copyWithCount(template, action.extras());
                        if (action.extrasClean()) {
                            clean(extra, action.extrasKeepEnchantments());
                        }
                        toStackable(extra, action.maxStack());
                        extras.add(extra);
                    }
                    case SINGLES -> {
                        S single = copyWithCount(template, 1);
                        if (action.extrasClean()) {
                            clean(single, action.extrasKeepEnchantments());
                        }
                        toNormal(single);
                        for (int i = 0; i < action.extras(); i++) {
                            extras.add(copyWithCount(single, 1));
                        }
                    }
                }
            }
        }
        return extras;
    }
}
