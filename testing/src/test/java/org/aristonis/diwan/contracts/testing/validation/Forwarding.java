// --- about start ---
// desc: Test-only view of the fields that passes every question on, so a broken variant changes
//   one answer.
// outline: Forwarding, ruleKey, has, get, hasCast, getCast
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import org.aristonis.diwan.contracts.validation.FieldValues;

/**
 * A view that passes every question on to another view.
 *
 * <p>Thread safety: as safe as the view it wraps.
 */
class Forwarding implements FieldValues {

    private final FieldValues view;

    /**
     * Wraps one view.
     *
     * @param view the view that answers
     */
    Forwarding(FieldValues view) {
        this.view = view;
    }

    @Override
    public String ruleKey() {
        return view.ruleKey();
    }

    @Override
    public boolean has(String path) {
        return view.has(path);
    }

    @Override
    public Object get(String path) {
        return view.get(path);
    }

    @Override
    public boolean hasCast(String path) {
        return view.hasCast(path);
    }

    @Override
    public Object getCast(String path) {
        return view.getCast(path);
    }
}
