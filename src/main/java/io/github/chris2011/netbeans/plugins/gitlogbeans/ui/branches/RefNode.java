package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.branches;

import org.eclipse.jgit.lib.Ref;

/** A branch or tag in the branch tree, shown by its short name. */
final class RefNode {

    enum Type { LOCAL, REMOTE, TAG }

    final Ref ref;
    final String display;
    final Type type;

    RefNode(Ref ref, String display, Type type) {
        this.ref = ref;
        this.display = display;
        this.type = type;
    }

    @Override
    public String toString() {
        return display;
    }
}
